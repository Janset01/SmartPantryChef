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

fun parseReceiptPurchaseDate(text: String): String? = Regex("""\b(\d{1,2})\s*[./-]\s*(\d{1,2})\s*[./-]\s*(\d{4})\b""")
    .findAll(text).map { match ->
        "%02d.%02d.%s".format(Locale.ROOT, match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3])
    }.firstOrNull { pantryDate(it) != null }

data class ReceiptFood(val name: String, val amount: ScannedAmount?, val printed: String)

fun receiptFoods(text: String): List<ReceiptFood> = buildList {
    var prefix = ""
    val ignored = Regex("""(?i)\b(kdv|toplam|tutar|nakit|kart|vergi|fiş|tarih|saat|para|ödeme|indirim|market|mağaza|adres|fatura|müşteri|poşet|poset|torba|mendil|kokulu|aromalı|şampuan|sabun|temizleyici|deterjan|peçete|kasa|kasiyer|sokak|cadde|mahallesi|mahalle|telefon|tel)\b""")
    for (raw in text.lineSequence()) {
        val line = raw.trim().replace(Regex("""\s+"""), " ")
        if (line.isBlank()) continue
        val previous = prefix
        prefix = ""
        if (Regex("""(?i)^\d+(?:[.,]\d+)?\s*(?:kg|g|gr|adet)?\s*[x×]\s*[\d., ]+$""").matches(line)) {
            prefix = line
            continue
        }
        if (ignored.containsMatchIn(line) || ScannedFoodValidator.classify(line) == ScannedFoodStatus.NOT_FOOD) continue
        // OCR can turn brand letters into accented characters and split ETÍ into "et".
        val label = java.text.Normalizer.normalize(line.substringBefore('%').substringBefore('*'),
            java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}+"""), "")
            .replace(Regex("""(?i)\bb[iıİ]ber\s+s[iıİ]vr[iıİ]\b"""), "sivri biber")
            .replace(Regex("""(?i)\btulum pe\b"""), "tulum peyniri")
            .replace(Regex("""(?i)\bp[o0][gğ]a[cç]a\b"""), "poğaça")
        if (Regex("""(?i)\bsut\s+kop""").containsMatchIn(label)) continue
        val name = IngredientCategoryClassifier.catalogName(label) ?: continue
        val pack = Regex("""(?i)\b(\d+)\s*[x×]\s*(\d+(?:[.,]\d+)?\s*(?:g|gr|kg|ml|l|lt))\b""").find(line)
        val each = parseScannedAmount(pack?.groupValues?.get(2) ?: line)
        val preceding = parseScannedAmount(previous)
        val count = pack?.groupValues?.get(1)?.toDoubleOrNull()
            ?: preceding?.takeIf { it.unit == "Adet" }?.quantity?.toDoubleOrNull()
        val amount = when {
            preceding != null && preceding.unit != "Adet" -> preceding
            count != null && each != null && each.unit != "Adet" ->
                ScannedAmount((count * each.quantity.toDouble()).toString().removeSuffix(".0"), each.unit)
            else -> each ?: preceding
        }
        add(ReceiptFood(name, amount, "$previous $line".trim()))
    }
}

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
        PantryMainCategory.BASICS, PantryMainCategory.DRIED_FRUIT,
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
