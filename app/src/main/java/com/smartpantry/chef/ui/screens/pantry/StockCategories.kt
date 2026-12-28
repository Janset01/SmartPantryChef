package com.smartpantry.chef.ui.screens.pantry

import com.smartpantry.chef.data.IngredientCategoryClassifier
import com.smartpantry.chef.data.PantryMainCategory
import com.smartpantry.chef.data.PantryMainCategory.*

private val locationCategories = mapOf(
    "Buzdolabı" to setOf(
        VEGETABLES, GREENS, FRUITS, DAIRY_BREAKFAST, BREAKFAST, EGGS, CHEESE, OLIVES, RED_MEAT,
        POULTRY, FISH_SEAFOOD, DELI, BEVERAGES, SAUCES, PICKLES, DESSERTS, COOKED
    ),
    "Dondurucu" to setOf(
        VEGETABLES, FRUITS, RED_MEAT, POULTRY, FISH_SEAFOOD, BAKERY_FLOUR, PASTRY,
        BOILED, PREP, COOKED, BROTH, READY_MEALS, ICE_CREAM
    ),
    "Kiler" to setOf(
        GRAINS_LEGUMES, LEGUMES, PASTA, BAKERY_FLOUR, FLOUR, BAKING, CANNED_DRY,
        BASICS, OILS, SAUCES, SEEDS, BREAKFAST, DRIED_FRUIT,
        BEVERAGES, SNACKS_DESSERTS, READY_MEALS, DRIED, NUTS
    ),
    "Baharatlık" to setOf(SPICES_SAUCES_OILS, SEEDS)
)

// Location preferences apply only to empty rows. Never hide actual stock.
internal fun stockCategories(
    location: String,
    stocked: Set<PantryMainCategory>,
    browsing: Boolean,
    active: Set<PantryMainCategory> = stocked
): List<PantryMainCategory> {
    val defaults = locationCategories[location]
    return IngredientCategoryClassifier.groupedCategoryOrder().filter { category ->
        category in stocked || (browsing && category != OTHER && (defaults == null || category in defaults))
    }.sortedBy { it !in active }
}
