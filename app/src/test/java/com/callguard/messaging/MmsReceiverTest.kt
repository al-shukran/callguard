package com.callguard.messaging

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.provider.Telephony
import androidx.test.core.app.ApplicationProvider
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
    }
}
