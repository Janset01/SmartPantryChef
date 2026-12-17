package com.smartpantry.chef

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.smartpantry.chef.data.AppDatabase
import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeMedia
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecipeStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun migration17To18PreservesPersonalRecipesAndAddsNullableAttribution() {
        val name = "community-migration-test.db"
        context.deleteDatabase(name)
        fun helper(version: Int) = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE recipes (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL)")
                        db.execSQL("INSERT INTO recipes VALUES (7, 'Kişisel tarif')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) { AppDatabase.MIGRATION_17_18.migrate(db) }
                }).build())
        try {
            helper(17).use { it.writableDatabase }
            helper(18).use { upgraded ->
                upgraded.writableDatabase.query("SELECT id,name,communitySourceId,communityAuthor FROM recipes").use { row ->
                    assertTrue(row.moveToFirst()); assertEquals(7,row.getInt(0)); assertEquals("Kişisel tarif",row.getString(1))
                    assertTrue(row.isNull(2)); assertTrue(row.isNull(3)); assertFalse(row.moveToNext())
                }
            }
        } finally { context.deleteDatabase(name) }
    }

    private inline fun <T> AppDatabase.withDatabase(block: (AppDatabase) -> T): T =
        try { block(this) } finally { close() }

    @Test
    fun migration14To15_preservesExistingRecipeAndDefaultsToNoEquipment() {
        val name = "equipment-migration-test.db"
        context.deleteDatabase(name)
        fun helper(version: Int) = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE recipes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, category TEXT NOT NULL, preparationTime TEXT NOT NULL, servings TEXT NOT NULL, ingredients TEXT NOT NULL, instructions TEXT NOT NULL, imageUri TEXT)")
                        db.execSQL("INSERT INTO recipes VALUES (42, 'Eski tarif', 'Salata', '10 dk', '2 kişi', 'Domates', 'Doğra', 'content://old-cover')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                        AppDatabase.MIGRATION_14_15.migrate(db)
                    }
                }).build()
        )
        try {
            helper(14).use { it.writableDatabase }
            helper(15).use { upgraded ->
                upgraded.writableDatabase.query("SELECT id, name, imageUri, equipment FROM recipes").use { row ->
                    assertTrue(row.moveToFirst())
                    assertEquals(42, row.getInt(0))
                    assertEquals("Eski tarif", row.getString(1))
                    assertEquals("content://old-cover", row.getString(2))
                    assertEquals("", row.getString(3))
                    assertFalse(row.moveToNext())
                }
            }
        } finally { context.deleteDatabase(name) }
    }

    @Test
    fun equipmentCoverAndSixPreparationImages_surviveEditAndDatabaseReopen() = runBlocking {
        val name = "recipe-media-storage-test.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        try {
            val id = open().withDatabase { db ->
                val id = db.recipeDao().insertRecipe(Recipe(name = "Örnek", category = "Salata",
                    preparationTime = "10 dk", servings = "2 kişi", ingredients = "2 Adet domates",
                    instructions = "Doğra", imageUri = "content://cover", equipment = "Tava|Ocak")).toInt()
                db.recipeMediaDao().insertMedia((1..6).map {
                    RecipeMedia(recipeId = id, mediaType = RecipeMedia.TYPE_IMAGE, uri = "content://step-$it", sortOrder = it - 1)
                })
                val stored = db.recipeDao().getAllRecipes().single()
                db.recipeDao().updateRecipe(stored.copy(name = "Düzenlenmiş"))
                id
            }
            open().withDatabase { db ->
                val recipe = db.recipeDao().getAllRecipes().single()
                assertEquals("Tava|Ocak", recipe.equipment)
                assertEquals("content://cover", recipe.imageUri)
                assertEquals((1..6).map { "content://step-$it" }, db.recipeMediaDao().getMediaForRecipe(id).map { it.uri })
                db.recipeDao().updateRecipe(recipe.copy(imageUri = null))
                assertNull(db.recipeDao().getAllRecipes().single().imageUri)
                assertEquals(6, db.recipeMediaDao().getMediaForRecipe(id).size)
            }
        } finally { context.deleteDatabase(name) }
    }
}
