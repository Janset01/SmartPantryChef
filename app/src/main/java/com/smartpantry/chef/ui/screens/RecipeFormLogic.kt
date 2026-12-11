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
            unit = incoming.unit.trim()
        )

    val existingIndex =
        current.indexOfFirst { existing ->
            normalizeRecipeIngredientName(existing.name) ==
                    normalizeRecipeIngredientName(cleanIncoming.name) &&
                    existing.groupName == cleanIncoming.groupName && existing.unit.equals(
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
internal fun groupedIngredientText(items: List<RecipeIngredientInput>): String =
    items.groupBy { it.groupName }.entries.joinToString("\n\n") { (group, rows) ->
        (if (group.isBlank()) "" else "$group:\n") + rows.joinToString("\n") {
            val amount = if (it.quantity % 1.0 == 0.0) it.quantity.toInt().toString() else it.quantity.toString()
            if (it.unit in listOf("Aldığı kadar", "İsteğe göre")) "${it.unit} ${it.name}" else "$amount ${it.unit} ${it.name}"
        }
    }
