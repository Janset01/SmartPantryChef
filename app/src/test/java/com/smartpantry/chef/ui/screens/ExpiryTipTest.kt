package com.smartpantry.chef.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ExpiryTipTest {
    @Test fun describesRemainingDays() {
        assertEquals("Son gün!", expiryTipTitle(0))
        assertEquals("Yarın son gün!", expiryTipTitle(1))
        assertEquals("5 gün kaldı", expiryTipTitle(5))
    }

    @Test fun addressesTheActualIngredient() {
        assertEquals("Bugün tavuk göğsünü değerlendirelim mi?", expiryTipQuestion(" Tavuk göğsü "))
        assertEquals("Bugün yoğurdu değerlendirelim mi?", expiryTipQuestion("YOĞURT"))
        assertEquals("Bugün ev yapımı mantı ile ne pişirelim?", expiryTipQuestion("Ev yapımı mantı"))
    }
}
