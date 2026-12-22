package com.callguard.call

import android.app.NotificationManager
import android.media.AudioManager
import com.callguard.data.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRulesTest {
    private val normal = AudioManager.RINGER_MODE_NORMAL
    private val vibrate = AudioManager.RINGER_MODE_VIBRATE
    private val silent = AudioManager.RINGER_MODE_SILENT

    @Test
    fun normalModeRingsAndVibrates() {
        assertEquals(RingPlan(sound = true, vibrate = true), ringPlan(silenced = false, dndSuppressed = false, ringerMode = normal))
    }

    @Test
    fun vibrateModeVibratesWithoutSound() {
        assertEquals(RingPlan(sound = false, vibrate = true), ringPlan(silenced = false, dndSuppressed = false, ringerMode = vibrate))
    }

    @Test
    fun silentModeDoesNothing() {
        assertFalse(ringPlan(silenced = false, dndSuppressed = false, ringerMode = silent).any)
    }

    @Test
    fun screeningSilenceStopsSoundAndVibrationEvenInNormalMode() {
        assertEquals(RingPlan(sound = false, vibrate = false), ringPlan(silenced = true, dndSuppressed = false, ringerMode = normal))
    }

    @Test
    fun doNotDisturbStopsSoundAndVibrationEvenInNormalMode() {
        assertEquals(RingPlan(sound = false, vibrate = false), ringPlan(silenced = false, dndSuppressed = true, ringerMode = normal))
    }

    private val all = NotificationManager.INTERRUPTION_FILTER_ALL
    private val priority = NotificationManager.INTERRUPTION_FILTER_PRIORITY
    private val alarms = NotificationManager.INTERRUPTION_FILTER_ALARMS
    private val none = NotificationManager.INTERRUPTION_FILTER_NONE

    private fun suppressed(
        sdk: Int,
        filter: Int,
        emergency: Boolean = false,
        priorityAllows: Boolean = false,
        platform: Boolean = false,
    ) = dndSuppresses(platform, sdk, filter, emergency, priorityAllows)

    @Test
    fun fromApi34ThePlatformsPerCallDoNotDisturbFlagDecides() {
        assertTrue(suppressed(sdk = 36, filter = all, platform = true))
        assertFalse(suppressed(sdk = 36, filter = none, platform = false))
        assertTrue(suppressed(sdk = 34, filter = priority, priorityAllows = true, platform = true))
    }

    @Test
    fun beforeApi34FilterAllRingsEveryCall() {
        listOf(29, 33).forEach { assertFalse(suppressed(sdk = it, filter = all)) }
    }

    @Test
    fun beforeApi34PriorityModeRingsCallsThePolicyLetsThrough() {
        listOf(29, 33).forEach {
            assertFalse(suppressed(sdk = it, filter = priority, priorityAllows = true))
            assertTrue(suppressed(sdk = it, filter = priority, priorityAllows = false))
        }
    }

    @Test
    fun beforeApi34AlarmsAndNoneModesHoldBackEveryNonEmergencyCall() {
        listOf(alarms, none, NotificationManager.INTERRUPTION_FILTER_UNKNOWN).forEach {
            assertTrue(suppressed(sdk = 33, filter = it, priorityAllows = true))
        }
    }

    @Test
    fun beforeApi34AnEmergencyCallRingsInEveryDoNotDisturbMode() {
        listOf(priority, alarms, none, NotificationManager.INTERRUPTION_FILTER_UNKNOWN).forEach {
            assertFalse(suppressed(sdk = 29, filter = it, emergency = true))
            assertFalse(suppressed(sdk = 33, filter = it, emergency = true))
        }
    }

    @Test
    fun priorityPolicyFollowsTheCallSendersSetting() {
        val calls = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
        val starredOnly = NotificationManager.Policy.PRIORITY_SENDERS_STARRED
        val contacts = NotificationManager.Policy.PRIORITY_SENDERS_CONTACTS
        val anyone = NotificationManager.Policy.PRIORITY_SENDERS_ANY

        assertTrue(priorityPolicyAllowsCall(calls, starredOnly, contact = true, starred = true, repeatCaller = false))
        assertFalse(priorityPolicyAllowsCall(calls, starredOnly, contact = true, starred = false, repeatCaller = false))
        assertTrue(priorityPolicyAllowsCall(calls, contacts, contact = true, starred = false, repeatCaller = false))
        assertFalse(priorityPolicyAllowsCall(calls, contacts, contact = false, starred = false, repeatCaller = false))
        assertTrue(priorityPolicyAllowsCall(calls, anyone, contact = false, starred = false, repeatCaller = false))
        assertFalse(priorityPolicyAllowsCall(0, anyone, contact = true, starred = true, repeatCaller = false))
    }

    @Test
    fun priorityPolicyLetsRepeatCallersThroughOnlyWhenAllowed() {
        val repeat = NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
        val starred = NotificationManager.Policy.PRIORITY_SENDERS_STARRED

        assertTrue(priorityPolicyAllowsCall(repeat, starred, contact = false, starred = false, repeatCaller = true))
        assertFalse(priorityPolicyAllowsCall(repeat, starred, contact = false, starred = false, repeatCaller = false))
        assertFalse(priorityPolicyAllowsCall(0, starred, contact = false, starred = false, repeatCaller = true))
    }

    @Test
    fun placedCallIsLoggedAsOutgoingWhateverHappened() {
        assertEquals("OUTGOING", unscreenedOutcome(Direction.OUTGOING, answered = true))
        assertEquals("OUTGOING", unscreenedOutcome(Direction.OUTGOING, answered = false))
    }

    @Test
    fun answeredIncomingCallIsLoggedAsAllowed() {
        assertEquals("ALLOWED", unscreenedOutcome(Direction.INCOMING, answered = true))
    }

    @Test
    fun unansweredIncomingCallIsLoggedAsMissed() {
        assertEquals("MISSED", unscreenedOutcome(Direction.INCOMING, answered = false))
    }
}
