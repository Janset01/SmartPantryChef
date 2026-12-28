package com.smartpantry.chef.ui.screens.pantry

import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.PantryMainCategory
import com.smartpantry.chef.data.PantryMainCategory.*

private val locationCategories = mapOf(
    "Buzdolabı" to setOf(
        VEGETABLES, FRUITS, DAIRY_BREAKFAST, CHEESE, OLIVES, RED_MEAT,
        POULTRY, FISH_SEAFOOD, DELI, BEVERAGES, COOKED
    ),
    "Dondurucu" to setOf(
        VEGETABLES, FRUITS, RED_MEAT, POULTRY, FISH_SEAFOOD, BAKERY_FLOUR, FROZEN, COOKED
    ),
    "Kiler" to setOf(
        GRAINS_LEGUMES, BAKERY_FLOUR, CANNED_DRY, SPICES_SAUCES_OILS,
        BEVERAGES, SNACKS_DESSERTS, READY_MEALS, DRIED, NUTS
    ),
    "Baharatlık" to setOf(SPICES_SAUCES_OILS, NUTS)
)

// Location preferences apply only to empty rows. Never hide actual stock.
internal fun stockCategories(
    location: String,
    stocked: Set<PantryMainCategory>,
    browsing: Boolean
): List<PantryMainCategory> {
    val defaults = locationCategories[location]
    return IngredientCategoryClassifier.groupedCategoryOrder().filter { category ->
        category in stocked || (browsing && category != OTHER && (defaults == null || category in defaults))
    }
}
