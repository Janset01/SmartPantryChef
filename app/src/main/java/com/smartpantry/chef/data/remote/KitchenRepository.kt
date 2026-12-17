package com.smartpantry.chef.data.remote

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.util.UUID

@Serializable private data class PendingKitchenAction(val action: String, val kitchenId: String, val revision: Long, val operationId: String, val payload: JsonObject)

/** A single durable operation per kitchen. An ambiguous timeout can be retried without double cooking. */
class KitchenRepository(context: Context) {
    private val directory = context.noBackupFilesDir
    private val api = SupabaseProvider.get(context)
    private fun file(kid: String): File {
        val uid = api.user.value?.id ?: error("Giriş yapmalısınız.")
        // Server-issued UUIDs only; never allow arbitrary filesystem paths.
        UUID.fromString(uid); UUID.fromString(kid)
        return File(directory, "kitchen-pending-$uid-$kid.json")
    }
    fun hasPending(kid: String): Boolean = file(kid).exists()
    suspend fun mutate(action: String, kitchen: CloudKitchen, payload: JsonObject): CloudKitchen = lock.withLock {
        check(!hasPending(kitchen.id)) { "Önce bekleyen işlemi yeniden deneyin veya güncel durumu alıp vazgeçin." }
        val pending = PendingKitchenAction(action, kitchen.id, kitchen.revision, UUID.randomUUID().toString(), payload)
        val target = file(kitchen.id)
        withContext(Dispatchers.IO) {
            val atomic = AtomicFile(target); val stream = atomic.startWrite()
            try { stream.write(cloudJson.encodeToString(pending).toByteArray(Charsets.UTF_8)); atomic.finishWrite(stream) }
            catch (e: Exception) { atomic.failWrite(stream); throw e }
        }
        execute(pending, target)
    }
    suspend fun retry(kitchen: CloudKitchen): CloudKitchen = lock.withLock {
        val target = file(kitchen.id)
        val pending = withContext(Dispatchers.IO) { cloudJson.decodeFromString<PendingKitchenAction>(AtomicFile(target).readFully().toString(Charsets.UTF_8)) }
        execute(pending, target)
    }
    suspend fun discardAndRefresh(kitchen: CloudKitchen): CloudKitchen = lock.withLock {
        val current = api.snapshot(kitchen.id)
        withContext(Dispatchers.IO) { check(file(kitchen.id).delete() || !file(kitchen.id).exists()) }
        current
    }
    private suspend fun execute(pending: PendingKitchenAction, target: File): CloudKitchen {
        try {
            val result = cloudJson.decodeFromJsonElement(CloudKitchen.serializer(), api.action(pending.action,
                CloudKitchen(pending.kitchenId, "", "", pending.revision), pending.payload, pending.operationId))
            withContext(Dispatchers.IO) { check(target.delete() || !target.exists()) }
            return result
        } catch (e: CloudFailure) {
            // 5xx/network failures may have committed. Keep their original operation id for retry.
            if (e.code == "40001" || (e.status in 400..499 && e.status != 408 && e.status != 429)) withContext(Dispatchers.IO) { target.delete() }
            throw e
        }
    }
    companion object { private val lock = Mutex() }
}
