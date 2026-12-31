package com.callguard.messaging

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.provider.Telephony
import androidx.test.core.app.ApplicationProvider
import com.callguard.R
import com.callguard.core.PhoneNumber
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MmsReceiverTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun wapPushPostsANoticeThatAPictureOrGroupMessageArrived() {
        MmsReceiver().onReceive(app, Intent(Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION))

        val notices = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(1, notices.size)
        assertEquals("Picture or group message", notices.single().extras.getString(Notification.EXTRA_TITLE))
        assertLook(notices.single())
    }

    @Test
    fun aTextFromANumberKeepsTheNumberOnOneLineAndItsButtons() {
        MessageNotifier.post(
            app,
            PhoneNumber("+919876504321"),
            name = null,
            body = "482915 is your one-time code. Do not share it.",
            mode = AlertMode.SILENT,
            keepOpen = true,
            channel = ShadeChannel.OTP_QUIET,
        )

        val notice = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals("otp_silent", notice.channelId)
        val shown = "+91 98765 04321".replace(' ', Char(0xA0))
        assertEquals(shown, notice.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(listOf("Reply", "Mark read", "Close"), notice.actions.map { it.title.toString() })
        assertLook(notice)
    }

    private fun assertLook(notice: Notification) {
        assertEquals(R.drawable.ic_stat_message, notice.smallIcon.resId)
        assertEquals(0xFF2B2530.toInt(), notice.color)
    }
}
