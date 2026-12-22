package com.callguard.call

import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.Vibrator
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.screening.ScreeningDecision
import com.callguard.screening.ScreeningVerdicts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

private const val STARRED = "+919876501201"
private const val PLAIN_CONTACT = "+919876501202"
private const val STRANGER = "+919876501203"

/** Contacts by number for [FakeContacts], and the numbers with an incoming call in [FakeCallLog]. */
private object FakeData {
    val contacts = mutableMapOf<String, Boolean>()
    val recentIncoming = mutableListOf<Pair<String, Long>>()
    val recentBlocked = mutableListOf<Pair<String, Long>>()

    @Volatile var callLogRead = false
}

class FakeContacts : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val columns = projection ?: arrayOf(ContactsContract.PhoneLookup._ID)
        val cursor = MatrixCursor(columns)
        val isLookup = uri.toString().startsWith(ContactsContract.PhoneLookup.CONTENT_FILTER_URI.toString())
        val starred = if (isLookup) FakeData.contacts[uri.lastPathSegment] else null
        if (starred != null) {
            cursor.addRow(
                columns.map {
                    when (it) {
                        ContactsContract.PhoneLookup.STARRED -> if (starred) 1 else 0
                        ContactsContract.PhoneLookup.DISPLAY_NAME -> "Asha Test"
                        else -> 1L
                    }
                },
            )
        }
        return cursor
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0
}

class FakeCallLog : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor = MatrixCursor(arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE))
        val missed = CallLog.Calls.MISSED_TYPE
        val blocked = CallLog.Calls.BLOCKED_TYPE
        FakeData.recentIncoming.forEach { (number, date) -> cursor.addRow(arrayOf<Any>(number, date, missed)) }
        FakeData.recentBlocked.forEach { (number, date) -> cursor.addRow(arrayOf<Any>(number, date, blocked)) }
        FakeData.callLogRead = true
        return cursor
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ) = 0
}

/**
 * Do Not Disturb on the real CallManager path (add, publish, ringer). Before API 34 CallGuard rings in place of the
 * system ringer, so it applies the Do Not Disturb policy itself. The tests run on the API 35 runtime with SDK_INT set
 * to 33, the last release without the platform's per-call flag.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DndRingingTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val realSdk = Build.VERSION.SDK_INT
    private val calls = mutableListOf<Call>()
    private lateinit var service: ServiceController<CallGuardInCallService>

    @Before
    fun setUp() {
        FakeData.contacts.clear()
        FakeData.recentIncoming.clear()
        FakeData.recentBlocked.clear()
        FakeData.callLogRead = false
        FakeData.contacts[STARRED] = true
        FakeData.contacts[PLAIN_CONTACT] = false
        Robolectric.setupContentProvider(FakeContacts::class.java, ContactsContract.AUTHORITY)
        Robolectric.setupContentProvider(FakeCallLog::class.java, CallLog.AUTHORITY)
        shadowOf(nm).setNotificationPolicyAccessGranted(true)
        CallGuardApp.graph(context)
        service = Robolectric.buildService(CallGuardInCallService::class.java).create()
        sdk(33)
    }

    @After
    fun tearDown() {
        calls.forEach { CallManager.remove(it) }
        service.destroy()
        sdk(realSdk)
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    private fun sdk(level: Int) = ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", level)

    private fun dnd(
        filter: Int,
        categories: Int = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS,
        senders: Int = NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
        inEffect: NotificationManager.Policy? = null,
    ) {
        val messages = NotificationManager.Policy.PRIORITY_SENDERS_ANY
        val default = NotificationManager.Policy(categories, senders, messages)
        nm.notificationPolicy = default
        // With no schedule active, the policy in effect is the default one.
        shadowOf(nm).setConsolidatedNotificationPolicy(inEffect ?: default)
        nm.setInterruptionFilter(filter)
    }

    private fun ring(
        number: String,
        properties: Int = 0,
        extras: Bundle = Bundle(),
    ): Call {
        val details = ReflectionHelpers.callConstructor(Call.Details::class.java, *defaults(Call.Details::class.java))
        ReflectionHelpers.setField(details, "mHandle", Uri.fromParts("tel", number, null))
        ReflectionHelpers.setField(details, "mExtras", extras)
        ReflectionHelpers.setField(details, "mCallProperties", properties)
        ReflectionHelpers.setField(details, "mCallDirection", Call.Details.DIRECTION_INCOMING)
        val call = ReflectionHelpers.callConstructor(Call::class.java, *defaults(Call::class.java))
        ReflectionHelpers.setField(call, "mDetails", details)
        ReflectionHelpers.setField(call, "mState", Call.STATE_RINGING)
        calls += call
        CallManager.add(call)
        return call
    }

    /** Arguments for the widest constructor of [cls]: zero, false or null. */
    private fun defaults(cls: Class<*>): Array<ReflectionHelpers.ClassParameter<*>> {
        val constructor = cls.declaredConstructors.maxByOrNull { it.parameterCount }!!
        return constructor.parameterTypes
            .map {
                val value: Any? =
                    when (it) {
                        Int::class.javaPrimitiveType -> 0
                        Long::class.javaPrimitiveType -> 0L
                        Boolean::class.javaPrimitiveType -> false
                        else -> null
                    }
                @Suppress("UNCHECKED_CAST")
                ReflectionHelpers.ClassParameter(it as Class<Any?>, value)
            }.toTypedArray()
    }

    private fun vibrating(): Boolean = shadowOf(context.getSystemService(Vibrator::class.java)).isVibrating

    private fun shownSilenced(): Boolean =
        CallManager.calls.value
            .single()
            .silenced

    /** Runs the main looper until [done] holds or 5 seconds pass. The Do Not Disturb check runs in the background. */
    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10L)
        }
    }

    /** Waits until the background check has read the call log, its last step, and is back on the main looper. */
    private fun settleCheck() {
        settle { FakeData.callLogRead }
        val end = System.currentTimeMillis() + 300L
        while (System.currentTimeMillis() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10L)
        }
    }

    @Test
    fun starredContactRingsInPriorityModeThatAllowsStarredCallers() {
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY)

        ring(STARRED)
        settle { vibrating() }

        assertTrue(vibrating())
        assertFalse(shownSilenced())
    }

    @Test
    fun emergencyCallbackRingsInEveryDoNotDisturbMode() {
        listOf(
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            NotificationManager.INTERRUPTION_FILTER_ALARMS,
            NotificationManager.INTERRUPTION_FILTER_NONE,
        ).forEach { filter ->
            dnd(filter)
            val call = ring(STRANGER, properties = Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE)
            shadowOf(Looper.getMainLooper()).idle()

            assertTrue("filter $filter", vibrating())
            assertFalse("filter $filter", shownSilenced())
            CallManager.remove(call)
            calls -= call
        }
    }

    @Test
    fun callSoonAfterAnOutgoingEmergencyCallRingsInAlarmsMode() {
        CallGuardApp.graph(context).settingsStore.lastEmergencyCallAt = System.currentTimeMillis() - 10 * 60_000L
        dnd(NotificationManager.INTERRUPTION_FILTER_ALARMS)

        ring(STRANGER)
        settle { vibrating() }

        assertTrue(vibrating())
        assertFalse(shownSilenced())
    }

    @Test
    fun repeatCallerRingsWhenThePolicyAllowsRepeatCallers() {
        FakeData.recentIncoming += STRANGER to System.currentTimeMillis() - 5 * 60_000L
        dnd(
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            categories = NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS,
        )

        ring(STRANGER)
        settle { vibrating() }

        assertTrue(vibrating())
    }

    @Test
    fun callerThePolicyDoesNotAllowStaysQuietAndShowsSilenced() {
        FakeData.recentIncoming += STRANGER to System.currentTimeMillis() - 30 * 60_000L
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY)

        ring(PLAIN_CONTACT)
        settleCheck()

        assertFalse(vibrating())
        assertTrue(shownSilenced())
    }

    @Test
    fun starredContactStaysQuietInAlarmsModeAndShowsSilenced() {
        dnd(NotificationManager.INTERRUPTION_FILTER_ALARMS)

        ring(STARRED)
        settleCheck()

        assertFalse(vibrating())
        assertTrue(shownSilenced())
        // The check did find the starred contact: the same call rings once the mode is Priority.
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        CallManager.onAudioChanged(CallAudioState(false, CallAudioState.ROUTE_EARPIECE, CallAudioState.ROUTE_EARPIECE))
        assertTrue(vibrating())
    }

    @Test
    fun anActiveSchedulesOwnSettingsDecideNotTheDefaultOnes() {
        val noCalls = NotificationManager.Policy(0, 0, 0)
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY, inEffect = noCalls)

        ring(STARRED)
        settleCheck()

        assertFalse(vibrating())
        assertTrue(shownSilenced())
    }

    @Test
    fun aStarredContactRingsWhenAnActiveScheduleAllowsStarredCallers() {
        val starredCalls =
            NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                0,
            )
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY, categories = 0, inEffect = starredCalls)

        ring(STARRED)
        settle { vibrating() }

        assertTrue(vibrating())
        assertFalse(shownSilenced())
    }

    @Test
    fun onApi29TheDefaultSettingsDecide() {
        sdk(29)
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY, inEffect = NotificationManager.Policy(0, 0, 0))

        ring(STARRED)
        settle { vibrating() }

        assertTrue(vibrating())
    }

    @Test
    fun aBlockedCallDoesNotMakeTheNextCallARepeatCaller() {
        FakeData.recentBlocked += STRANGER to System.currentTimeMillis() - 5 * 60_000L
        dnd(
            NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            categories = NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS,
        )

        ring(STRANGER)
        settleCheck()

        assertFalse(vibrating())
        assertTrue(shownSilenced())
    }

    @Test
    fun aStarredContactThatScreeningSilencedStaysQuietInPriorityMode() {
        val now = System.currentTimeMillis()
        ScreeningVerdicts.record(ScreeningVerdicts.keyFor(STARRED), ScreeningDecision.SILENCE, now = now)
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY)

        ring(STARRED)
        settleCheck()

        assertFalse(vibrating())
        assertTrue(shownSilenced())
    }

    @Test
    fun withoutDoNotDisturbEveryCallRings() {
        ring(STRANGER)
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(vibrating())
        assertFalse(shownSilenced())
    }

    @Test
    fun fromApi34ThePlatformFlagDecidesAndASuppressedCallShowsSilenced() {
        sdk(realSdk)
        dnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY)

        ring(STARRED, extras = Bundle().apply { putBoolean(Call.EXTRA_IS_SUPPRESSED_BY_DO_NOT_DISTURB, true) })
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(35, Build.VERSION.SDK_INT)
        assertFalse(vibrating())
        assertTrue(shownSilenced())
    }
}
