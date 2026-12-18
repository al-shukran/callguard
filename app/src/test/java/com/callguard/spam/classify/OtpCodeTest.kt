package com.callguard.spam.classify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpCodeTest {
    @Test
    fun findsTheCodeInAnOtpText() {
        assertEquals("482913", Rules.otpCode("Your OTP is 482913. Do not share it."))
    }

    @Test
    fun findsNoCodeInAPlainText() {
        assertNull(Rules.otpCode("Your parcel is out for delivery."))
    }

    @Test
    fun ignoresAmountsWithDecimals() {
        assertNull(Rules.otpCode("Rs 1234.50 debited from your account"))
    }
}
