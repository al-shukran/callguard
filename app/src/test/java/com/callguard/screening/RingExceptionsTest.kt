package com.callguard.screening

import com.callguard.core.PhoneNumber
import com.callguard.identity.Confidence
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.prefs.Settings
import com.callguard.prefs.UnknownCallerAction
import com.callguard.spam.SpamAssessment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingExceptionsTest {
    private val t0 = 10_000_000_000L
    private val minute = 60_000L
    private val n = PhoneNumber("+919876543210")
    private val unknown = ResolutionResult(n, null, SourceKind.NONE, Confidence.NONE)
    private val known = ResolutionResult(n, "Ravi", SourceKind.LOCAL_CONTACT, Confidence.HIGH)
    private val open = Settings(contactsOnly = false)

    private fun spam(isSpam: Boolean) = SpamAssessment(n, if (isSpam) 90 else 0, isSpam, "test")

    @Test
    fun repeatCallFourMinutesFiftyNineSecondsAfterThePreviousCallRings() {
        assertTrue(repeatCallRings(enabled = true, now = t0 + 5 * minute - 1_000, previousCallAt = t0))
    }

    @Test
    fun repeatCallFiveMinutesOneSecondAfterThePreviousCallDoesNotRing() {
        assertFalse(repeatCallRings(enabled = true, now = t0 + 5 * minute + 1_000, previousCallAt = t0))
    }

    @Test
    fun repeatCallRingsAreOffByDefault() {
        assertFalse(repeatCallRings(enabled = false, now = t0 + minute, previousCallAt = t0))
    }

    @Test
    fun firstCallFromANumberDoesNotRing() {
        assertFalse(repeatCallRings(enabled = true, now = t0, previousCallAt = null))
    }

    @Test
    fun previousCallInTheFutureDoesNotRing() {
        assertFalse(repeatCallRings(enabled = true, now = t0, previousCallAt = t0 + minute))
    }

    @Test
    fun deliveryWindowOneHourFiftyNineMinutesAfterADeliveryTextRings() {
        assertTrue(deliveryWindowRings(enabled = true, now = t0 + 119 * minute, lastDeliveryTextAt = t0))
    }

    @Test
    fun deliveryWindowTwoHoursOneMinuteAfterADeliveryTextDoesNotRing() {
        assertFalse(deliveryWindowRings(enabled = true, now = t0 + 121 * minute, lastDeliveryTextAt = t0))
    }

    @Test
    fun deliveryWindowIsOffByDefault() {
        assertFalse(deliveryWindowRings(enabled = false, now = t0 + minute, lastDeliveryTextAt = t0))
    }

    @Test
    fun noDeliveryTextMeansNoDeliveryWindow() {
        assertFalse(deliveryWindowRings(enabled = true, now = t0, lastDeliveryTextAt = null))
    }

    private fun decide(
        settings: Settings,
        identity: ResolutionResult = unknown,
        isSpam: Boolean = false,
        inContacts: Boolean = false,
        ringsAnyway: Boolean = true,
    ): ScreeningDecision {
        val effective = applyRingExceptions(settings, ringsAnyway, inContacts, isSpam)
        return ScreeningPolicy().decide(identity, spam(isSpam), effective, inContacts)
    }

    @Test
    fun liftedCallRingsThroughSilenceModeWithBlockAction() {
        val d = decide(open.copy(silenceMode = true, unknownCallerAction = UnknownCallerAction.BLOCK))
        assertEquals(ScreeningDecision.ALLOW, d)
    }

    @Test
    fun liftedCallRingsThroughContactsOnly() {
        assertEquals(ScreeningDecision.ALLOW, decide(open.copy(contactsOnly = true)))
    }

    @Test
    fun withoutAWindowTheSilenceRuleStillApplies() {
        assertEquals(ScreeningDecision.SILENCE, decide(open.copy(silenceMode = true), ringsAnyway = false))
    }

    @Test
    fun withoutAWindowContactsOnlyStillBlocks() {
        assertEquals(ScreeningDecision.BLOCK, decide(Settings(contactsOnly = true), ringsAnyway = false))
    }

    @Test
    fun blockListStillBlocksALiftedCall() {
        val d = decide(open.copy(blockList = setOf(n.e164), silenceMode = true))
        assertEquals(ScreeningDecision.BLOCK, d)
    }

    @Test
    fun spamIsNotLifted() {
        assertEquals(ScreeningDecision.BLOCK, decide(open.copy(contactsOnly = true), isSpam = true))
        assertEquals(ScreeningDecision.SILENCE, decide(open.copy(silenceMode = true), isSpam = true))
    }

    @Test
    fun contactIsUnaffected() {
        val settings = open.copy(contactsOnly = true, silenceMode = true)
        assertEquals(settings, applyRingExceptions(settings, ringsAnyway = true, inContacts = true, isSpam = false))
        assertEquals(ScreeningDecision.ALLOW, decide(settings, identity = known, inContacts = true))
    }
}
