package com.smartpantry.chef.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeFormLogicTest {
    @Test fun portionsAlwaysScaleFromOriginalAndKeepGroups() {
        val original = listOf(com.smartpantry.chef.data.RecipeIngredient(
            recipeId = 1, name = "Un", quantity = 2.0, unit = "Su bardağı", groupName = "Hamur"))
        val base = recipeServingCount("4 kişilik")
        assertEquals(4, base)
        assertEquals(original.single().copy(quantity = 1.0), portionIngredients(original, base, 2).single())
        assertEquals(3.0, portionIngredients(original, base, 6).single().quantity, 0.0)
        assertEquals(2.0, original.single().quantity, 0.0)
        assertNull(recipeServingCount("0 kişi"))
        assertNull(recipeServingCount("Belirtilmedi"))
    }


    @Test
    fun sameIngredientAndSameUnit_areMerged() {
        val current =
            listOf(
                RecipeIngredientInput(
                    name = "Süt",
                    quantity = 200.0,
                    unit = "Mililitre"
                )
            )

        val result =
            mergeRecipeIngredient(
                current = current,
                incoming =
                    RecipeIngredientInput(
                        name = "süt",
                        quantity = 300.0,
                        unit = "Mililitre"
                    )
            )

        assertEquals(1, result.size)
        assertEquals(500.0, result.first().quantity, 0.0)
    }

    @Test
    fun sameIngredientDifferentUnit_areNotMerged() {
        val current =
            listOf(
                RecipeIngredientInput(
                    name = "Süt",
                    quantity = 200.0,
                    unit = "Mililitre"
                )
            )

        val result =
            mergeRecipeIngredient(
                current = current,
                incoming =
                    RecipeIngredientInput(
                        name = "Süt",
                        quantity = 1.0,
                        unit = "Litre"
                    )
            )

        assertEquals(2, result.size)
    }

    @Test
    fun turkishCharactersAndSpaces_areNormalized() {
        val normalized =
            normalizeRecipeIngredientName(
                "  SÜT   ÜRÜNÜ  "
            )

        assertEquals(
            "sut urunu",
            normalized
        )
    }

    @Test
    fun positiveInt_rejectsZeroNegativeAndInvalid() {
        assertNull(parsePositiveInt("0"))
        assertNull(parsePositiveInt("-2"))
        assertNull(parsePositiveInt("abc"))
        assertEquals(30, parsePositiveInt("30"))
    }
    @Test
    fun storedRecipeNumbers_areConvertedForEditing() {
        assertEquals(
            "30",
            extractPositiveIntText("30 dk")
        )
        assertEquals(
            "4",
            extractPositiveIntText("4 kişi")
        )
        assertEquals(
            "",
            extractPositiveIntText("0 dk")
        )
        assertEquals(
            "",
            extractPositiveIntText("bilinmiyor")
        )
    }
    @Test
    fun recipeImages_respectTenImageLimit() {
        val current =
            (1..8).map {
                "image-$it"
            }

        val incoming =
            listOf(
                "image-9",
                "image-10",
                "image-11"
            )

        val result =
            mergeRecipeImageUris(
                current = current,
                incoming = incoming
            )

        assertEquals(10, result.size)
        assertEquals("image-10", result.last())
    }

    @Test
    fun recipeImages_doNotDuplicateSameUri() {
        val result =
            mergeRecipeImageUris(
                current =
                    listOf("image-1"),
                incoming =
                    listOf(
                        "image-1",
                        "image-2"
                    )
            )

        assertEquals(
            listOf(
                "image-1",
                "image-2"
            ),
            result
        )
    }

    @Test
    fun sixSuccessiveSelections_preserveAllPreparationImages() {
        var images = emptyList<String>()
        repeat(6) { images = selectPreparationImage(images, it, "image-${it + 1}") }
        assertEquals((1..6).map { "image-$it" }, images)
    }

    @Test
    fun replacingSecondImage_preservesOtherSlots() {
        assertEquals(listOf("first", "replacement", "third"),
            selectPreparationImage(listOf("first", "second", "third"), 1, "replacement"))
    }

    @Test
    fun cancelledOrDuplicateSelection_preservesGallery() {
        val images = listOf("first", "second")
        assertEquals(images, selectPreparationImage(images, 1, ""))
        assertEquals(images, selectPreparationImage(images, 1, "first"))
        assertEquals(images, mergeRecipeImageUris(images, emptyList()))
    }

    @Test
    fun preparationImages_neverExceedTenSlots() {
        val images = (1..10).map { "image-$it" }
        assertEquals(images, selectPreparationImage(images, 10, "eleventh"))
    }
}
