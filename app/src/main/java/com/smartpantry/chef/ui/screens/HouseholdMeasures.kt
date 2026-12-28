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
