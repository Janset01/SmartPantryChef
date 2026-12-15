package com.smartpantry.chef.ui.screens

import org.junit.Assert.*
import org.junit.Test

class RecipePresentationTest {
    private fun item(name: String, group: String = "") = RecipeIngredientInput(name, 1.0, "Adet", group)

    @Test fun interleavedGroups_keepFirstAppearanceAndOriginalRemovalIndices() {
        val groups = ingredientGroups(listOf(item("Süt", "Pasta Kreması"), item("Un", "Pasta Keki"),
            item("Şeker", " pasta   kreması "), item("Çilek")))
        assertEquals(listOf("Pasta Kreması", "Pasta Keki", ""), groups.map { it.first })
        assertEquals(listOf(0, 2), groups[0].second.map { it.index })
        assertEquals(listOf("Süt", "Şeker"), groups[0].second.map { it.value.name })
    }

    @Test fun ingredientMerge_respectsGroupsAndNormalizesWhitespace() {
        val initial = listOf(item("Süt", "Pasta Kreması"))
        val separate = mergeRecipeIngredient(initial, item("Süt", "Pasta Keki"))
        assertEquals(2, separate.size)
        val merged = mergeRecipeIngredient(separate, item("Süt", " pasta   kreması "))
        assertEquals(2.0, merged[0].quantity, 0.0)
        assertEquals(1.0, merged[1].quantity, 0.0)
    }

    @Test fun groupedAndUngroupedRecipes_haveCorrectHeadings() {
        assertEquals("1 Adet Süt", groupedIngredientText(listOf(item("Süt"))))
        assertEquals("Krema:\n1 Adet Süt\n\nKek:\n1 Adet Un",
            groupedIngredientText(listOf(item("Süt", "Krema"), item("Un", "Kek"))))
        val legacy = ingredientDisplaySections(emptyList(), "Krema:\n1 Adet Süt\n\nKek:\n1 Adet Un")
        assertEquals(listOf("Krema", "Kek"), legacy.map { it.title })
        assertEquals(listOf("1 Adet Süt", "1 Adet Un"), legacy.flatMap { it.lines })
    }

    @Test fun numberedEditor_handlesEmptyTrailingAndInsertedLines() {
        assertEquals("1. ", numberInstructionText("").text)
        assertEquals("1. Karıştır\n2. ", numberInstructionText("Karıştır\n").text)
        assertEquals("1. İlk\n2. Yeni\n3. Son", numberInstructionText("İlk\nYeni\nSon").text)
    }

    @Test fun numberingOffsets_roundTripEveryCaretPositionIncludingTenLines() {
        listOf("", "\n", "ilk\n", "ilk\nyeni\nson", (1..12).joinToString("\n") { "Satır $it" }).forEach { raw ->
            val result = numberInstructionText(raw)
            assertEquals(raw.length + 1, result.originalOffsets.size)
            assertEquals(result.text.length + 1, result.transformedOffsets.size)
            result.originalOffsets.forEachIndexed { original, transformed ->
                assertEquals(original, result.transformedOffsets[transformed])
            }
            assertTrue(result.transformedOffsets.zipWithNext().all { (a, b) -> a <= b })
            assertTrue(result.transformedOffsets.all { it in 0..raw.length })
        }
    }

    @Test fun legacyInstructions_areNotDoubleNumbered() {
        assertEquals(listOf("Karıştır", "Pişir", "Servis et"),
            recipeInstructionLines("1. Karıştır\n2. Pişir\n\n3) Servis et"))
        assertEquals("200 gram un ekle", cleanRecipeInstructions("200 gram un ekle"))
    }
}
