package com.smartpantry.chef.data

import com.smartpantry.chef.ui.screens.normalizePantryIngredientName
import com.smartpantry.chef.ui.screens.normalizePantryUnit
import com.smartpantry.chef.ui.screens.pantryConvertQuantity
import java.time.LocalDate

internal val consumptionOrder = compareBy<Ingredient> { pantryDate(it.expirationDate) ?: LocalDate.MAX }
    .thenBy { pantryDate(it.purchaseDate) ?: LocalDate.MAX }
    .thenBy { it.id }

private fun Ingredient.stockUnit() = when {
    pantryConvertQuantity(1.0, unit, "Gram") != null -> "Gram"
    pantryConvertQuantity(1.0, unit, "Mililitre") != null -> "Mililitre"
    pantryConvertQuantity(1.0, unit, "Adet") != null -> "Adet"
    else -> normalizePantryUnit(unit)
}

class ProductStock internal constructor(val batches: List<Ingredient>) {
    val first = batches.first()
    val unit = batches.firstOrNull { normalizePantryUnit(it.unit) in setOf("kilogram", "kg", "litre", "l", "lt", "liter") }?.unit ?: first.unit
    private fun totalOf(items: List<Ingredient>) = items.sumOf {
        checkNotNull(pantryConvertQuantity(it.remainingQuantity, it.unit, unit))
    }
    val total = totalOf(batches)
    val usable = batches.filter { it.isUsableForCooking() }
    val available = totalOf(usable)
}

internal fun groupStock(items: List<Ingredient>): List<ProductStock> =
    items.groupBy { Triple(normalizePantryIngredientName(it.name), it.storageLocation, it.stockUnit()) }
        .values.map { ProductStock(it.sortedWith(consumptionOrder)) }
        .sortedWith(compareBy({ pantryDate(it.first.expirationDate) ?: LocalDate.MAX }, { it.first.name }))
