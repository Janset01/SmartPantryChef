package com.smartpantry.chef.ui.screens

import com.smartpantry.chef.data.Recipe
import com.smartpantry.chef.data.RecipeEngagement
import org.junit.Assert.*
import org.junit.Test

class RecipeSearchLogicTest {
    private fun recipe(id: Int, name: String, category: String, minutes: String, ingredients: String) =
        Recipe(id, name, category, minutes, "2 kişi", ingredients, "Hazırla", null)

    private val recipes = listOf(
        recipe(1, "Mercimek Çorbası", "Çorba", "15 dk", "mercimek, su"),
        recipe(2, "Domates Salatası", "Salata", "10 dk", "domates, salatalık"),
        recipe(3, "Fırında Tavuk", "Ana yemek", "60 dk", "tavuk"),
        recipe(4, "Peynirli Börek", "fırın", "30 dk", "peynir, un"),
        recipe(5, "Meyve Tabağı", "Fit", "belirsiz", "elma, x sos"),
        recipe(6, "Uzun Pişen", "Ana yemek", "61 dk", "patates")
    )
    private val ratings = mapOf(1 to 4.5, 2 to 4.0, 3 to 3.9, 4 to 4.5, 6 to 5.0)
        .mapValues { (id, rating) -> RecipeEngagement(recipeId = id, averageRating = rating) }
    private fun ids(query: String = "", filters: RecipeSearchFilters = RecipeSearchFilters()) =
        searchRecipes(recipes, ratings, query, filters).map { it.id }

    @Test fun emptyQuery_returnsAllNewestFirst() = assertEquals(listOf(6, 5, 4, 3, 2, 1), ids())
    @Test fun oneLetterImmediatelyMatchesIngredients() = assertEquals(listOf(5), ids("x"))
    @Test fun nameMatchingIgnoresCaseAndSurroundingWhitespace() = assertEquals(listOf(3), ids("  tAVuk  "))
    @Test fun turkishCategoryCanBeSearched() = assertEquals(listOf(1), ids("ÇORBA"))
    @Test fun ingredientMatchingFindsRecipeWithoutNameMatch() = assertEquals(listOf(2), ids("salatalık"))
    @Test fun legacyCategoryIsNormalizedForSearchAndFilter() {
        assertEquals(listOf(4), ids("kahvaltılık"))
        assertEquals(listOf(4), ids(filters = RecipeSearchFilters(category = "Kahvaltılık ve hamur işleri")))
    }
    @Test fun whitespaceOnlyQueryDoesNotHideRecipes() = assertEquals(ids(), ids("   "))
    @Test fun noMatchReturnsEmpty() = assertTrue(ids("zzzxxyy").isEmpty())
    @Test fun categoryFilterWorksWithoutQuery() = assertEquals(listOf(6, 3), ids(filters = RecipeSearchFilters(category = "Ana yemek")))
    @Test fun allTimeBoundariesAreInclusiveAndUnknownTimeIsExcluded() {
        assertEquals(listOf(2, 1), ids(filters = RecipeSearchFilters(maxMinutes = 15)))
        assertEquals(listOf(4, 2, 1), ids(filters = RecipeSearchFilters(maxMinutes = 30)))
        assertEquals(listOf(4, 3, 2, 1), ids(filters = RecipeSearchFilters(maxMinutes = 60)))
    }
    @Test fun ratingBoundaryIncludesFourAndExcludesUnratedRecipes() =
        assertEquals(listOf(6, 4, 2, 1), ids(filters = RecipeSearchFilters(highRatedOnly = true)))
    @Test fun ratingSortBreaksTiesByNewestAndPlacesUnratedLast() =
        assertEquals(listOf(6, 4, 1, 2, 3, 5), ids(filters = RecipeSearchFilters(sort = "En yüksek puan")))
    @Test fun queryCategoryTimeAndRatingAreCombined() =
        assertEquals(listOf(1), ids("mercimek", RecipeSearchFilters("Çorba", 15, true, "En yüksek puan")))
    @Test fun conflictingFiltersReturnNoResults() =
        assertTrue(ids("tavuk", RecipeSearchFilters("Salata", 15, true)).isEmpty())
    @Test fun resettingFiltersRestoresMatchesWhileKeepingQuery() {
        assertTrue(ids("tavuk", RecipeSearchFilters(maxMinutes = 15)).isEmpty())
        assertEquals(listOf(3), ids("tavuk", RecipeSearchFilters()))
    }
    @Test fun sortingAloneCountsAsAnActiveFilter() {
        assertFalse(RecipeSearchFilters().isActive)
        assertTrue(RecipeSearchFilters(sort = "En yüksek puan").isActive)
    }
    @Test fun searchResultsAreNotLimitedToFiveRecommendations() {
        assertEquals(6, ids().size)
    }
}
