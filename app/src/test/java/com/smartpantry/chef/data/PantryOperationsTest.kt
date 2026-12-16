package com.smartpantry.chef.data

import org.junit.Assert.*
import org.junit.Test

class PantryOperationsTest {
    private fun stock(id: Int, amount: Double, unit: String = "Gram", date: String = "", place: String = "Buzdolabı") =
        Ingredient(id, "Çilek", amount, amount, unit, date, storageLocation = place)
    private fun need(amount: Double, unit: String = "Gram") = RecipeIngredient(recipeId = 1, name = "Çilek", quantity = amount, unit = unit)

    @Test fun consumptionConvertsUnitsAcrossLocationsAndUsesEarlierBatch() {
        val changes = planConsumption(listOf(need(750.0)), listOf(stock(1, 0.5, "Kilogram", "01.01.2099"), stock(2, 500.0, date = "02.01.2099", place = "Dondurucu")))!!
        assertEquals(0.0, changes.first { it.id == 1 }.remainingQuantity, 0.0001)
        assertEquals(250.0, changes.first { it.id == 2 }.remainingQuantity, 0.0001)
    }
    @Test fun insufficientStockAndRepeatedRequirementsDoNotProducePartialDeduction() {
        val pantry = listOf(stock(1, 500.0))
        assertNull(planConsumption(listOf(need(300.0), need(300.0)), pantry))
        assertEquals(500.0, pantry.single().remainingQuantity, 0.0)
    }
    @Test fun expiredBatchesAreExcludedAndUnknownDatesRemainUsable() {
        assertNull(planConsumption(listOf(need(1.0)), listOf(stock(1, 500.0, date = "01.01.2000"))))
        assertNotNull(planConsumption(listOf(need(1.0)), listOf(stock(1, 500.0))))
        assertNull(pantryDate("31.02.2026"))
    }
    @Test fun invalidAndIncompatibleQuantitiesAreRejected() {
        assertNull(planConsumption(listOf(need(Double.NaN)), listOf(stock(1, 500.0))))
        assertNull(planConsumption(listOf(need(1.0, "Litre")), listOf(stock(1, 500.0))))
        assertNull(planConsumption(emptyList(), listOf(stock(1, 500.0))))
    }
}
