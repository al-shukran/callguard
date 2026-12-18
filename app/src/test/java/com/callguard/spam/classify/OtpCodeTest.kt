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
    fun findsADashedCode() {
        assertEquals("G-482913", Rules.otpCode("G-482913 is your verification code."))
        assertEquals("G-482913", Rules.otpCode("Your code is G-482913. Do not share it."))
    }

    @Test
    fun findsALettersAndDigitsCode() {
        assertEquals("A1B2C3", Rules.otpCode("Your OTP is A1B2C3."))
        assertEquals("X7K9PQ", Rules.otpCode("Use password X7K9PQ to sign in."))
    }

    @Test
    fun keepsTheNumberWhenItComesFirst() {
        assertEquals("553018", Rules.otpCode("Your OTP is 553018 for order AB12CD."))
    }

    @Test
    fun ignoresAPlainWordNearAKeyword() {
        assertNull(Rules.otpCode("Verification code expires soon, please wait."))
        assertNull(Rules.otpCode("Your code is ready, Verification complete."))
    }

    @Test
    fun ignoresDurationsAndLowercaseTokens() {
        assertNull(Rules.otpCode("Your code expires in 10min."))
    }

    @Test
    fun ignoresAmountsWithDecimals() {
        assertNull(Rules.otpCode("Rs 1234.50 debited from your account"))
    }
}
