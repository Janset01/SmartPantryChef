package com.smartpantry.chef.ui.screens

import com.smartpantry.chef.data.Ingredient
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryFiltersTest {
    private val milk = Ingredient(name = "Süt", initialQuantity = 10.0,
        remainingQuantity = 2.0, unit = "Litre", expirationDate = "10.01.2026")

    @Test fun upcomingIncludesTodayAndDayFiveOnlyForAvailableItems() {
        val today = LocalDate.of(2026, 1, 10)
        assertTrue(milk.isUpcoming(today))
        assertTrue(milk.isUpcoming(today.minusDays(5)))
        assertFalse(milk.isUpcoming(today.minusDays(6)))
        assertFalse(milk.isUpcoming(today.plusDays(1)))
        assertFalse(milk.copy(expirationDate = "").isUpcoming(today))
        assertFalse(milk.copy(remainingQuantity = 0.0).isUpcoming(today))
    }

    @Test fun lowStockExcludesEmptyAndAboveTwentyPercent() {
        assertTrue(milk.isLow())
        assertFalse(milk.copy(remainingQuantity = 0.0).isLow())
        assertFalse(milk.copy(remainingQuantity = 2.1).isLow())
    }
}
