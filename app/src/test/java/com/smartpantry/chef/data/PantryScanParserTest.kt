package com.smartpantry.chef.data

import org.junit.Assert.*
import org.junit.Test

class PantryScanParserTest {
    @Test fun explicitAmountsAreReadButPricesAreNotQuantities() {
        assertEquals(ScannedAmount("0.75", "Kilogram"), parseScannedAmount("Çilek 0,75 KG 89,90 TL"))
        assertEquals(ScannedAmount("500", "Mililitre"), parseScannedAmount("Marka süt 500 ml"))
        assertEquals(ScannedAmount("2", "Adet"), parseScannedAmount("2 x Süt 45,00"))
        assertNull(parseScannedAmount("Peynir 89,90 TL"))
    }
    @Test fun receiptDateIsValidatedIndependentlyOfExpiration() {
        assertEquals("07.12.2026", parseReceiptPurchaseDate("Fiş no 123\nTarih 7/12/2026 12:30"))
        assertNull(parseReceiptPurchaseDate("Tarih 31.02.2026"))
    }
    @Test fun packageNameDoesNotComeFromNonfoodOrNutritionText() {
        assertEquals("Yoğurt", parsePackageProductName("MARKA\nYoğurt\n500 g\nİçindekiler: süt"))
        assertNull(parsePackageProductName("Süt sabun\nİçindekiler: süt"))
    }
    @Test fun canonicalFoodAndStorageAreIndependent() {
        assertEquals("Çilek", IngredientCategoryClassifier.knownFoodName("MARKA Çilek 250 g"))
        assertEquals("Kiler", suggestedStorage("pirinç"))
        assertEquals("Buzdolabı", suggestedStorage("çilek"))
    }
}
