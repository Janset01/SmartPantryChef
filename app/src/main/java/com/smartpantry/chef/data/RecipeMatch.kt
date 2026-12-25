package com.smartpantry.chef.data

import java.util.Locale
import kotlin.math.roundToInt

data class MissingIngredient(
    val name: String,
    val missingQuantity: Double,
    val unit: String
)

data class RecipeMatch(
    val recipe: Recipe,
    val totalIngredients: Int,
    val matchedIngredients: Int,
    val missingIngredients: List<MissingIngredient>,
    val status: MatchStatus,
    val compatibilityPercent: Int
)

enum class MatchStatus {
    CAN_MAKE,
    ALMOST_READY,
    MISSING
}

object RecipeMatcher {

    fun matchRecipe(
        recipe: Recipe,
        recipeIngredients: List<RecipeIngredient>,
        pantryIngredients: List<Ingredient>
    ): RecipeMatch {

        if (recipeIngredients.isEmpty()) {
            return RecipeMatch(
                recipe = recipe,
                totalIngredients = 0,
                matchedIngredients = 0,
                missingIngredients = emptyList(),
                status = MatchStatus.MISSING,
                compatibilityPercent = 0
            )
        }

        var matchedCount = 0
        val missingList = mutableListOf<MissingIngredient>()

        // Reserve only in this calculation, keeping each batch in its original unit.
        val remaining = DoubleArray(pantryIngredients.size) { pantryIngredients[it].remainingQuantity }
        recipeIngredients.forEach { required ->
            val name = normalizeName(required.name)
            val target = measure(name, required.unit)
            var needed = required.quantity
            val tolerance = required.quantity * 1e-12
            if (target != null && required.quantity > 0) {
                for ((index, batch) in pantryIngredients.withIndex()) {
                    if (remaining[index] <= 0 || normalizeName(batch.name) != name ||
                        !batch.isUsableForCooking()
                    ) continue
                    val source = measure(name, batch.unit) ?: continue
                    if (source.kind != target.kind) continue

                    val available = remaining[index] * source.factor / target.factor
                    val used = minOf(available, needed)
                    remaining[index] = (available - used) * target.factor / source.factor
                    needed -= used
                    if (needed <= tolerance) break
                }
            }
            if (target != null && required.quantity > 0 && needed <= tolerance) {
                matchedCount++
            } else {
                missingList.add(MissingIngredient(required.name, needed, required.unit))
            }
        }

        val total = recipeIngredients.size

        val percent =
            (
                    matchedCount.toDouble() /
                            total.toDouble() *
                            100
                    ).roundToInt()

        val status =
            when {
                missingList.isEmpty() ->
                    MatchStatus.CAN_MAKE

                missingList.size in 1..2 ->
                    MatchStatus.ALMOST_READY

                else ->
                    MatchStatus.MISSING
            }

        return RecipeMatch(
            recipe = recipe,
            totalIngredients = total,
            matchedIngredients = matchedCount,
            missingIngredients = missingList,
            status = status,
            compatibilityPercent = percent
        )
    }

    private fun normalizeName(
        name: String
    ): String {

        val cleanedName =
            name
                .trim()
                .lowercase(Locale("tr", "TR"))
                .replace("ı", "i")
                .replace("ş", "s")
                .replace("ğ", "g")
                .replace("ü", "u")
                .replace("ö", "o")
                .replace("ç", "c")
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()

        return when {
            cleanedName.length > 5 &&
                    cleanedName.endsWith("lar") ->
                cleanedName.dropLast(3).trim()

            cleanedName.length > 5 &&
                    cleanedName.endsWith("ler") ->
                cleanedName.dropLast(3).trim()

            else ->
                cleanedName
        }
    }

    private enum class Kind { MASS, VOLUME, PIECE, SLICE, LEAF }
    private data class Measure(val kind: Kind, val factor: Double = 1.0)

    // Approximate grams per level 200 ml cup for the named ingredient only.
    // Never infer a slice/leaf weight or apply a raw ingredient's ratio to a cooked one.
    private val gramsPerCup = mapOf(
        "su" to 200.0,
        "pirinc" to 180.0,
        "yogurt" to 200.0,
        "un" to 110.0,
        "toz seker" to 170.0,
        "kirmizi mercimek" to 170.0,
        "bulgur" to 160.0,
        "irmik" to 160.0,
        "zeytinyagi" to 182.0,
        "aycicek yagi" to 184.0
    )

    private fun measure(name: String, unit: String): Measure? {
        fun volume(ml: Double): Measure {
            val grams = gramsPerCup[name] ?: return Measure(Kind.VOLUME, ml)
            return Measure(Kind.MASS, ml * grams / 200.0)
        }

        return when (normalizeName(unit)) {
            "g", "gr", "gram" -> Measure(Kind.MASS)
            "kg", "kilogram" -> Measure(Kind.MASS, 1000.0)
            "ml", "mililitre" -> volume(1.0)
            "l", "lt", "litre" -> volume(1000.0)
            "su bardagi" -> volume(200.0)
            "cay bardagi" -> volume(100.0)
            "yemek kasigi" -> volume(15.0)
            "tatli kasigi" -> volume(10.0)
            "cay kasigi" -> volume(5.0)
            "adet" -> Measure(Kind.PIECE)
            "dilim" -> Measure(Kind.SLICE)
            "yaprak" -> Measure(Kind.LEAF)
            else -> null
        }
    }
}
