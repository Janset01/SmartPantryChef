package com.smartpantry.chef.ui.screens

import java.util.Locale

data class RecipeIngredientInput(
    val name: String,
    val quantity: Double,
    val unit: String,
    val groupName: String = ""
)

internal fun normalizeRecipeIngredientName(
    value: String
): String {
    return value
        .trim()
        .lowercase(Locale("tr", "TR"))
        .replace("ı", "i")
        .replace("ş", "s")
        .replace("ğ", "g")
        .replace("ü", "u")
        .replace("ö", "o")
        .replace("ç", "c")
        .replace(Regex("\\s+"), " ")
}

internal fun mergeRecipeIngredient(
    current: List<RecipeIngredientInput>,
    incoming: RecipeIngredientInput
): List<RecipeIngredientInput> {
    val cleanIncoming =
        incoming.copy(
            name = incoming.name.trim(),
            unit = incoming.unit.trim(),
            groupName = cleanIngredientGroup(incoming.groupName)
        )

    val existingIndex =
        current.indexOfFirst { existing ->
            normalizeRecipeIngredientName(existing.name) ==
                    normalizeRecipeIngredientName(cleanIncoming.name) &&
                    ingredientGroupKey(existing.groupName) == ingredientGroupKey(cleanIncoming.groupName) && existing.unit.equals(
                        cleanIncoming.unit,
                        ignoreCase = true
                    )
        }

    if (existingIndex < 0) {
        return current + cleanIncoming
    }

    return current.mapIndexed { index, existing ->
        if (index == existingIndex) {
            existing.copy(
                quantity =
                    existing.quantity +
                            cleanIncoming.quantity
            )
        } else {
            existing
        }
    }
}

internal fun parsePositiveInt(
    value: String
): Int? {
    return value
        .trim()
        .toIntOrNull()
        ?.takeIf { it > 0 }
}


internal fun extractPositiveIntText(
    value: String
): String {
    return Regex("\\d+")
        .find(value)
        ?.value
        ?.takeIf { parsePositiveInt(it) != null }
        ?: ""
}


internal fun mergeRecipeImageUris(
    current: List<String>,
    incoming: List<String>,
    maxImages: Int = 10
): List<String> {
    if (maxImages <= 0) {
        return emptyList()
    }

    return (current + incoming)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(maxImages)
}

internal fun selectPreparationImage(current: List<String>, index: Int, uri: String): List<String> {
    if (uri.isBlank() || index < 0 || index >= 10) return current
    // Selecting a new file in a filled slot replaces only that slot.
    // Empty slots append; cancellation never changes the gallery.
    if (uri in current && current.getOrNull(index) != uri) return current
    return current.toMutableList().apply {
        if (index < size) set(index, uri) else if (size < 10) add(uri)
    }
}

internal val recipeUnits = listOf("Adet", "Gram", "Kilogram", "Mililitre", "Litre", "Su bardağı", "Çay bardağı", "Yemek kaşığı", "Tatlı kaşığı", "Çay kaşığı", "Fincan", "Paket", "Dilim", "Demet", "Tutam", "Damla", "Diş", "Kase", "Avuç", "Aldığı kadar", "İsteğe göre")
internal fun parseRecipeAmount(value: String): Double? {
    val parts = value.trim().replace(',', '.').split('/')
    val amount = if (parts.size == 2) {
        val a = parts[0].toDoubleOrNull() ?: return null
        val b = parts[1].toDoubleOrNull() ?: return null
        if (b <= 0) return null
        a / b
    } else value.trim().replace(',', '.').toDoubleOrNull() ?: return null
    return amount.takeIf { it.isFinite() && it > 0 }
}
internal fun cleanIngredientGroup(value: String): String = value.trim().replace(Regex("\\s+"), " ")
private fun ingredientGroupKey(value: String) = cleanIngredientGroup(value).lowercase(Locale.forLanguageTag("tr-TR"))

internal fun ingredientGroups(items: List<RecipeIngredientInput>): List<Pair<String, List<IndexedValue<RecipeIngredientInput>>>> =
    items.withIndex().groupBy { ingredientGroupKey(it.value.groupName) }.values.map { rows ->
        cleanIngredientGroup(rows.first().value.groupName) to rows
    }

internal fun ingredientDisplayText(item: RecipeIngredientInput): String {
    val amount = if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString()
    return if (item.unit in listOf("Aldığı kadar", "İsteğe göre")) "${item.unit} ${item.name}"
    else "$amount ${item.unit} ${item.name}"
}

internal fun groupedIngredientText(items: List<RecipeIngredientInput>): String =
    ingredientGroups(items).joinToString("\n\n") { (group, rows) ->
        (if (group.isBlank()) "" else "$group:\n") + rows.joinToString("\n") { ingredientDisplayText(it.value) }
    }

internal data class IngredientDisplaySection(val title: String, val lines: List<String>)
internal fun ingredientDisplaySections(items: List<RecipeIngredientInput>, legacyText: String = ""): List<IngredientDisplaySection> {
    if (items.isNotEmpty()) return ingredientGroups(items).map { (title, rows) ->
        IngredientDisplaySection(title.ifBlank {
            if (items.any { it.groupName.isNotBlank() }) "Diğer malzemeler" else ""
        }, rows.map { ingredientDisplayText(it.value) })
    }
    val sections = mutableListOf<IngredientDisplaySection>()
    var title = ""
    val lines = mutableListOf<String>()
    fun flush() { if (lines.isNotEmpty()) sections.add(IngredientDisplaySection(title, lines.toList())); lines.clear() }
    legacyText.lines().map(String::trim).filter(String::isNotEmpty).forEach { line ->
        if (line.endsWith(":")) { flush(); title = line.dropLast(1).trim() } else lines.add(line)
    }
    flush()
    return sections.map { section ->
        if (section.title.isBlank() && sections.any { it.title.isNotBlank() })
            section.copy(title = "Diğer malzemeler") else section
    }
}

internal fun recipeInstructionLines(value: String): List<String> = value.lines()
    .map { it.trim().replace(Regex("^\\d+[.)]\\s+"), "") }.filter(String::isNotBlank)

internal fun cleanRecipeInstructions(value: String) = recipeInstructionLines(value).joinToString("\n")

internal data class NumberedInstructionText(val text: String, val originalOffsets: List<Int>, val transformedOffsets: List<Int>)
internal fun numberInstructionText(value: String): NumberedInstructionText {
    val text = StringBuilder()
    val original = mutableListOf<Int>()
    val transformed = mutableListOf(0)
    var line = 1
    for (index in 0..value.length) {
        if (index == 0 || value[index - 1] == '\n') {
            "${line++}. ".forEach { char -> text.append(char); transformed.add(index) }
        }
        original.add(text.length)
        if (index < value.length) { text.append(value[index]); transformed.add(index + 1) }
    }
    return NumberedInstructionText(text.toString(), original, transformed)
}
