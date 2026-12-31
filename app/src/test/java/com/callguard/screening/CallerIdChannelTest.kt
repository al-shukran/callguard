package com.callguard.screening

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.callguard.core.PhoneNumber
import com.callguard.identity.Confidence
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.spam.SpamAssessment
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/** Channel of the caller ID card. Robolectric cannot draw the overlay, so the card is read from the shade. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallerIdChannelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val number = PhoneNumber("+919876501234")
    private val identity = ResolutionResult(number, "MEERA TEST", SourceKind.CNAP, Confidence.HIGH)
    private val clean = SpamAssessment(number, 0, false, "no spam signals")

    @Test
    fun cardIsQuietWhenTheOverlayIsAllowedAndTheScreenIsUnlocked() {
        ShadowSettings.setCanDrawOverlays(true)
        assertEquals("caller_id_quiet", cardChannel())
    }

    @Test
    fun cardKeepsCallerIdWithoutOverlayPermission() {
        ShadowSettings.setCanDrawOverlays(false)
        assertEquals("caller_id", cardChannel())
    }

    @Test
    fun cardKeepsCallerIdWhenTheScreenIsLocked() {
        ShadowSettings.setCanDrawOverlays(true)
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        assertEquals("caller_id", cardChannel())
    }

    /** Posts the card and returns the channel of the notification that carries the card text. */
    private fun cardChannel(): String? {
        val text = callerCardText(identity, clean).text
        CallerIdNotifier(context).showCard(number, identity, clean, ScreeningDecision.ALLOW)
        return shadowOf(context.getSystemService(NotificationManager::class.java))
            .allNotifications
            .single { it.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() == text }
            .channelId
    }
}
