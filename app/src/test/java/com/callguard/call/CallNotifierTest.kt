package com.callguard.call

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.telecom.Call
import androidx.test.core.app.ApplicationProvider
import com.callguard.R
import com.callguard.data.Direction
import com.callguard.identity.Confidence
import com.callguard.identity.SourceKind
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

private const val NUMBER = "+919876501234"

// No-break spaces (U+00A0), so that a line of the notification never splits the number.
private val SHOWN_NUMBER = "+91 98765 01234".replace(' ', Char(0xA0))

/** The words, icons, colour and fixed parts of the notifications that stand for calls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallNotifierTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val realSdk = Build.VERSION.SDK_INT

    @After
    fun restoreSdk() = ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", realSdk)

    @Test
    fun aRingingCallKeepsItsChannelFullScreenIntentAndAnswerAndDecline() {
        // Android 14 and later can refuse full-screen intents, and Robolectric refuses them. 33 is the last release
        // that always allows them.
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 33)

        CallNotifier.show(context, call(), uiVisible = false, screenOn = true)

        val notice = posted()
        assertEquals("incoming_calls", notice.channelId)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, manager.getNotificationChannel(notice.channelId).importance)
        assertOpensTheCallScreen(notice.fullScreenIntent)
        assertOpensTheCallScreen(notice.contentIntent)
        assertEquals("android.app.Notification\$CallStyle", notice.extras.getString(Notification.EXTRA_TEMPLATE))
        assertEquals(CallActionReceiver.ACTION_ANSWER, actionOf(notice, Notification.EXTRA_ANSWER_INTENT))
        assertEquals(CallActionReceiver.ACTION_DECLINE, actionOf(notice, Notification.EXTRA_DECLINE_INTENT))
        assertLook(R.drawable.ic_stat_ringing, notice)
    }

    @Test
    fun aRingingCallInThePlainFormKeepsItsWordsAndButtons() {
        CallNotifier.show(context, call(), uiVisible = true, screenOn = true)

        val notice = posted()
        assertEquals("incoming_calls_silent", notice.channelId)
        assertNull(notice.fullScreenIntent)
        assertEquals(SHOWN_NUMBER, words(notice, Notification.EXTRA_TITLE))
        assertEquals("Incoming call", words(notice, Notification.EXTRA_TEXT))
        assertEquals(listOf("Decline", "Answer"), notice.actions.map { it.title.toString() })
        assertLook(R.drawable.ic_stat_ringing, notice)
    }

    @Test
    fun aSilencedCallFromAHiddenNumberReadsPrivateNumber() {
        val hidden = call().copy(number = "PRIVATE", displayNumber = "Private number", hidden = true, silenced = true)

        CallNotifier.show(context, hidden, uiVisible = false, screenOn = true)

        val notice = posted()
        assertEquals("silenced_calls", notice.channelId)
        assertEquals("Private number", words(notice, Notification.EXTRA_TITLE))
        assertEquals("Silenced call", words(notice, Notification.EXTRA_TEXT))
        assertLook(R.drawable.ic_stat_ringing, notice)
    }

    @Test
    fun aCallWithNoNumberIsNamedPrivateNumber() {
        val details = bare(Call.Details::class.java)
        val telecomCall = bare(Call::class.java)
        ReflectionHelpers.setField(telecomCall, "mDetails", details)
        ReflectionHelpers.setField(telecomCall, "mState", Call.STATE_RINGING)

        CallManager.add(telecomCall)
        val shown =
            CallManager.calls.value
                .single()
                .displayNumber
        CallManager.remove(telecomCall)

        assertEquals("Private number", shown)
    }

    @Test
    fun theCallInProgressAndItsEndShowTheCallIcon() {
        val active = call(name = "Anita Rao").copy(phase = CallPhase.ACTIVE, connectTime = 1L)

        val plain = CallNotifier.ongoing(context, active, callStyle = false)
        assertEquals("ongoing_calls", plain.channelId)
        assertEquals("Anita Rao", words(plain, Notification.EXTRA_TITLE))
        assertEquals("Ongoing call", words(plain, Notification.EXTRA_TEXT))
        assertEquals(listOf("Hang up"), plain.actions.map { it.title.toString() })
        assertLook(R.drawable.ic_stat_call, plain)
        assertLook(R.drawable.ic_stat_call, CallNotifier.ongoing(context, active, callStyle = true))
        assertLook(R.drawable.ic_stat_call, CallNotifier.ended(context))
    }

    @Test
    @Config(qualifiers = "+night")
    fun theAccentFollowsTheNightTheme() {
        assertEquals(0xFFFBF6EC.toInt(), CallNotifier.ended(context).color)
    }

    private fun call(name: String? = null) =
        CallState(
            id = 1L,
            direction = Direction.INCOMING,
            number = NUMBER,
            displayNumber = "+91 98765 01234",
            hidden = false,
            name = name,
            source = SourceKind.NONE,
            confidence = Confidence.NONE,
            spam = false,
            spamScore = 0,
            phase = CallPhase.RINGING,
            connectTime = null,
            silenced = false,
            muted = false,
            route = AudioRoute.EARPIECE,
            canHold = false,
        )

    private fun posted(): Notification = shadowOf(manager).allNotifications.single()

    private fun words(
        notice: Notification,
        key: String,
    ): String? = notice.extras.getCharSequence(key)?.toString()

    private fun assertLook(
        icon: Int,
        notice: Notification,
    ) {
        assertEquals(icon, notice.smallIcon.resId)
        assertEquals(0xFF2B2530.toInt(), notice.color)
    }

    private fun assertOpensTheCallScreen(intent: PendingIntent?) {
        assertNotNull(intent)
        assertEquals(InCallActivity::class.java.name, shadowOf(intent).savedIntent.component?.className)
    }

    @Suppress("DEPRECATION")
    private fun actionOf(
        notice: Notification,
        key: String,
    ): String? {
        val intent = notice.extras.getParcelable<PendingIntent>(key)
        return shadowOf(intent).savedIntent.action
    }

    /** An instance of a platform class with no public constructor, built with zero, false and null arguments. */
    private fun <T> bare(cls: Class<T>): T {
        val constructor = cls.declaredConstructors.maxByOrNull { it.parameterCount }!!
        constructor.isAccessible = true
        val arguments =
            constructor.parameterTypes.map<Class<*>, Any?> {
                when (it) {
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Boolean::class.javaPrimitiveType -> false
                    else -> null
                }
            }
        return cls.cast(constructor.newInstance(*arguments.toTypedArray()))!!
    }
}
