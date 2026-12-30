package com.smartpantry.chef

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import com.smartpantry.chef.data.*
import com.smartpantry.chef.ui.screens.PantryRecipeSuggestionsScreen
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.assertEquals

class SuggestionsTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var db: AppDatabase
    private var add = false
    private var selected: String? = null

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ui.activity, AppDatabase::class.java).build()
    }

    @After fun close() = db.close()

    private fun show() {
        ui.setContent {
            MaterialTheme {
                PantryRecipeSuggestionsScreen({}, { selected = it.name },
                    { add = true }, database = db)
            }
        }
    }

    private fun find(text: String): SemanticsNodeInteraction {
        ui.waitUntil(10000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        return ui.onNodeWithText(text)
    }

    @Test fun emptyPantryOffersAdd() {
        show()
        find("Ürün ekle").performClick()
        ui.runOnIdle { Assert.assertTrue(add) }
    }

    @Test fun stockSearchShowsIngredientsAndOpensRecipeWithoutConsuming() {
        val title = "Ev yapımı bol kabaran uzun isimli kahvaltılık sade pankek tarifi"
        runBlocking {
            val id = db.recipeDao().insertRecipe(Recipe(name = title, category = "Kahvaltı",
                preparationTime = "15 dk", servings = "4 kişi", ingredients = "2 su bardağı un",
                instructions = "Karıştır", imageUri = null)).toInt()
            db.recipeIngredientDao().insertRecipeIngredients(listOf(
                RecipeIngredient(recipeId = id, name = "Un", quantity = 2.0, unit = "Su bardağı")))
            db.ingredientDao().insertIngredient(Ingredient(name = "Un", initialQuantity = 100.0,
                remainingQuantity = 100.0, unit = "Gram", expirationDate = ""))
        }
        show()
        find("Stok uyumu %0 · 1 eksik").assertExists()
        ui.onNodeWithText("Porsiyon seç").assertDoesNotExist()
        ui.onNode(hasSetTextAction()).performTextInput("pankek")
        find(title).assertExists()
        ui.onNode(hasSetTextAction()).performTextReplacement("u")
        find("Un").performClick()
        find("Stok uyumu %0 · 1 eksik").assertExists()
        find(title).performClick()
        ui.runOnIdle { assertEquals(title, selected) }
        runBlocking {
            assertEquals(100.0, db.ingredientDao().getAllIngredients().single().remainingQuantity, 0.0)
        }
    }
}
