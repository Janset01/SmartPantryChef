package com.smartpantry.chef.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeMatcherTest {
    private val recipe = Recipe(1, "Test", "Öğle", "", "4 kişi", "", "", null)

    private fun need(name: String, amount: Double, unit: String) =
        RecipeIngredient(recipeId = 1, name = name, quantity = amount, unit = unit)

    private fun stock(name: String, amount: Double, unit: String, expiry: String = "") =
        Ingredient(name = name, initialQuantity = amount, remainingQuantity = amount,
            unit = unit, expirationDate = expiry)

    private fun match(rows: List<RecipeIngredient>, vararg batches: Ingredient) =
        RecipeMatcher.matchRecipe(recipe, rows, batches.toList())

    @Test fun knownVolumeAndWeightMatchBothWays() {
        val rows = listOf(need("su", 200.0, "Mililitre"))
        val water = stock("su", 0.5, "Kilogram")
        assertEquals(100, match(rows, water).compatibilityPercent)
        assertEquals(0.3, planConsumption(rows, listOf(water))!!.single().remainingQuantity, 0.00001)
        assertEquals(0.8, planConsumption(listOf(need("su", 200.0, "Gram")),
            listOf(stock("su", 1.0, "Litre")))!!.single().remainingQuantity, 0.00001)
    }

    @Test fun flourCupsMatchAndConsumeAcrossBatches() {
        val rows = listOf(need("Un", 2.0, "Su bardağı"))
        val first = stock("un", 75.0, "Gram", "01.01.2099").copy(id = 1)
        val last = stock("un", 0.25, "Kilogram").copy(id = 2)
        assertEquals(100, match(rows, first, last).compatibilityPercent)
        val changes = planConsumption(rows, listOf(last, first))!!.associateBy { it.id }
        assertEquals(0.0, changes.getValue(1).remainingQuantity, 0.0)
        assertEquals(0.125, changes.getValue(2).remainingQuantity, 0.000001)
        assertEquals(null, planConsumption(rows, listOf(first)))
        assertEquals(null, planConsumption(listOf(need("karışım", 1.0, "Yemek kaşığı")),
            listOf(stock("karışım", 300.0, "Gram"))))
    }

    @Test fun pilafCountsOnlyRice() {
        val result = match(listOf(
            need("pirinç", 1.0, "Su bardağı"), need("haşlanmış nohut", 1.0, "Su bardağı"),
            need("tereyağı", 1.0, "Yemek kaşığı"), need("su", 2.0, "Su bardağı")
        ), stock("pirinç", 750.0, "Gram"))
        assertEquals(25, result.compatibilityPercent)
        assertEquals(3, result.missingIngredients.size)
    }

    @Test fun expiredSandwichStockIsExcluded() {
        val result = match(listOf(
            need("tavuk göğsü", 200.0, "Gram"), need("ekmek", 2.0, "Dilim"),
            need("marul", 2.0, "Yaprak"), need("domates", 1.0, "Adet"),
            need("yoğurt", 1.0, "Yemek kaşığı")
        ), stock("tavuk göğsü", 500.0, "Gram", "01.01.2000"),
            stock("domates", 6.0, "Adet", "01.01.2000"),
            stock("yoğurt", 500.0, "Gram", "01.01.2000"))
        assertEquals(0, result.compatibilityPercent)
        assertEquals(5, result.missingIngredients.size)
    }

    @Test fun countOnlyExplicitSlicesAndLeaves() {
        val rows = listOf(need("ekmek", 2.0, "Dilim"), need("marul", 2.0, "Yaprak"))
        val two = match(rows, stock("ekmek", 500.0, "Gram"), stock("marul", 3.0, "Adet"))
        assertEquals(MatchStatus.ALMOST_READY, two.status)
        assertEquals(2, two.missingIngredients.size)
        val bread = stock("ekmek", 2.0, "Dilim")
        val one = match(rows, bread)
        assertEquals(MatchStatus.ALMOST_READY, one.status)
        assertEquals(1, one.missingIngredients.size)
        assertEquals(100, match(rows, bread, stock("marul", 2.0, "Yaprak")).compatibilityPercent)
    }

    @Test fun kitchenMeasuresRespectIngredientAndDimension() {
        val result = match(listOf(
            need("pirinç", 1.0, "Çay bardağı"), need("süt", 1.0, "Su bardağı"),
            need("yoğurt", 1.0, "Yemek kaşığı"), need("krema", 2.0, "Tatlı kaşığı"),
            need("haşlanmış pirinç", 1.0, "Su bardağı")
        ), stock("pirinç", 0.09, "kg"), stock("süt", 0.2, "Litre"),
            stock("yoğurt", 15.0, "Gram"), stock("krema", 20.0, "ml"),
            stock("haşlanmış pirinç", 500.0, "Gram"))
        assertEquals("haşlanmış pirinç", result.missingIngredients.single().name)
    }

    @Test fun mixedBatchesAreReservedOnceWithoutMutatingStock() {
        // One cup of rice is 165 g in the shared household table.
        val rice = stock("pirinç", 82.5, "Gram")
        val result = match(listOf(need("pirinç", 123.75, "Gram"),
            need("pirinç", 1.0, "Su bardağı")), rice, stock("pirinç", 1.0, "Çay bardağı"))
        assertEquals(50, result.compatibilityPercent)
        assertEquals(MissingIngredient("pirinç", 0.75, "Su bardağı"), result.missingIngredients.single())
        assertEquals(82.5, rice.remainingQuantity, 0.0)
    }
}
