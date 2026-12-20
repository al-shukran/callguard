package com.callguard.screening

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CallLog
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.data.CallLogEntry
import com.callguard.data.Direction
import com.callguard.identity.SourceKind
import com.callguard.prefs.Settings
import com.callguard.prefs.UnknownCallerAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Emergency calls ring whatever the settings; calls with an odd or hidden number are still screened (#63). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmergencyScreeningTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val graph = CallGuardApp.graph(context)
    private val store = graph.settingsStore
    private val now = 1_800_000_000_000L
    private val hour = 60 * 60_000L
    private val stranger = "+919876501234"

    @Before
    fun grantContacts() {
        // Contacts only applies only with READ_CONTACTS; the phonebook stays empty, so every caller is a stranger.
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CONTACTS)
    }

    /** The answer sent for an incoming call once its full screening finished. */
    private fun answer(raw: String?): ScreeningDecision {
        val number = screeningNumber(raw)
        val screened = screenCall(graph, number, cnap = null, now = now)
        val emergency = EmergencyCalls.mustRing(context, raw, inCallbackMode = false, now = now)
        return answerFor(Direction.INCOMING, number.e164, store.settings.value, screened.decision, emergency)
    }

    @Test
    fun emergencyNumberRingsWithContactsOnlyAndTheBlockList() {
        store.update { Settings(contactsOnly = true, blockSpam = true, blockList = setOf("112")) }

        assertTrue(EmergencyCalls.isEmergencyNumber(context, "112"))
        assertEquals(ScreeningDecision.ALLOW, answer("112"))
    }

    @Test
    fun emergencyNumberRingsInSilenceMode() {
        store.update {
            Settings(contactsOnly = false, silenceMode = true, unknownCallerAction = UnknownCallerAction.BLOCK)
        }

        assertEquals(ScreeningDecision.ALLOW, answer("112"))
    }

    @Test
    fun strangerIsBlockedWithContactsOnlyOutsideAnEmergency() {
        assertFalse(EmergencyCalls.isEmergencyNumber(context, stranger))
        assertEquals(ScreeningDecision.BLOCK, answer(stranger))
    }

    @Test
    fun anyCallerRingsWithinTheWindowAfterAnOutgoingEmergencyCall() {
        store.update { it.copy(blockList = setOf(stranger)) }
        EmergencyCalls.noteOutgoing(context, "112", networkEmergency = false, now = now - hour)

        assertEquals(ScreeningDecision.ALLOW, answer(stranger))
        assertEquals(ScreeningDecision.ALLOW, answer(null))
        assertEquals(ScreeningDecision.ALLOW, answer("12345678"))
    }

    @Test
    fun theWindowEndsTwoHoursAfterTheEmergencyCall() {
        val placedAt = now - EMERGENCY_CALLBACK_WINDOW_MILLIS
        EmergencyCalls.noteOutgoing(context, "112", networkEmergency = false, now = placedAt)

        assertEquals(ScreeningDecision.BLOCK, answer(stranger))
    }

    @Test
    fun networkIdentifiedEmergencyCallOpensTheWindow() {
        EmergencyCalls.noteOutgoing(context, "1234", networkEmergency = true, now = now)

        assertEquals(now, store.lastEmergencyCallAt)
    }

    @Test
    fun ordinaryOutgoingCallOpensNoWindow() {
        EmergencyCalls.noteOutgoing(context, stranger, networkEmergency = false, now = now)

        assertNull(store.lastEmergencyCallAt)
    }

    @Test
    fun callInEmergencyCallbackModeRings() {
        assertTrue(EmergencyCalls.mustRing(context, stranger, inCallbackMode = true, now = now))
        assertFalse(EmergencyCalls.mustRing(context, stranger, inCallbackMode = false, now = now))
    }

    @Test
    fun callbackWindowCoversAClockSetBackButNotFarAhead() {
        assertTrue(inEmergencyCallbackWindow(now, now))
        assertTrue(inEmergencyCallbackWindow(now, now - EMERGENCY_CALLBACK_WINDOW_MILLIS + 1))
        assertFalse(inEmergencyCallbackWindow(now, now - EMERGENCY_CALLBACK_WINDOW_MILLIS))
        assertTrue(inEmergencyCallbackWindow(now, now + hour))
        assertFalse(inEmergencyCallbackWindow(now, now + EMERGENCY_CALLBACK_WINDOW_MILLIS + 1))
        assertFalse(inEmergencyCallbackWindow(now, null))
    }

    @Test
    fun resetKeepsTheEmergencyCallTime() {
        EmergencyCalls.noteOutgoing(context, "112", networkEmergency = false, now = now)

        store.reset()

        assertEquals(now, store.lastEmergencyCallAt)
    }

    @Test
    fun numbersThatDoNotNormalizeAreScreenedWithContactsOnly() {
        for (raw in listOf("12345678", "123456789", "123456789012345")) {
            assertEquals(raw, ScreeningDecision.BLOCK, answer(raw))
        }
    }

    @Test
    fun hiddenCallerIsScreenedWithContactsOnly() {
        assertEquals(ScreeningVerdicts.PRIVATE_KEY, screeningNumber(null).e164)
        assertEquals(ScreeningVerdicts.PRIVATE_KEY, screeningNumber("  ").e164)
        assertEquals(ScreeningDecision.BLOCK, answer(null))
    }

    @Test
    fun numberThatDoesNotNormalizeFollowsTheBlockListAndSilenceMode() {
        store.update { Settings(contactsOnly = false, blockList = setOf("12345678")) }
        assertEquals(ScreeningDecision.BLOCK, answer("12345678"))

        store.update { Settings(contactsOnly = false, silenceMode = true) }
        assertEquals(ScreeningDecision.SILENCE, answer(null))
        assertEquals(ScreeningDecision.SILENCE, answer("123456789"))
    }

    @Test
    fun hiddenCallerIsNeverARepeatCaller() {
        store.update { it.copy(repeatCallersRing = true) }
        for (raw in listOf(ScreeningVerdicts.PRIVATE_KEY, "12345678")) {
            val entry =
                CallLogEntry(
                    number = raw,
                    name = null,
                    source = SourceKind.NONE,
                    direction = Direction.INCOMING,
                    outcome = "BLOCKED",
                    timestamp = now - 60_000L,
                )
            graph.repos.calls.add(entry)
        }

        assertEquals(ScreeningDecision.BLOCK, answer(null))
        assertEquals(ScreeningDecision.ALLOW, answer("12345678"))
    }

    @Test
    fun emergencyCallInThePhoneCallLogOpensTheWindow() {
        // Placed from another dialer: neither CallGuard service saw it, so only the phone's call log has it.
        FakeCallLog.rows = listOf(Triple("112", now - hour, CallLog.Calls.OUTGOING_TYPE))
        Robolectric.setupContentProvider(FakeCallLog::class.java, CallLog.AUTHORITY)
        store.update { it.copy(blockList = setOf(stranger)) }

        assertEquals(ScreeningDecision.BLOCK, answer(null))

        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CALL_LOG)
        assertEquals(ScreeningDecision.ALLOW, answer(stranger))
        assertEquals(ScreeningDecision.ALLOW, answer(null))
    }

    @Test
    fun callLogOpensNoWindowForOtherCalls() {
        FakeCallLog.rows =
            listOf(
                Triple("112", now - EMERGENCY_CALLBACK_WINDOW_MILLIS, CallLog.Calls.OUTGOING_TYPE),
                Triple("112", now - hour, CallLog.Calls.INCOMING_TYPE),
                Triple(stranger, now - hour, CallLog.Calls.OUTGOING_TYPE),
            )
        Robolectric.setupContentProvider(FakeCallLog::class.java, CallLog.AUTHORITY)
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CALL_LOG)

        assertFalse(EmergencyCalls.loggedEmergencyCall(context, now))
        assertEquals(ScreeningDecision.BLOCK, answer(null))
    }

    @Test
    fun phoneWithoutCallingHasNoEmergencyNumbers() {
        // Thrown by TelephonyManager.isEmergencyNumber on a phone without FEATURE_TELEPHONY_CALLING, on every call.
        assertFalse(EmergencyCalls.unsureIsEmergency { throw UnsupportedOperationException() })
        assertTrue(EmergencyCalls.unsureIsEmergency { throw IllegalStateException() })
        assertTrue(EmergencyCalls.unsureIsEmergency { null })
        assertFalse(EmergencyCalls.unsureIsEmergency { false })
    }
}

/** The phone's call log, holding [rows] of number, date and type. It ignores the selection, so readers check. */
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
        rows.forEach { (number, date, type) -> cursor.addRow(arrayOf<Any>(number, date, type)) }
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

    companion object {
        var rows: List<Triple<String, Long, Int>> = emptyList()
    }
}
