package com.smartpantry.chef.data

import java.util.Locale

data class ScannedAmount(val quantity: String, val unit: String)

/** Only explicit units/count markers are amounts; a bare price is never stock. */
fun parseScannedAmount(text: String): ScannedAmount? {
    val match = Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(kilogram|kg|gram|gr|g|mililitre|ml|litre|lt|l|adet)\b""").find(text)
    if (match != null) {
        val quantity = match.groupValues[1].replace(',', '.')
        if (quantity.toDoubleOrNull()?.let { it.isFinite() && it > 0 } != true) return null
        val unit = when (match.groupValues[2].lowercase(Locale.ROOT)) {
            "kg", "kilogram" -> "Kilogram"
            "g", "gr", "gram" -> "Gram"
            "l", "lt", "litre" -> "Litre"
            "ml", "mililitre" -> "Mililitre"
            else -> "Adet"
        }
        return ScannedAmount(quantity, unit)
    }
    val count = Regex("""(?i)(?:^|\s)(\d+)\s*[x×]\s""").find(text)?.groupValues?.get(1)
    return count?.takeIf { (it.toIntOrNull() ?: 0) > 0 }?.let { ScannedAmount(it, "Adet") }
}

fun parseReceiptPurchaseDate(text: String): String? = Regex("""\b(\d{1,2})[./-](\d{1,2})[./-](\d{4})\b""")
    .findAll(text).map { match ->
        "%02d.%02d.%s".format(Locale.ROOT, match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3])
    }.firstOrNull { pantryDate(it) != null }

fun suggestedStorage(name: String): String {
    val food = IngredientCategoryClassifier.classify(name)
    if (food.subCategory == "Dondurulmuş" || name.trim().startsWith("dondurulmuş ", ignoreCase = true)) {
        return "Dondurucu"
    }
    return when (food.mainCategory) {
        PantryMainCategory.ICE_CREAM -> "Dondurucu"
        PantryMainCategory.SPICES_SAUCES_OILS -> "Baharatlık"
        PantryMainCategory.GRAINS_LEGUMES, PantryMainCategory.CANNED_DRY,
        PantryMainCategory.LEGUMES, PantryMainCategory.PASTA, PantryMainCategory.OILS,
        PantryMainCategory.BASICS, PantryMainCategory.SEEDS, PantryMainCategory.DRIED_FRUIT,
        PantryMainCategory.FLOUR, PantryMainCategory.BAKING, PantryMainCategory.BREAKFAST,
        PantryMainCategory.DRIED, PantryMainCategory.NUTS, PantryMainCategory.PICKLES,
        PantryMainCategory.BAKERY_FLOUR, PantryMainCategory.SNACKS_DESSERTS -> "Kiler"
        else -> "Buzdolabı"
    }
}

/** Prefer short product-title lines, excluding ingredient and nutrition paragraphs. */
fun parsePackageProductName(text: String): String? = if (ScannedFoodValidator.classify(text) == ScannedFoodStatus.NOT_FOOD) null else text.lineSequence().map(String::trim)
    .filter { it.length in 2..70 }
    .filterNot { Regex("içindekiler|icindekiler|ingredients|besin|nutrition|alerjen|enerji").containsMatchIn(it.lowercase(Locale.forLanguageTag("tr-TR"))) }
    .filter { ScannedFoodValidator.classify(it) == ScannedFoodStatus.FOOD }
    .mapNotNull { IngredientCategoryClassifier.knownFoodName(it) }.firstOrNull()
