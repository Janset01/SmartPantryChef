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
    private var selected: Int? = null

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ui.activity, AppDatabase::class.java).build()
    }

    @After fun close() = db.close()

    private fun show() {
        ui.setContent {
            MaterialTheme {
                PantryRecipeSuggestionsScreen({}, { _, portions -> selected = portions },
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

    @Test fun changingPortionsRechecksQuantitiesAndPassesSelection() {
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
        find("Porsiyon seç").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("0")
        ui.onNodeWithText("0 kişilik").assertDoesNotExist()
        ui.onNode(hasSetTextAction()).performTextInput("2")
        find("Tüm malzemeler evde var").assertExists()
        find(title).performClick()
        ui.runOnIdle { assertEquals(2, selected) }
        runBlocking {
            assertEquals(100.0, db.ingredientDao().getAllIngredients().single().remainingQuantity, 0.0)
        }
    }
}
