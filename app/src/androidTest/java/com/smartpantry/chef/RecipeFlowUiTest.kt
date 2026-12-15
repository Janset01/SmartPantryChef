package com.smartpantry.chef

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.smartpantry.chef.ui.MainScreen
import com.smartpantry.chef.ui.screens.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Before
import org.junit.Test

class RecipeFlowUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Before fun allowNotificationsForPantryNavigation() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("pm grant com.smartpantry.chef android.permission.POST_NOTIFICATIONS").close()
        }
    }

    private fun tab(label: String) = compose.onNode(
        isSelectable() and hasAnyDescendant(hasContentDescription(label)), useUnmergedTree = true)

    @Test fun preparationTypingAndMiddleInsertion_preserveRawLinesAndNumbering() {
        var raw = ""
        compose.setContent {
            var value by remember { mutableStateOf("") }
            MaterialTheme { RecipeInstructionsField(value) { value = it; raw = it } }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("Karıştır")
        field.performTextInput("\n")
        field.performTextInput("Pişir")
        compose.runOnIdle { assertEquals("Karıştır\nPişir", raw) }
        field.performTextInputSelection(androidx.compose.ui.text.TextRange(9))
        field.performTextInput("Dinlendir\n")
        compose.runOnIdle { assertEquals("Karıştır\nDinlendir\nPişir", raw) }
        field.performTextReplacement("")
        field.performTextInput("Servis et")
        compose.runOnIdle { assertEquals("Servis et", raw) }
    }

    @Test fun groupedEditor_removesCorrectIngredientFromInterleavedGroups() {
        compose.setContent {
            val items = remember { mutableStateListOf(
                RecipeIngredientInput("Süt", 1.0, "Adet", "Pasta Kreması"),
                RecipeIngredientInput("Un", 1.0, "Adet", "Pasta Keki"),
                RecipeIngredientInput("Şeker", 1.0, "Adet", "Pasta Kreması")) }
            MaterialTheme { Column { GroupedIngredientEditor(items) { items.removeAt(it) } } }
        }
        compose.onNodeWithText("Pasta Kreması").assertExists()
        compose.onNodeWithText("Pasta Keki").assertExists()
        compose.onAllNodesWithText("Sil")[1].performClick()
        compose.onNodeWithText("1 Adet Şeker").assertDoesNotExist()
        compose.onNodeWithText("1 Adet Un").assertExists()
        compose.onNodeWithText("1 Adet Süt").assertExists()
    }

    @Test fun preview_includesEquipmentBothGroupsAndPreparation() {
        compose.setContent { MaterialTheme {
            RecipePreviewDialog("Pasta", "Tatlı", "30", "4", "Fırın|Çırpıcı",
                listOf(RecipeIngredientInput("Süt", 1.0, "Litre", "Pasta Kreması"),
                    RecipeIngredientInput("Un", 2.0, "Su bardağı", "Pasta Keki")),
                "1. Karıştır\n2. Pişir", null, emptyList(), null) {}
        } }
        compose.onNodeWithText("Gerekli ekipmanlar: Fırın, Çırpıcı").assertExists()
        compose.onNodeWithText("Pasta Kreması").assertExists()
        compose.onNodeWithText("Pasta Keki").assertExists()
        compose.onNodeWithText("1. Karıştır").assertExists()
        compose.onNodeWithText("2. Pişir").assertExists()
    }

    @Test fun bottomTabRoots_systemBackReturnsHome() {
        compose.setContent { MaterialTheme { MainScreen() } }
        for (tab in listOf("Keşfet", "Tarif Ekle", "Buzdolabım", "Profil")) {
            println("Checking root back: $tab")
            tab(tab).performClick()
            tab(tab).assertIsSelected()
            compose.runOnIdle {
                assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
                compose.activity.onBackPressedDispatcher.onBackPressed()
            }
            tab("Ana Sayfa").assertIsSelected()
        }
    }

    @Test fun exploreSearch_backClosesSearchBeforeReturningHome() {
        compose.setContent { MaterialTheme { MainScreen() } }
        tab("Keşfet").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("a")
        compose.runOnIdle {
                assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
                compose.activity.onBackPressedDispatcher.onBackPressed()
            }
        tab("Keşfet").assertIsSelected()
        compose.onNode(hasSetTextAction()).assert(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        compose.runOnIdle {
                assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
                compose.activity.onBackPressedDispatcher.onBackPressed()
            }
        tab("Ana Sayfa").assertIsSelected()
    }
}
