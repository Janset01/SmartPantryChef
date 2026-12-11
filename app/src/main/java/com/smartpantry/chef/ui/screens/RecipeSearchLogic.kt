package com.smartpantry.chef.ui.screens

import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeCategories
import com.smartpantry.chef.data.RecipeEngagement

internal data class RecipeSearchFilters(
    val category: String = "Tümü",
    val maxMinutes: Int = 0,
    val highRatedOnly: Boolean = false,
    val sort: String = "En yeni"
) {
    val isActive: Boolean
        get() = category != "Tümü" || maxMinutes != 0 || highRatedOnly || sort != "En yeni"
}

/** Shared by Home and Explore so both screens return the same matches and order. */
internal fun searchRecipes(
    recipes: List<Recipe>,
    engagements: Map<Int, RecipeEngagement>,
    search: String,
    filters: RecipeSearchFilters = RecipeSearchFilters()
): List<Recipe> {
    val query = search.trim()
    val matched = recipes.filter { recipe ->
        (query.isEmpty() || recipe.name.contains(query, ignoreCase = true) ||
            RecipeCategories.normalize(recipe.category).contains(query, ignoreCase = true) ||
            recipe.ingredients.contains(query, ignoreCase = true)) &&
            (filters.category == "Tümü" || RecipeCategories.normalize(recipe.category) == filters.category) &&
            (filters.maxMinutes == 0 || (Regex("\\d+").find(recipe.preparationTime)?.value?.toIntOrNull()
                ?: Int.MAX_VALUE) <= filters.maxMinutes) &&
            (!filters.highRatedOnly || (engagements[recipe.id]?.averageRating ?: 0.0) >= 4.0)
    }
    return if (filters.sort == "En yüksek puan") matched.sortedWith(
        compareByDescending<Recipe> { engagements[it.id]?.averageRating ?: 0.0 }
            .thenByDescending { it.id }
    ) else matched.sortedByDescending { it.id }
}
