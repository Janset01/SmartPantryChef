package com.smartpantry.chef.ui.screens

import com.smartpantry.chef.data.PantryMainCategory.*
import com.smartpantry.chef.data.storageLocations
import com.smartpantry.chef.ui.screens.pantry.stockCategories
import org.junit.Assert.*
import org.junit.Test

class StockCategoriesTest {
    @Test fun activeCategoriesPrecedeEmptyAndDepletedOnes() {
        val ordered = stockCategories("Buzdolabı", setOf(VEGETABLES, EGGS, CHEESE), true, setOf(EGGS, CHEESE))
        assertEquals(listOf(CHEESE, EGGS), ordered.take(2))
        assertTrue(VEGETABLES in ordered)
    }

    @Test fun eachLocationShowsOnlyItsDefaultsAndActualStock() {
        val all = stockCategories("Tümü", emptySet(), true)
        assertFalse(all.any { it.title == "Dondurulmuş" })
        assertEquals(setOf(VEGETABLES, FRUITS, RED_MEAT, POULTRY, FISH_SEAFOOD, BAKERY_FLOUR,
            PASTRY, BOILED, PREP, COOKED, BROTH, READY_MEALS, ICE_CREAM),
            stockCategories("Dondurucu", emptySet(), true).toSet())
        for (place in storageLocations) {
            val defaults = stockCategories(place, emptySet(), true)
            assertTrue(defaults.size in 1 until all.size)
            val stocked = setOf(OTHER, CHEESE, OLIVES, RED_MEAT)
            assertEquals(defaults.toSet() + stocked, stockCategories(place, stocked, true).toSet())
            assertEquals(stocked, stockCategories(place, stocked, false).toSet())
        }
        assertTrue(CHEESE in stockCategories("Buzdolabı", emptySet(), true))
        assertTrue(VEGETABLES in stockCategories("Dondurucu", emptySet(), true))
        assertTrue(DRIED in stockCategories("Kiler", emptySet(), true))
        assertTrue(SPICES_SAUCES_OILS in stockCategories("Baharatlık", emptySet(), true))
    }
}
