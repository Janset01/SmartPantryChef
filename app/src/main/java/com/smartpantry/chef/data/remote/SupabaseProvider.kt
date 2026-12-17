package com.smartpantry.chef.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.smartpantry.chef.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal val cloudJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
internal fun obj(vararg pairs: Pair<String, JsonElement>) = JsonObject(pairs.toMap())
internal fun String.j() = JsonPrimitive(this)
internal fun Number.j() = JsonPrimitive(this)

@Serializable data class CloudUser(val id: String, val email: String = "", val user_metadata: JsonObject = JsonObject(emptyMap())) {
    val displayName: String get() = user_metadata["display_name"]?.jsonPrimitive?.contentOrNull ?: email.substringBefore('@')
}
@Serializable internal data class CloudSession(val access_token: String, val refresh_token: String, val expires_at: Long = 0, val user: CloudUser)
@Serializable data class CloudItem(val id: String = UUID.randomUUID().toString(), val name: String, val quantity: Double, val unit: String = "adet", val location: String = "Buzdolabı", val expiry: String = "")
@Serializable data class CloudPlan(val id: String = UUID.randomUUID().toString(), val name: String, val date: String, val done: Boolean = false)
@Serializable data class KitchenState(val stock: List<CloudItem> = emptyList(), val shopping: List<CloudItem> = emptyList(), val plans: List<CloudPlan> = emptyList())
@Serializable data class KitchenMember(val id: String, val role: String, val name: String)
@Serializable data class KitchenActivity(val description: String, val created_at: String, val actor: String)
@Serializable data class CloudKitchen(val id: String, val name: String, val owner_id: String, val revision: Long = 0, val state: KitchenState = KitchenState(), val members: List<KitchenMember> = emptyList(), val activity: List<KitchenActivity> = emptyList())

class CloudFailure(val status: Int, val code: String, message: String) : Exception(message)

/** Tokens are encrypted with a non-exportable Android Keystore key, outside Android backups. */
private class SessionVault(context: Context) {
    private val file = java.io.File(context.noBackupFilesDir, "account-session.enc")
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey("smart-pantry-session", null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("smart-pantry-session", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read(): CloudSession? = runCatching {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cloudJson.decodeFromString<CloudSession>(String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8))
    }.getOrElse { file.delete(); null }
    fun write(session: CloudSession?) {
        if (session == null) { file.delete(); return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val atomic = android.util.AtomicFile(file)
        val stream = atomic.startWrite()
        try {
            stream.write(cipher.iv + cipher.doFinal(cloudJson.encodeToString(session).toByteArray(Charsets.UTF_8)))
            atomic.finishWrite(stream)
        } catch (e: Exception) { atomic.failWrite(stream); throw e }
    }
}

class SupabaseProvider private constructor(context: Context) {
    private val vault = SessionVault(context)
    private var session = vault.read()
    private val authLock = Mutex()
    private val _user = MutableStateFlow(session?.user)
    val user = _user.asStateFlow()
    val configured get() = BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    private suspend fun request(path: String, method: String = "GET", body: JsonElement? = null, token: String? = null, binary: ByteArray? = null): JsonElement = withContext(Dispatchers.IO) {
        check(configured) { "Sunucu bağlantısı bu derlemede yapılandırılmamış." }
        val connection = URL(BuildConfig.SUPABASE_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000; connection.readTimeout = 20000
            connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            connection.setRequestProperty("Content-Type", if (binary == null) "application/json" else "image/jpeg")
            if (binary != null) connection.setRequestProperty("x-upsert", "true")
            if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) { connection.doOutput = true; connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) } }
            if (binary != null) { connection.doOutput = true; connection.outputStream.use { it.write(binary) } }
            val status = connection.responseCode
            val text = (if (status in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val parsed = runCatching { cloudJson.parseToJsonElement(text) }.getOrNull()
            if (status !in 200..299) {
                val error = parsed as? JsonObject
                val code = error?.get("code")?.jsonPrimitive?.contentOrNull ?: error?.get("error_code")?.jsonPrimitive?.contentOrNull.orEmpty()
                val message = when {
                    code == "40001" -> "Mutfak başka bir cihazda güncellendi. Yenileyip işlemi tekrar yapın."
                    status >= 500 -> "Sunucuya şu anda ulaşılamıyor. Biraz sonra tekrar deneyin."
                    status == 429 -> "Çok fazla deneme yapıldı. Biraz bekleyip tekrar deneyin."
                    code == "invalid_credentials" -> "E-posta veya şifre hatalı."
                    code == "email_not_confirmed" -> "Önce e-postanızdaki bağlantıyla hesabınızı doğrulayın."
                    code == "42501" -> "Bu işlem için erişiminiz yok. Oturumunuzu ve mutfak üyeliğinizi kontrol edin."
                    else -> error?.get("message")?.jsonPrimitive?.contentOrNull ?: error?.get("msg")?.jsonPrimitive?.contentOrNull ?: "İşlem tamamlanamadı ($status)."
                }
                throw CloudFailure(status, code, message)
            }
            parsed ?: JsonNull
        } catch (e: java.io.IOException) {
            throw java.io.IOException("Bağlantı kurulamadı. İşlem onaylanmadı; bağlantınızı kontrol edip yenileyin.", e)
        } finally { connection.disconnect() }
    }

    private suspend fun save(value: CloudSession?) = withContext(Dispatchers.IO) {
        vault.write(value); session = value; _user.value = value?.user
    }
    private fun parseSession(value: JsonElement): CloudSession {
        val result = cloudJson.decodeFromJsonElement<CloudSession>(value)
        val lifetime = value.jsonObject["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
        return if (result.expires_at > 0) result else result.copy(expires_at = System.currentTimeMillis() / 1000 + lifetime)
    }
    suspend fun signIn(email: String, password: String) = authLock.withLock {
        val result = request("/auth/v1/token?grant_type=password", "POST", obj("email" to email.trim().j(), "password" to password.j()))
        save(parseSession(result))
    }
    suspend fun signUp(email: String, password: String, name: String): Boolean = authLock.withLock {
        require(password.length >= 8) { "Şifre en az 8 karakter olmalı." }
        require(name.trim().length in 2..80) { "Görünen ad 2–80 karakter olmalı." }
        val result = request("/auth/v1/signup", "POST", obj("email" to email.trim().j(), "password" to password.j(), "data" to obj("display_name" to name.trim().j())))
        if ((result as? JsonObject)?.get("access_token") != null) { save(parseSession(result)); true } else false
    }
    suspend fun verifyEmail(email: String, code: String, recovery: Boolean = false) = authLock.withLock {
        val type = (if (recovery) "recovery" else "signup").j()
        val body = if (code.trim().startsWith("https://")) {
            val uri = android.net.Uri.parse(code.trim())
            require(uri.host == android.net.Uri.parse(BuildConfig.SUPABASE_URL).host && uri.path == "/auth/v1/verify") { "Bu uygulamaya ait doğrulama bağlantısını kullanın." }
            val hash = uri.getQueryParameter("token_hash") ?: uri.getQueryParameter("token")
            require(!hash.isNullOrBlank()) { "Bağlantıda doğrulama kodu bulunamadı." }
            obj("token_hash" to hash.j(), "type" to type)
        } else obj("email" to email.trim().j(), "token" to code.trim().j(), "type" to type)
        val result = request("/auth/v1/verify", "POST", body)
        save(parseSession(result))
    }
    suspend fun recover(email: String) { request("/auth/v1/recover", "POST", obj("email" to email.trim().j())) }
    suspend fun updatePassword(password: String) {
        require(password.length >= 8) { "Şifre en az 8 karakter olmalı." }
        authorized("/auth/v1/user", "PUT", obj("password" to password.j()))
    }
    suspend fun signOut() = authLock.withLock {
        val previous = session
        save(null)
        // Local logout always succeeds; remote revocation is best effort when offline.
        if (previous != null) try { request("/auth/v1/logout?scope=local", "POST", token = previous.access_token) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }
    private suspend fun token(expectedAccount: String, force: Boolean = false): String = authLock.withLock {
        val current = session ?: throw IllegalStateException("Önce hesabınıza giriş yapın.")
        check(current.user.id == expectedAccount) { "Hesap değişti. Ekranı yeniden açın." }
        if (!force && current.expires_at > System.currentTimeMillis() / 1000 + 60) return@withLock current.access_token
        try {
            val value = request("/auth/v1/token?grant_type=refresh_token", "POST", obj("refresh_token" to current.refresh_token.j()))
            val refreshed = parseSession(value); save(refreshed); refreshed.access_token
        } catch (e: CloudFailure) {
            if (e.status == 400 || e.status == 401) save(null)
            throw e
        }
    }
    internal suspend fun authorized(path: String, method: String = "GET", body: JsonElement? = null): JsonElement {
        val account = user.value?.id ?: throw IllegalStateException("Önce hesabınıza giriş yapın.")
        val result = try { request(path, method, body, token(account)) }
        catch (e: CloudFailure) { if (e.status == 401 && user.value?.id == account) request(path, method, body, token(account, true)) else throw e }
        check(user.value?.id == account) { "Hesap değişti. Ekranı yeniden açın." }
        return result
    }
    suspend fun kitchens(): List<CloudKitchen> = cloudJson.decodeFromJsonElement(authorized("/rest/v1/kitchens?select=id,name,owner_id,revision&order=name"))
    internal suspend fun uploadImage(path: String, bytes: ByteArray) {
        val account = user.value?.id ?: error("Giriş yapmalısınız.")
        require(path.startsWith("$account/") && bytes.size <= 5242880)
        request("/storage/v1/object/recipe-images/$path", "POST", token = token(account), binary = bytes)
        check(user.value?.id == account) { "Hesap değişti." }
    }
    internal suspend fun signedImage(path: String): String {
        require(path.matches(Regex("[a-f0-9-]+/[a-f0-9-]+/[a-f0-9]+\\.jpg"))) { "Geçersiz fotoğraf yolu." }
        val result = authorized("/storage/v1/object/sign/recipe-images/$path", "POST", obj("expiresIn" to 300.j())).jsonObject
        return BuildConfig.SUPABASE_URL.trimEnd('/') + "/storage/v1" + result.getValue("signedURL").jsonPrimitive.content
    }
    suspend fun snapshot(id: String): CloudKitchen = cloudJson.decodeFromJsonElement(authorized("/rest/v1/rpc/kitchen_snapshot", "POST", obj("kid" to id.j())))
    suspend fun action(action: String, kitchen: CloudKitchen? = null, payload: JsonObject = obj(), operationId: String = UUID.randomUUID().toString()): JsonElement = authorized(
        "/rest/v1/rpc/kitchen_action", "POST", obj("action" to action.j(), "kid" to (kitchen?.id ?: operationId).j(), "expected_revision" to (kitchen?.revision ?: 0).j(), "operation_id" to operationId.j(), "payload" to payload))
    companion object {
        @Volatile private var instance: SupabaseProvider? = null
        fun get(context: Context): SupabaseProvider = instance ?: synchronized(this) { instance ?: SupabaseProvider(context.applicationContext).also { instance = it } }
    }
}

