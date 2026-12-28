package com.smartpantry.chef.ui.screens

import kotlin.math.round

internal val householdMl = mapOf(
    "Su bardağı" to 200, "Çay bardağı" to 100,
    "Yemek kaşığı" to 15, "Tatlı kaşığı" to 10, "Çay kaşığı" to 5
)

// Approximate grams per 240 ml cup, scaled from fractions or level spoonfuls.
// https://www.kingarthurbaking.com/learn/ingredient-weight-chart
private val gramsPerCup = buildMap {
    fun food(grams: Int, vararg names: String) {
        names.forEach { put(normalizePantryIngredientName(it), grams) }
    }
    food(120, "un", "buğday unu", "beyaz un", "çok amaçlı un", "ekmeklik un")
    food(113, "tam buğday unu", "doğranmış ceviz")
    food(92, "yulaf unu")
    food(85, "nohut unu", "arpa unu")
    food(142, "pirinç unu", "susam")
    food(128, "hindistan cevizi unu", "ceviz", "ceviz içi")
    food(89, "fındık unu", "yulaf ezmesi")
    food(138, "mısır unu")
    food(163, "irmik")
    food(112, "mısır nişastası")
    food(198, "şeker", "toz şeker", "beyaz şeker", "pirinç", "uzun taneli pirinç", "sıvı yağ", "ayçiçek yağı")
    food(84, "kakao", "kakao tozu")
    food(288, "tuz", "sofra tuzu")
    food(144, "instant maya")
    food(140, "keten tohumu")
    food(226, "tereyağı")
    food(227, "yoğurt", "süt")
    food(336, "bal")
    food(270, "fıstık ezmesi")
    food(200, "zeytinyağı")
    food(240, "su")
    // Existing recipe estimates converted from 200 ml cups.
    food(204, "kırmızı mercimek")
    food(192, "bulgur")
}

internal fun householdAmount(name: String, measure: String, base: String): Double? {
    val ml = householdMl[measure] ?: return null
    return when (base) {
        "Mililitre" -> ml.toDouble()
        "Gram" -> {
            val grams = gramsPerCup[normalizePantryIngredientName(name)] ?: return null
            round(grams * ml / 240.0 * 100) / 100
        }
        else -> null
    }
}

internal fun householdUnit(unit: String) = householdMl.keys.firstOrNull {
    normalizePantryUnit(it) == normalizePantryUnit(unit)
}

// Return the number of stock units needed for one recipe unit.
internal fun recipeStockFactor(name: String, recipeUnit: String, stockUnit: String): Double? {
    pantryConvertQuantity(1.0, recipeUnit, stockUnit)?.let { return it }
    val recipeMeasure = householdUnit(recipeUnit)
    val stockMeasure = householdUnit(stockUnit)
    if (recipeMeasure != null && stockMeasure != null) {
        return householdMl.getValue(recipeMeasure).toDouble() / householdMl.getValue(stockMeasure)
    }
    if (recipeMeasure == null && stockMeasure == null) {
        val cupGrams = householdAmount(name, "Su bardağı", "Gram") ?: return null
        val gramsPerMl = cupGrams / householdMl.getValue("Su bardağı")
        pantryConvertQuantity(1.0, recipeUnit, "Mililitre")?.let {
            return pantryConvertQuantity(it * gramsPerMl, "Gram", stockUnit)
        }
        pantryConvertQuantity(1.0, recipeUnit, "Gram")?.let {
            return pantryConvertQuantity(it / gramsPerMl, "Mililitre", stockUnit)
        }
        return null
    }
    for (base in listOf("Mililitre", "Gram")) {
        if (recipeMeasure != null) {
            val quantity = householdAmount(name, recipeMeasure, base) ?: continue
            pantryConvertQuantity(quantity, base, stockUnit)?.let { return it }
        } else if (stockMeasure != null) {
            val quantity = householdAmount(name, stockMeasure, base) ?: continue
            pantryConvertQuantity(1.0, recipeUnit, base)?.let { return it / quantity }
        }
    }
    return null
}
