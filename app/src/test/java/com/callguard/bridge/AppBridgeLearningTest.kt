package com.callguard.bridge

import android.app.Notification
import android.content.Context
import android.os.Bundle
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.data.CacheEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What the listener stores when a notification is posted (#45, #46). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppBridgeLearningTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val listener =
        Robolectric.buildService(AppBridgeListener::class.java).create().get().apply {
            signingCerts = mapOf("com.whatsapp" to setOf(installSigned(context, "com.whatsapp", TEST_CERT)))
        }
    private val cache = CallGuardApp.graph(context).repos.cache
    private val caller = PhoneNumber("+919876501234")
    private val marker = PhoneNumber("+919876500001")
    private var nextId = 0

    @Test
    fun profileNameInTheTitleIsStored() {
        post("+91 98765 01234 ~Ramesh")

        assertEquals("Ramesh", learned())
    }

    @Test
    fun nameInTheMessageTextIsNotStored() {
        post("+91 98765 01234") { putCharSequence(Notification.EXTRA_TEXT, "~ Bank Support") }

        assertNull(learned())
    }

    @Test
    fun groupSubjectIsNotStored() {
        post("9876501234 ~SBI Card") { putBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, true) }
        val subject = "9876501234 ~SBI Card"
        post("$subject: Asha") { putCharSequence(Notification.EXTRA_CONVERSATION_TITLE, subject) }

        assertNull(learned())
    }

    @Test
    fun oldCarrierNameIsReplaced() {
        cache.put(CacheEntry(caller.e164, "Bank Support", "call", 1L))

        post("+91 98765 01234 ~Ramesh")

        assertEquals("Ramesh", learned())
    }

    @Test
    fun nameFromATextIsKept() {
        cache.put(CacheEntry(caller.e164, "Asha Verma", "sms", 1L))

        post("+91 98765 01234 ~Ramesh")

        assertEquals("Asha Verma", learned())
    }

    /** The name stored for [caller] after every posted notification is handled. */
    private fun learned(): String? {
        // The listener handles notifications in order, so the marker's entry means the earlier ones are done.
        post("+91 98765 00001 ~Marker")
        val deadline = System.currentTimeMillis() + 10_000
        while (cache.get(marker) == null) {
            check(System.currentTimeMillis() < deadline) { "the listener did not handle the notification" }
            Thread.sleep(10)
        }
        return cache.get(caller)?.name
    }

    private fun post(
        title: String,
        extras: Bundle.() -> Unit = {},
    ) {
        val notification = Notification()
        notification.extras.putCharSequence(Notification.EXTRA_TITLE, title)
        notification.extras.extras()
        nextId += 1

        val app = "com.whatsapp"
        val user = Process.myUserHandle()

        @Suppress("DEPRECATION")
        val posted = StatusBarNotification(app, app, nextId, null, 0, 0, 0, notification, user, 1L)
        listener.onNotificationPosted(posted)
    }
}
