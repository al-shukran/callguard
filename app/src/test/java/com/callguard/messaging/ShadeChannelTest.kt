package com.callguard.messaging

import com.callguard.spam.classify.SmsKind
import org.junit.Assert.assertEquals
import org.junit.Test

class ShadeChannelTest {
    @Test
    fun otpWithCardOnScreenPostsQuietly() {
        assertEquals(ShadeChannel.OTP_QUIET, shadeChannelFor(SmsKind.OTP, AlertMode.SOUND, overlayShown = true))
    }

    @Test
    fun otpWithoutCardKeepsTheHeadsUpFallback() {
        assertEquals(ShadeChannel.SOUND, shadeChannelFor(SmsKind.OTP, AlertMode.SOUND, overlayShown = false))
    }

    @Test
    fun silencedOtpStaysOnTheSilencedChannel() {
        assertEquals(ShadeChannel.SILENT, shadeChannelFor(SmsKind.OTP, AlertMode.SILENT, overlayShown = true))
    }

    @Test
    fun otherTextsIgnoreTheCard() {
        assertEquals(ShadeChannel.SOUND, shadeChannelFor(SmsKind.PERSONAL, AlertMode.SOUND, overlayShown = true))
        assertEquals(ShadeChannel.SILENT, shadeChannelFor(SmsKind.PERSONAL, AlertMode.SILENT, overlayShown = true))
    }
}
