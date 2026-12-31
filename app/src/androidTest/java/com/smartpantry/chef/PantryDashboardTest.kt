package com.smartpantry.chef

import androidx.activity.ComponentActivity
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import com.smartpantry.chef.ui.screens.NewPurchaseDialog
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.smartpantry.chef.ui.screens.PantryScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PantryDashboardTest {
    @Test fun moveDialogAcceptsPartialAndFullQuantities() {
        val item = com.smartpantry.chef.data.Ingredient(name = "Kıyma", initialQuantity = 2.0,
            remainingQuantity = 2.0, unit = "Kilogram", expirationDate = "")
        val stock = com.smartpantry.chef.data.ProductStock(listOf(item))
        var moved = 0.0
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.StockAmountDialog(stock, false, false, {}, moveTo = "Dondurucu") { value, _ ->
                moved = value
            }
        } }
        compose.onNodeWithText("Miktar").performTextInput("1,5")
        compose.onNodeWithText("Taşı").performClick()
        compose.runOnIdle { assertEquals(1.5, moved, 0.0) }
        compose.onNodeWithText("Tüm miktarı seç").performScrollTo().performClick()
        compose.onNodeWithText("Taşı").performClick()
        compose.runOnIdle { assertEquals(2.0, moved, 0.0) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @org.junit.Before fun allowNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("pm grant com.smartpantry.chef android.permission.POST_NOTIFICATIONS").close()
        }
    }

    @Test fun halfPortionDeductsOneCup() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.smartpantry.chef.data.AppDatabase::class.java).build()
        val count = mutableStateOf(4)
        val cooking = mutableStateOf(false)
        val original = listOf(com.smartpantry.chef.data.RecipeIngredient(recipeId = 1, name = "Un",
            quantity = 2.0, unit = "Su bardağı"))
        var done = false
        try {
            kotlinx.coroutines.runBlocking {
                com.smartpantry.chef.data.PantryRepository(db).add(com.smartpantry.chef.data.Ingredient(
                    name = "Un", initialQuantity = 1000.0, remainingQuantity = 1000.0, unit = "Gram", expirationDate = ""), "flour")
            }
            compose.setContent { MaterialTheme {
                com.smartpantry.chef.ui.screens.ServingSelector(count.value) { count.value = it }
                if (cooking.value) com.smartpantry.chef.ui.screens.ConfirmConsumptionDialog(db, "Ekmek",
                    com.smartpantry.chef.ui.screens.portionIngredients(original, 4, count.value), "half", {}, { done = true })
            } }
            repeat(2) { compose.onNodeWithText("−").performClick() }
            compose.onNodeWithText("2 kişilik").assertExists()
            compose.runOnIdle { cooking.value = true }
            compose.onNodeWithText("Ölçü karşılığı ≈ 100 g").assertExists()
            compose.onNodeWithText("Onayla ve stoktan düş").performClick()
            compose.waitUntil(5000) { done }
            kotlinx.coroutines.runBlocking {
                assertEquals(900.0, db.ingredientDao().getAllIngredients().single().remainingQuantity, 0.00001)
            }
        } finally { db.close() }
    }

    @Test fun recipeCupsDeductFlourInGrams() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.smartpantry.chef.data.AppDatabase::class.java).build()
        var done = false
        try {
            kotlinx.coroutines.runBlocking {
                com.smartpantry.chef.data.PantryRepository(db).add(com.smartpantry.chef.data.Ingredient(
                    name = "Un", initialQuantity = 1000.0, remainingQuantity = 1000.0, unit = "Gram", expirationDate = ""), "flour")
            }
            compose.setContent { MaterialTheme {
                com.smartpantry.chef.ui.screens.ConfirmConsumptionDialog(db, "Ekmek",
                    listOf(com.smartpantry.chef.data.RecipeIngredient(recipeId = 1, name = "Un", quantity = 2.0, unit = "Su bardağı")),
                    "bread", {}, { done = true })
            } }
            compose.onNodeWithText("Ölçü karşılığı ≈ 200 g").assertExists()
            compose.onNodeWithText("Onayla ve stoktan düş").performClick()
            compose.waitUntil(5000) { done }
            kotlinx.coroutines.runBlocking {
                assertEquals(800.0, db.ingredientDao().getAllIngredients().single().remainingQuantity, 0.00001)
            }
        } finally { db.close() }
    }

    @Test fun cookingConfirmationUsesUserEditedAmount() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, com.smartpantry.chef.data.AppDatabase::class.java).build()
        var completed = false
        try {
            kotlinx.coroutines.runBlocking {
                com.smartpantry.chef.data.PantryRepository(db).add(com.smartpantry.chef.data.Ingredient(
                    name = "Süt", initialQuantity = 1.0, remainingQuantity = 1.0, unit = "Litre", expirationDate = ""), "test-add")
            }
            compose.setContent { MaterialTheme {
                com.smartpantry.chef.ui.screens.ConfirmConsumptionDialog(db, "Muhallebi",
                    listOf(com.smartpantry.chef.data.RecipeIngredient(recipeId = 1, name = "Süt", quantity = 0.5, unit = "Litre")),
                    "test-cook", {}, { completed = true })
            } }
            compose.onNodeWithText("Süt (Litre)").performTextReplacement("0.25")
            compose.onNodeWithText("Onayla ve stoktan düş").performClick()
            compose.waitUntil(5000) { completed }
            kotlinx.coroutines.runBlocking {
                assertEquals(0.75, db.ingredientDao().getAllIngredients().single().remainingQuantity, 0.0001)
            }
        } finally { db.close() }
    }

    @Test fun flourCupNeedsNoManualWeight() {
        val item = com.smartpantry.chef.data.Ingredient(name = "Un", unit = "Kilogram",
            initialQuantity = 1.0, remainingQuantity = 1.0, expirationDate = "")
        val stock = com.smartpantry.chef.data.ProductStock(listOf(item))
        var confirmed = 0.0
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.StockAmountDialog(stock, false, false, {}) { amount, _ -> confirmed = amount }
        } }
        compose.onNodeWithText("Kilogram ▾").performClick()
        compose.onNodeWithText("Su bardağı").performScrollTo().performClick()
        compose.onNodeWithText("Miktar").performTextReplacement("1")
        compose.onNodeWithText("≈ 100 Gram", substring = true).assertExists()
        compose.onNodeWithText("0,9 Kilogram", substring = true).assertExists()
        compose.onNodeWithText("Stoktan düş").performClick()
        compose.runOnIdle { assertEquals(0.1, confirmed, 0.000001) }
    }

    @Test fun useMillilitresAndPreviewLitres() = checkAmount(false)
    @Test fun discardMillilitresAndPreviewLitres() = checkAmount(true)

    private fun checkAmount(discard: Boolean) {
        val milk = com.smartpantry.chef.data.Ingredient(name = "Süt", unit = "Litre",
            initialQuantity = 2.0, remainingQuantity = 2.0, expirationDate = if (discard) "01.01.2000" else "")
        val stock = com.smartpantry.chef.data.ProductStock(listOf(milk))
        var confirmed = 0.0
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.StockAmountDialog(stock, discard, false, {}) { amount, _ ->
                confirmed = amount
            }
        } }
        compose.onNodeWithText("Litre ▾").performClick()
        compose.onNodeWithText("Mililitre").performClick()
        compose.onNodeWithText("Miktar").performTextReplacement("200")
        compose.onNodeWithText("1,8 Litre", substring = true).assertExists()
        compose.onNodeWithText(if (discard) "Onayla" else "Stoktan düş").performClick()
        compose.runOnIdle { assertEquals(0.2, confirmed, 0.000001) }
    }

    @Test fun stockSearchFindsFoodAcrossLocations() {
        val milk = com.smartpantry.chef.data.Ingredient(id = 1, name = "Süt", unit = "Litre",
            initialQuantity = 1.0, remainingQuantity = 1.0, expirationDate = "")
        val entries = listOf(milk, milk.copy(id = 2, storageLocation = "Dondurucu"),
            milk.copy(id = 3, name = "Elma"))
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.pantry.StockSearch(entries, true, {}, {}, {}, {}, {}, { _, _ -> }) {
                androidx.compose.material3.Text("Stok listesi")
            }
        } }
        compose.onNode(hasSetTextAction()).performTextInput("sut")
        compose.onNodeWithText("2 sonuç").assertExists()
        compose.onNodeWithText("Dondurucuya taşı").assertHasClickAction()
        compose.onNodeWithText("Çözdürmeye aldım").assertHasClickAction()
        compose.onNodeWithText("Buzdolabı").assertExists()
        compose.onNodeWithText("Dondurucu").assertExists()
        compose.onNodeWithText("Elma").assertDoesNotExist()
        compose.onNodeWithContentDescription("Aramayı temizle").performClick()
        compose.onNodeWithText("Stok listesi").assertExists()
    }

    @Test fun productShowsTotalAndIndividualPurchases() {
        val milk = com.smartpantry.chef.data.Ingredient(id = 1, name = "Süt", unit = "Litre",
            initialQuantity = 1.0, remainingQuantity = 1.0, purchaseDate = "01.01.2026",
            expirationDate = "20.01.2099")
        val soon = java.time.LocalDate.now().plusDays(2).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.uuuu"))
        val purchases = listOf(milk, milk.copy(id = 2, purchaseDate = "02.01.2026",
            expirationDate = soon, initialQuantity = 2.0, remainingQuantity = 2.0))
        val repeat = mutableStateOf<com.smartpantry.chef.data.ProductStock?>(null)
        var added: com.smartpantry.chef.data.Ingredient? = null
        var selected: com.smartpantry.chef.data.ProductStock? = null
        compose.setContent { MaterialTheme {
            androidx.compose.foundation.layout.Column(
                androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
            ) {
                com.smartpantry.chef.ui.screens.pantry.PantryInventoryTable(
                    ingredients = purchases + milk.copy(id = 3, name = "Yoğurt", expirationDate = "01.01.2000"),
                    location = "Buzdolabı", showEmptyCategories = false,
                    onExpired = { _, _ -> }, onAddCategory = {}, onNewPurchase = { repeat.value = it }, onUseClick = { selected = it }, onEditClick = {}, onDeleteClick = {})
            }
            repeat.value?.let { stock ->
                NewPurchaseDialog(stock, { repeat.value = null }) { item, _ -> added = item; repeat.value = null }
            }
        } }
        compose.onNodeWithText("Toplam 3 Litre").assertDoesNotExist()
        compose.onNode(hasText("!  1") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Yoğurt").assertExists()
        compose.onNodeWithText("Kullandım").assertDoesNotExist()
        compose.onNodeWithText("Çöpe attım").assertHasClickAction()
        compose.onNodeWithText("Alışveriş listesine ekle").assertHasClickAction()
        compose.onNodeWithText("Süt").assertDoesNotExist()
        compose.onNodeWithText("Kapat").performClick()
        compose.onNode(hasText("⏰ 1") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Toplam 2 Litre").assertExists()
        compose.onNodeWithText("Yoğurt").assertDoesNotExist()
        compose.onNodeWithText("Kapat").performClick()
        compose.onNodeWithText("🥛 Süt Ürünleri").performScrollTo().performClick()
        compose.onNodeWithText("Kapat").performClick()
        compose.onNodeWithText("Toplam 3 Litre").assertDoesNotExist()
        compose.onNodeWithText("🥛 Süt Ürünleri").performClick()
        compose.onNodeWithText("Toplam 3 Litre").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("01.01.2026", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Süt").performClick()
        purchases.forEach {
            compose.onNodeWithText(it.purchaseDate, substring = true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(it.expirationDate, substring = true).performScrollTo().assertIsDisplayed()
        }
        compose.onNodeWithText("Süt").performScrollTo().performClick()
        compose.onNodeWithText("01.01.2026", substring = true).assertDoesNotExist()
        compose.onNode(hasText("Kullandım") and isEnabled()).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(2, 1), selected?.usable?.map { it.id }) }
        compose.onAllNodesWithText("+ Yeni alış ekle").onLast().performScrollTo().performClick()
        compose.onNode(hasText("Alış tarihi") and hasSetTextAction()).performTextReplacement("03.01.2026")
        compose.onNodeWithText("Son kullanma tarihi").performTextReplacement("21.01.2099")
        compose.onNodeWithText("Miktar").performTextReplacement("1,5")
        compose.onNodeWithText("Kaydet").performClick()
        compose.runOnIdle {
            assertEquals(milk.copy(id = 0, purchaseDate = "03.01.2026", expirationDate = "21.01.2099",
                initialQuantity = 1.5, remainingQuantity = 1.5), added)
        }
    }

    @Test fun fullCatalogKeepsFreezerForOlives() {
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.PantryStockScreen({}, {}, initialLocation = "Dondurucu")
        } }
        compose.onNodeWithText("+ Tüm katalogdan ekle").performScrollTo().performClick()
        compose.onNodeWithText("Yiyecek ara").performTextInput("zeytin")
        compose.onNode(hasScrollToIndexAction() and hasScrollAction() and
            SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)
        ).performScrollToNode(hasText("yeşil zeytin"))
        compose.onNodeWithText("yeşil zeytin").performClick()
        compose.onNodeWithText("Malzeme Adı").assertTextContains("yeşil zeytin")
        compose.onNodeWithText("Saklama konumu").assertTextContains("Dondurucu")
    }

    private val isolated = lazy {
        androidx.room.Room.inMemoryDatabaseBuilder(compose.activity, com.smartpantry.chef.data.AppDatabase::class.java).build()
    }

    @org.junit.After fun closeIsolatedStock() {
        if (isolated.isInitialized()) isolated.value.close()
    }

    @Test fun emptyStockShowsCatalogGroupsAndOpensRedMeat() {
        val db = isolated.value
        compose.setContent { MaterialTheme {
            com.smartpantry.chef.ui.screens.PantryStockScreen({}, {}, initialLocation = "Dondurucu", database = db)
        } }
        compose.onNodeWithText("🧀 Peynirler").assertDoesNotExist()
        compose.onNodeWithText("🫒 Zeytinler").assertDoesNotExist()
        compose.onNodeWithText("🥩 Kırmızı Et").performScrollTo().performClick()
        compose.onNodeWithText("Kategori seç ▾").assertDoesNotExist()
        compose.onNodeWithText("Yiyecek ara").performTextInput("zeytin")
        compose.onNodeWithText("Sonuç bulunamadı", substring = true).assertExists()
        compose.onNodeWithText("Yiyecek ara").performTextReplacement("kıy")
        compose.onNodeWithText("kıyma").performClick()
        compose.onNodeWithText("Malzeme Adı").assertTextContains("kıyma")
        compose.onNodeWithText("Saklama konumu").assertTextContains("Dondurucu")
    }

    @Test fun overviewOffersOnlyReceiptAndManualEntry() {
        var receipt = 0
        compose.setContent { MaterialTheme {
            PantryScreen({}, {}, { receipt++ })
        } }
        compose.onNodeWithText("Ürün Ekle").performScrollTo().performClick()
        compose.onNodeWithText("Barkod okut").assertDoesNotExist()
        compose.onNodeWithText("Ambalaj tara").assertDoesNotExist()
        compose.onNodeWithText("Fiş tara").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, receipt) }
        compose.onNodeWithText("Ürün Ekle").performScrollTo().performClick()
        compose.onNodeWithText("Elle ekle").performClick()
        compose.onNodeWithText("Gıda kataloğundan seç").performScrollTo().performClick()
        compose.onNodeWithText("Yiyecek ara").performTextInput("bezelye")
        compose.onNodeWithText("dondurulmuş bezelye").performScrollTo().performClick()
        compose.onNodeWithText("Malzeme Adı").assertTextContains("dondurulmuş bezelye")
        compose.onNodeWithText("Saklama konumu").assertTextContains("Buzdolabı")
        compose.onNodeWithText("Saklama konumu").performScrollTo().assertExists()
        compose.onNodeWithText("Haftalık Plan", substring = false).performClick()
        compose.onNodeWithText("Haftalık Yemek Planım").assertExists()
        compose.onNodeWithText("Alışveriş", substring = false).performClick()
        compose.onNodeWithText("+ Ürün ekle").performClick()
        compose.onNodeWithText("Alışverişe ürün ekle").assertExists()
        compose.onNodeWithText("Vazgeç").performClick()
        compose.onNodeWithText("Özet", substring = false).performClick()
        compose.onNodeWithText("Bugün ne pişirsem?").assertExists()
        compose.onNodeWithText("Stoklarım").assertExists()
        compose.onNodeWithText("Ortak Mutfak").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Haftalık Plan").performScrollTo().performClick()
        compose.onNodeWithText("Haftalık Yemek Planım").assertExists()
    }
}
