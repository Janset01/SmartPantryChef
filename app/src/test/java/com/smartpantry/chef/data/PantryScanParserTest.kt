package com.smartpantry.chef.data

import org.junit.Assert.*
import org.junit.Test

class PantryScanParserTest {
    @Test fun trailingBundleCountsAreSeparateFromReceiptPrices() {
        val rows = receiptFoods("ERIKLI SU 5 LT*2 LI %08 *7,99\nERIKLI SU 1,5 LT*6'L\nSUTAS AYRAN 2 LT *7,25")
        assertEquals(listOf("10", "9", "2"), rows.map { it.amount?.quantity })
    }

    @Test fun correctedLabelsSurvivePriceChangesWithoutReusingAmountsOrChangingOtherRowIds() {
        val receipt = "KLSK BSK 95 G 25,90\nDOMATES"
        val first = receiptFoods(receipt, includeUnknown = true).first()
        assertEquals("", first.name)
        val aliases = mapOf(first.key to "bisküvi")
        val next = receiptFoods("2 X 35,50\nklsk  bsk 95 g 35,50\nDOMATES", aliases)
        assertEquals("bisküvi", next.first().name)
        assertTrue(next.first().learned)
        assertEquals(ScannedAmount("190", "Gram"), next.first().amount)
        assertEquals(receiptFoods(receipt).single().id, next.last().id)
        assertTrue(receiptFoods("KLSK BSK 195 G", aliases).isEmpty())
        assertTrue(receiptFoods("SABUN", mapOf("sabun" to "süt"), true).isEmpty())
    }

    @Test fun correctionOverridesAutomaticGuessForThisLabelOnly() {
        val key = receiptFoods("ABC SÜT %1 *25,99").single().key
        val rows = receiptFoods("ABC SUT %1 *45,99\nXYZ SÜT", mapOf(key to "yoğurt"))
        assertEquals(listOf("yoğurt", "süt"), rows.map { it.name })
    }

    @Test fun receiptKeepsSeparateLinesAndFiltersMisleadingLabels() {
        val rows = receiptFoods("""
            TARABYA250G TULUM PE
            TARABYA250G TULUM PE
            ALIŞVERİŞ POŞETİ
            ETÍ TARTINİ 171 G
            3 X 35, 50
            NSFC SUT KÖP 10LU
            LİMON KOKULU SABUN
            1,535 kg X 14,90
            SALATALIK
            BiBER SiVRİ PAKET
            DOMATES KOKTEYL PAKE 29,90
            TOPLAM 500,00
        """.trimIndent())
        assertEquals(listOf("tulum peyniri", "tulum peyniri", "salatalık", "sivri biber", "domates"), rows.map { it.name })
        assertEquals(ScannedAmount("250", "Gram"), rows.first().amount)
        assertEquals(ScannedAmount("1.535", "Kilogram"), rows[2].amount)
        assertNull(rows.last().amount)
    }

    @Test fun receiptUsesPrintedWeightsWithoutGuessingFromPricesOrPackageLabels() {
        val rows = receiptFoods("1, 535 kg X 14,90\nSALATALIK %01 *22,87\nBİBER SİVRİ PAKET %01 *9,50\nDOMATES KOKTEYL PAKE %01 *17,90\nDOMATES KOKTEYL PAKE %01 *17,90")
        assertEquals(4, rows.size)
        assertEquals(ScannedAmount("1.535", "Kilogram"), rows.first().amount)
        rows.drop(1).forEach { assertNull(it.amount) }
        assertEquals(ScannedAmount("500", "Gram"), receiptFoods("DOMATES PAKET 500 G").single().amount)
        assertEquals(ScannedAmount("1000", "Gram"), receiptFoods("2X17,90\nDOMATES 2X250 G").single().amount)
        assertNull(receiptFoods("ELMA 49,90").single().amount)
    }

    @Test fun receiptRecognizesPackCountsAndSpacedDates() {
        assertEquals("18.05.2023", parseReceiptPurchaseDate("18 . 05 . 2023"))
        assertEquals(ScannedAmount("240", "Gram"), receiptFoods("3 X 6,95\nPOĞAÇA / AÇMA 80G").single().amount)
        assertEquals(ScannedAmount("330", "Gram"), receiptFoods("BİSKÜVİ 3X110 G").single().amount)
    }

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
    @Test fun canonicalFoodAndStorageAreIndependent() {
        assertEquals("Çilek", IngredientCategoryClassifier.knownFoodName("MARKA Çilek 250 g"))
        assertEquals("Kiler", suggestedStorage("pirinç"))
        assertEquals("Buzdolabı", suggestedStorage("çilek"))
    }
}
