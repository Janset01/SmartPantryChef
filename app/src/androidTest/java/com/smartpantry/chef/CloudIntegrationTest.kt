package com.smartpantry.chef

import androidx.test.platform.app.InstrumentationRegistry
import com.smartpantry.chef.data.*
import com.smartpantry.chef.data.remote.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.UUID

/** Opt-in live integration test. Credentials come from a temporary no_backup fixture, never source control. */
class CloudIntegrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun accountsShareKitchenAndPublishedRecipesWithoutLeakingDrafts() = runBlocking {
        val fixture = File(context.noBackupFilesDir, "cloud-test-accounts.json")
        assumeTrue("Provision disposable cloud accounts before running this live test", fixture.exists())
        val users = cloudJson.parseToJsonElement(fixture.readText()).jsonArray
        val owner = users[0].jsonObject; val editor = users[1].jsonObject
        val api = SupabaseProvider.get(context)
        val community = CommunityRepository(context)
        val kitchens = KitchenRepository(context)
        val db = AppDatabase.getDatabase(context)
        var localId: Int? = null
        var importedId: Int? = null
        var imagePath: String? = null
        val photo = File(context.noBackupFilesDir, "cloud-test-cover.jpg")
        suspend fun signIn(user: JsonObject) { api.signIn(user.getValue("email").jsonPrimitive.content, user.getValue("password").jsonPrimitive.content) }
        try {
            signIn(owner)
            assertEquals(owner.getValue("id").jsonPrimitive.content, api.user.value!!.id)
            val encrypted = File(context.noBackupFilesDir, "account-session.enc").readBytes().toString(Charsets.ISO_8859_1)
            assertFalse("Session must not be plaintext", encrypted.contains("access_token"))
            assertFalse("Password must not be persisted", encrypted.contains(owner.getValue("password").jsonPrimitive.content))
            var kitchen = cloudJson.decodeFromJsonElement<CloudKitchen>(api.action("create", payload = obj("name" to "Cloud integration ${UUID.randomUUID()}".j())))
            val kid = kitchen.id
            val invite = api.action("invite", kitchen).jsonObject.getValue("token").jsonPrimitive.content
            val rice = CloudItem(name = "Pirinç", quantity = 500.0, unit = "g")
            kitchen = kitchens.mutate("put_stock", kitchen, obj("item" to cloudJson.encodeToJsonElement(rice)))
            assertFalse(kitchens.hasPending(kid))
            val plan = CloudPlan(name = "Pilav", date = "2026-12-17")
            kitchen = kitchens.mutate("put_plan", kitchen, obj("item" to cloudJson.encodeToJsonElement(plan)))
            val oldVersion = kitchen.revision
            val bitmap = android.graphics.Bitmap.createBitmap(16,16,android.graphics.Bitmap.Config.ARGB_8888)
            photo.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,80,it) }; bitmap.recycle()
            val recipe = Recipe(name = "Integration soup ${UUID.randomUUID()}", category = "Çorba", preparationTime = "15 dk", servings = "2", ingredients = "100 g pirinç", instructions = "Pişir", imageUri = android.net.Uri.fromFile(photo).toString())
            localId = db.recipeDao().insertRecipe(recipe).toInt()
            db.recipeIngredientDao().insertRecipeIngredient(RecipeIngredient(recipeId = localId!!, name = "Pirinç", quantity = 100.0, unit = "g"))
            community.publish(recipe.copy(id = localId!!))
            val published = community.mine().single { it.name == recipe.name }
            imagePath = published.image_url
            assertNotNull(imagePath)
            val originalCount = community.mine().size
            community.publish(recipe.copy(id = localId!!))
            assertEquals("Republishing must update the same UUID", originalCount, community.mine().size)
            signIn(editor)
            assertTrue(api.kitchens().none { it.id == kid })
            kitchen = cloudJson.decodeFromJsonElement(api.action("join", payload = obj("token" to invite.j())))
            assertEquals(500.0, kitchen.state.stock.single().quantity, 0.001)
            val cookId = UUID.randomUUID().toString()
            val cook = obj("id" to plan.id.j(), "uses" to JsonArray(listOf(obj("id" to rice.id.j(), "quantity" to 125.j()))))
            val first = cloudJson.decodeFromJsonElement<CloudKitchen>(api.action("cook", kitchen, cook, cookId))
            val second = cloudJson.decodeFromJsonElement<CloudKitchen>(api.action("cook", kitchen, cook, cookId))
            assertEquals(375.0, second.state.stock.single().quantity, 0.001)
            assertEquals(first.revision, second.revision)
            // Simulate process death after server commit but before the acknowledgement was saved.
            val pendingFile = File(context.noBackupFilesDir, "kitchen-pending-${api.user.value!!.id}-$kid.json")
            pendingFile.writeText(obj("action" to "cook".j(), "kitchenId" to kid.j(), "revision" to kitchen.revision.j(), "operationId" to cookId.j(), "payload" to cook).toString())
            val recovered = KitchenRepository(context).retry(kitchen)
            assertEquals(375.0, recovered.state.stock.single().quantity, 0.001)
            assertFalse(kitchens.hasPending(kid))
            try { kitchens.mutate("put_stock", kitchen.copy(revision = oldVersion), obj("item" to cloudJson.encodeToJsonElement(rice))); fail("stale write must fail") }
            catch (e: CloudFailure) { assertEquals("40001", e.code) }
            assertFalse("Rejected conflict must not stay pending", kitchens.hasPending(kid))
            val visible = community.browse().single { it.id == published.id }
            val author = community.authors(listOf(visible.user_id)).getValue(visible.user_id)
            val imported = community.importRecipe(visible, author); importedId = imported.id
            assertEquals(imported.id, community.importRecipe(visible, author).id)
            assertEquals(published.id, imported.communitySourceId)
            assertNotNull(imported.imageUri)
            assertEquals(1, db.recipeIngredientDao().getIngredientsForRecipe(imported.id).size)
            try { community.publish(imported); fail("imported authorship must be protected") } catch (_: IllegalArgumentException) { }
            signIn(owner)
            assertEquals(375.0, api.snapshot(kid).state.stock.single().quantity, 0.001)
            community.unpublish(published)
            api.action("remove_member", first, obj("user_id" to editor.getValue("id")))
            signIn(editor)
            assertTrue(community.browse().none { it.id == published.id })
            try { api.snapshot(kid); fail("removed member must not read") } catch (e: CloudFailure) { assertEquals("42501", e.code) }
        } finally {
            if (imagePath != null) {
                signIn(owner)
                api.authorized("/storage/v1/object/recipe-images", "DELETE", obj("prefixes" to JsonArray(listOf(imagePath!!.j()))))
            }
            api.signOut()
            db.recipeDao().getAllRecipes().filter { it.id == localId || it.id == importedId }.forEach {
                if (it.id == importedId && it.communitySourceId != null) File(context.filesDir, "community-images/${it.communitySourceId}.jpg").delete()
                db.recipeDao().deleteRecipe(it)
            }
            context.getSharedPreferences("community-publications", android.content.Context.MODE_PRIVATE).edit().remove("${owner.getValue("id").jsonPrimitive.content}:$localId").commit()
            photo.delete()
        }
    }
}
