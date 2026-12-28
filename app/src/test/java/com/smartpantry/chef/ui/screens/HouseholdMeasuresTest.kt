package com.smartpantry.chef.ui.screens

import org.junit.Assert.*
import org.junit.Test

class HouseholdMeasuresTest {
    @Test fun productAndMeasureDetermineWeight() {
        assertEquals(100.0, householdAmount("Un", "Su bardağı", "Gram"))
        assertEquals(165.0, householdAmount("TOZ ŞEKER", "Su bardağı", "Gram"))
        assertEquals(50.0, householdAmount("bugday unu", "Çay bardağı", "Gram"))
        assertEquals(7.5, householdAmount("un", "Yemek kaşığı", "Gram"))
        assertEquals(5.0, householdAmount("un", "Tatlı kaşığı", "Gram"))
        assertEquals(2.5, householdAmount("un", "Çay kaşığı", "Gram"))
        assertEquals(200.0, householdAmount("süt", "Su bardağı", "Mililitre"))
        assertNull(householdAmount("un karışımı", "Su bardağı", "Gram"))
        assertNull(householdAmount("un", "Paket", "Gram"))
    }
}
