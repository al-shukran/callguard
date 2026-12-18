package com.callguard.bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CardSlotTest {
    @Test
    fun aCallCardReplacesOnlyTheCallCard() {
        assertEquals(listOf(CardSlot.CALL), slotsReplacedBy(CardSlot.CALL))
        assertFalse(slotsReplacedBy(CardSlot.CALL).contains(CardSlot.OTP))
    }

    @Test
    fun anOtpCardReplacesOnlyTheOtpCard() {
        assertEquals(listOf(CardSlot.OTP), slotsReplacedBy(CardSlot.OTP))
    }
}
