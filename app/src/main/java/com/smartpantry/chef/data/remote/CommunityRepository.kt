package com.smartpantry.chef.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.withTransaction
import com.smartpantry.chef.data.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.util.UUID

@Serializable data class SharedIngredient(val name: String, val quantity: Double, val unit: String, val groupName: String = "")
@Serializable data class SharedDetails(val ingredients: List<SharedIngredient> = emptyList(), val equipment: String = "", val tips: String = "", val difficulty: String = "", val prepMinutes: Int? = null, val cookMinutes: Int? = null)
@Serializable data class SharedRecipe(val id: String, val user_id: String, val name: String, val category: String, val preparation_time: String, val servings: String, val ingredients: String, val instructions: String, val published: Boolean = false, val details: SharedDetails = SharedDetails(), val image_url: String? = null)

class CommunityRepository(context: Context) {
    private val appContext = context.applicationContext
    private val api = SupabaseProvider.get(context)
    private val db = AppDatabase.getDatabase(context)
    private val preferences = context.getSharedPreferences("community-publications", Context.MODE_PRIVATE)
    suspend fun browse(offset: Int = 0): List<SharedRecipe> = cloudJson.decodeFromJsonElement(api.authorized("/rest/v1/recipes?published=eq.true&order=created_at.desc,id&limit=50&offset=$offset"))
    suspend fun mine(): List<SharedRecipe> {
        val uid = api.user.value?.id ?: error("Giriş yapmalısınız.")
        return cloudJson.decodeFromJsonElement(api.authorized("/rest/v1/recipes?user_id=eq.$uid&order=created_at.desc&limit=100"))
    }
    suspend fun authors(ids: List<String>): Map<String, String> {
        if (ids.isEmpty()) return emptyMap()
        val rows = api.authorized("/rest/v1/profiles?select=id,display_name,username&id=in.(${ids.distinct().joinToString(",")})").jsonArray
        return rows.associate { val row = it.jsonObject; row.getValue("id").jsonPrimitive.content to (row["display_name"]?.jsonPrimitive?.contentOrNull ?: row["username"]?.jsonPrimitive?.contentOrNull ?: "Üye") }
    }
    suspend fun publish(recipe: Recipe, includeImage: Boolean = true) = publicationLock.withLock {
        require(recipe.communitySourceId == null) { "Başka bir kullanıcının tarifini kendi adınıza yayımlayamazsınız." }
        require(recipe.name.isNotBlank() && recipe.instructions.isNotBlank()) { "Tarifin adı ve yapılışı gerekli." }
        val uid = api.user.value?.id ?: error("Giriş yapmalısınız.")
        val key = "$uid:${recipe.id}"
        val id = preferences.getString(key, null) ?: UUID.randomUUID().toString().also {
            check(preferences.edit().putString(key, it).commit()) { "Yayın kimliği kaydedilemedi." }
        }
        val ingredients = db.recipeIngredientDao().getIngredientsForRecipe(recipe.id).map { SharedIngredient(it.name, it.quantity, it.unit, it.groupName) }
        val imagePath = if (includeImage && !recipe.imageUri.isNullOrBlank()) {
            val bytes = prepareImage(recipe.imageUri)
            val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
            "$uid/$id/$digest.jpg".also { api.uploadImage(it, bytes) }
        } else null
        val body = SharedRecipe(id, uid, recipe.name, recipe.category, recipe.preparationTime, recipe.servings, recipe.ingredients, recipe.instructions, true,
            SharedDetails(ingredients, recipe.equipment, recipe.tips, recipe.difficulty, recipe.prepMinutes, recipe.cookMinutes), imagePath)
        // Stable UUID/path makes retry safe. Device paths are never sent to other users.
        val existing = api.authorized("/rest/v1/recipes?id=eq.$id&select=id").jsonArray
        api.authorized(if (existing.isEmpty()) "/rest/v1/recipes" else "/rest/v1/recipes?id=eq.$id", if (existing.isEmpty()) "POST" else "PATCH", cloudJson.encodeToJsonElement(body))
    }
    suspend fun imageUrl(recipe: SharedRecipe): String? = recipe.image_url?.let { api.signedImage(it) }
    private suspend fun prepareImage(path: String): ByteArray = withContext(Dispatchers.IO) {
        val uri = if (path.startsWith('/')) Uri.fromFile(java.io.File(path)) else Uri.parse(path)
        require(uri.scheme in listOf("content", "file", "android.resource")) { "Bu fotoğraf cihazda okunamıyor. Paylaşımda fotoğraf seçimini kapatabilir veya cihazdan yeni bir kapak seçebilirsiniz." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Kapak fotoğrafı okunamadı." }
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val bitmap = appContext.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: error("Fotoğraf okunamadı.")
        try {
            java.io.ByteArrayOutputStream().use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out))
                out.toByteArray().also { require(it.size <= 5242880) { "Kapak fotoğrafı çok büyük." } }
            }
        } finally { bitmap.recycle() }
    }
    suspend fun unpublish(recipe: SharedRecipe) {
        require(recipe.user_id == api.user.value?.id) { "Yalnızca kendi tarifinizi düzenleyebilirsiniz." }
        api.authorized("/rest/v1/recipes?id=eq.${recipe.id}", "PATCH", obj("published" to JsonPrimitive(false)))
    }
    suspend fun importRecipe(recipe: SharedRecipe, author: String): Recipe = importLock.withLock {
        db.recipeDao().getAllRecipes().firstOrNull { it.communitySourceId == recipe.id }?.let { return@withLock it }
        val image = recipe.image_url?.let {
            val url = api.signedImage(it)
            withContext(Dispatchers.IO) {
                val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                try {
                    connection.connectTimeout = 15000; connection.readTimeout = 20000; connection.instanceFollowRedirects = false
                    check(connection.responseCode == 200) { "Tarif fotoğrafı indirilemedi." }
                    val bytes = connection.inputStream.use { stream ->
                        val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
                        while (true) { val count = stream.read(buffer); if (count < 0) break; output.write(buffer,0,count); require(output.size() <= 5242880) { "Tarif fotoğrafı çok büyük." } }
                        output.toByteArray()
                    }
                    UUID.fromString(recipe.id)
                    val directory = java.io.File(appContext.filesDir, "community-images").apply { mkdirs() }
                    val file = java.io.File(directory, "${recipe.id}.jpg")
                    file.writeBytes(bytes); Uri.fromFile(file).toString()
                } finally { connection.disconnect() }
            }
        }
        // Keep a separate local copy. Saving it again does not create duplicate suggestions.
        db.withTransaction {
            db.recipeDao().getAllRecipes().firstOrNull { it.communitySourceId == recipe.id } ?: run {
                val local = Recipe(name = recipe.name, category = recipe.category, preparationTime = recipe.preparation_time,
                    servings = recipe.servings, ingredients = recipe.ingredients, instructions = recipe.instructions, imageUri = image,
                    equipment = recipe.details.equipment, tips = recipe.details.tips, difficulty = recipe.details.difficulty,
                    prepMinutes = recipe.details.prepMinutes, cookMinutes = recipe.details.cookMinutes, communitySourceId = recipe.id, communityAuthor = author)
                val id = db.recipeDao().insertRecipe(local).toInt()
                db.recipeIngredientDao().insertRecipeIngredients(recipe.details.ingredients.map { RecipeIngredient(recipeId = id, name = it.name, quantity = it.quantity, unit = it.unit, groupName = it.groupName) })
                local.copy(id = id)
            }
        }
    }
    companion object { private val publicationLock = Mutex(); private val importLock = Mutex() }
}
