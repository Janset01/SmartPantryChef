package com.smartpantry.chef.data

object RecipeCategories {
    val all = listOf("Ana yemek", "Kahvaltılık ve hamur işleri", "Salata", "Çorba", "Tatlı", "Tuzlu atıştırmalık", "Fit", "Tek tabak")
    val filters = listOf("Tümü") + all
    fun normalize(value: String): String {
        val v = value.trim()
        return all.firstOrNull { it.equals(v, ignoreCase = true) } ?: when (v.lowercase(java.util.Locale.forLanguageTag("tr"))) {
            "kahvaltı", "brunch", "fırın", "hamur işi" -> all[1]
            "atıştırmalık" -> all[5]
            "öğle yemeği", "akşam yemeği", "ana yemek" -> all[0]
            else -> v
        }
    }
}
