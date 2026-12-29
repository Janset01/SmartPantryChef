package com.smartpantry.chef.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import com.smartpantry.chef.data.*
import java.time.LocalDate

class ExpiryTipTest {
    @Test fun sameDayFoodsShareRecipesWithoutRepeatingPurchases() {
        fun stock(name: String, day: Int, amount: Double = 1.0) =
            Ingredient(name = name, initialQuantity = 1.0, remainingQuantity = amount,
                unit = "Adet", expirationDate = "$day.12.2026")
        fun match(id: Int, name: String) = RecipeMatch(
            Recipe(id, name, "Kahvaltı", "10 dk", "2", "", "", null),
            2, 2, emptyList(), MatchStatus.CAN_MAKE, 100)
        fun row(id: Int, name: String) =
            RecipeIngredient(recipeId = id, name = name, quantity = 1.0, unit = "Adet")
        val groups = buildExpiringRecommendations(
            listOf(match(1, "Menemen"), match(2, "Omlet")),
            listOf(stock("Yumurta", 22), stock("Domates", 20), stock("yumurta", 20),
                stock("Süt", 20, 0.0), stock("Un", 19), stock("Muz", 21), stock("Elma", 26)),
            listOf(row(1, "yumurta"), row(1, "domates"), row(2, "Yumurta")),
            LocalDate.of(2026, 12, 20))
        assertEquals(listOf(0L, 0L, 1L), groups.map { it.daysLeft })
        assertEquals(listOf("Domates", "yumurta", "Muz"), groups.map { it.ingredientName })
        assertEquals(listOf(listOf(1), listOf(1, 2), emptyList()),
            groups.map { group -> group.recipes.map { it.recipe.id } })
    }

    @Test fun describesRemainingDays() {
        assertEquals("Son gün!", expiryTipTitle(0))
        assertEquals("Yarın son gün!", expiryTipTitle(1))
        assertEquals("5 gün kaldı", expiryTipTitle(5))
    }

    @Test fun addressesTheActualIngredient() {
        assertEquals("Bugün tavuk göğsünü değerlendirelim mi?", expiryTipQuestion(" Tavuk göğsü "))
        assertEquals("Bugün yoğurdu değerlendirelim mi?", expiryTipQuestion("YOĞURT"))
        assertEquals("Bugün ev yapımı mantı ile ne pişirelim?", expiryTipQuestion("Ev yapımı mantı"))
    }
}
