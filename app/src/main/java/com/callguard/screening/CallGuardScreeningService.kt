package com.callguard.screening

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import com.callguard.AppGraph
import com.callguard.CallGuardApp
import com.callguard.call.Dialer
import com.callguard.core.PhoneNumber
import com.callguard.data.CallLogEntry
import com.callguard.data.Direction
import com.callguard.identity.LookupContext
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.spam.SpamAssessment
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit

/**
 * Answers and logs calls. Android binds a third-party screening service only for calls that are not from contacts,
 * so contacts are never screened here.
 *
 * Each call gets exactly one answer. The full screening runs on [worker]. If it has not finished within
 * [SCREENING_DEADLINE_MILLIS], the timer answers with the lists-only fallback and the late result is dropped.
 * An emergency call ([EmergencyCalls.mustRing]) is allowed by both answers. A call whose number does not normalize,
 * or that has no number, is screened under its [screeningNumber]. Outgoing calls are allowed at once and are only
 * logged; an outgoing emergency call opens the emergency callback window.
 */
class CallGuardScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        val answer = CallAnswer { decision -> respond(callDetails, decision) }
        try {
            val graph = CallGuardApp.graph(this)
            val settings = graph.settingsStore.settings.value
            val raw = callDetails.handle?.schemeSpecificPart
            val call =
                CallInfo(
                    cnap =
                        trustedCnapName(
                            name = callDetails.callerDisplayName,
                            presentation = callDetails.callerDisplayNamePresentation,
                            allowedPresentation = TelecomManager.PRESENTATION_ALLOWED,
                        ),
                    // Unknown direction is screened like an incoming call: only outgoing calls skip screening.
                    direction = if (callDetails.callDirection == Call.Details.DIRECTION_OUTGOING) Direction.OUTGOING else Direction.INCOMING,
                    arrivedAt = System.currentTimeMillis(),
                )
            val number = screeningNumber(raw)
            val inCallbackMode = callDetails.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE)
            // Checked once, by the worker or the deadline, whichever needs it first.
            val emergency = lazy { EmergencyCalls.mustRing(this, raw, inCallbackMode, call.arrivedAt) }

            /** The answer for [screened], or the lists-only fallback when it is null. */
            fun answerWith(screened: ScreeningDecision?): ScreeningDecision {
                val mustRing = call.direction == Direction.INCOMING && emergency.value
                return answerFor(call.direction, number.e164, settings, screened, mustRing)
            }

            // Outgoing calls are answered at once. Incoming calls wait for the full screening, bounded by the deadline.
            val deadline =
                if (call.direction == Direction.INCOMING) {
                    val fallback = Runnable { answer.offer(answerWith(null)) }
                    timer.schedule(fallback, SCREENING_DEADLINE_MILLIS, TimeUnit.MILLISECONDS)
                } else {
                    answer.offer(ScreeningDecision.ALLOW)
                    null
                }
            val networkEmergency = callDetails.hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL)
            worker.execute {
                runCatching {
                    if (call.direction == Direction.OUTGOING) {
                        runCatching { EmergencyCalls.noteOutgoing(this, raw, networkEmergency, call.arrivedAt) }
                    }
                    val screened = runCatching { screenCall(graph, number, call.cnap, call.arrivedAt) }.getOrNull()
                    val sent = answer.offer(answerWith(screened?.decision))
                    deadline?.cancel(false)
                    afterAnswer(graph, call, number, screened, sent)
                }
            }
        } catch (t: Throwable) {
            answer.offer(ScreeningDecision.ALLOW)
        }
    }

    /** Sends one answer to the platform. A failure here leaves the platform's own default in place. */
    private fun respond(
        callDetails: Call.Details,
        decision: ScreeningDecision,
    ) {
        // Recorded before the answer goes out, so the in-call service finds it when the platform adds the call.
        ScreeningVerdicts.record(ScreeningVerdicts.keyFor(callDetails.handle?.schemeSpecificPart), decision)
        val spec = decision.responseSpec()
        val response =
            CallScreeningService.CallResponse
                .Builder()
                .setDisallowCall(spec.disallowCall)
                .setRejectCall(spec.rejectCall)
                .setSkipCallLog(spec.skipCallLog)
                .setSkipNotification(spec.skipNotification)
                .setSilenceCall(spec.silenceCall)
                .build()
        runCatching { respondToCall(callDetails, response) }
    }

    /**
     * Logging and the notices. Runs after the answer went out, so nothing here delays the call.
     * The log records the answer that was actually sent, which may be the deadline fallback.
     */
    private fun afterAnswer(
        graph: AppGraph,
        call: CallInfo,
        number: PhoneNumber,
        screened: Screened?,
        sent: ScreeningDecision,
    ) {
        val identity = screened?.identity
        val name = identity?.name ?: call.cnap
        val source = identity?.source ?: if (call.cnap != null) SourceKind.CNAP else SourceKind.NONE
        runCatching {
            graph.repos.calls.add(
                CallLogEntry(
                    number = number.e164,
                    name = name,
                    source = source,
                    direction = call.direction,
                    outcome = if (call.direction == Direction.OUTGOING) "OUTGOING" else sent.logOutcome(),
                    timestamp = call.arrivedAt,
                ),
            )
        }
        if (call.direction == Direction.INCOMING) {
            runCatching {
                val notifier = CallerIdNotifier(this)
                when {
                    sent == ScreeningDecision.BLOCK -> {
                        notifier.showBlocked(number, name)
                    }

                    // No card: as the default dialer the in-call screen already shows who is calling, and a hidden
                    // caller has no number to show.
                    Dialer.isDefaultDialer(this) || number.e164 == ScreeningVerdicts.PRIVATE_KEY -> {
                        Unit
                    }

                    screened != null && (screened.identity.isKnown || graph.settingsStore.settings.value.showCardForUnknown) -> {
                        notifier.showCard(number, screened.identity, screened.spam, sent)
                    }
                }
            }
        }
    }

    private companion object {
        /** Full screening runs here, so a slow lookup never blocks the main thread. Two threads let two calls resolve at once. */
        val worker = Executors.newFixedThreadPool(2, daemonThreads("callguard-screening"))

        /** Fires the deadline on its own thread, so a busy worker cannot delay the answer. */
        val timer = Executors.newSingleThreadScheduledExecutor(daemonThreads("callguard-deadline"))
    }
}

private fun daemonThreads(name: String) = ThreadFactory { task -> Thread(task, name).apply { isDaemon = true } }

/** What the service reads from one platform call, copied out of Call.Details so the work can leave the callback. */
private class CallInfo(
    val cnap: String?,
    val direction: Direction,
    val arrivedAt: Long,
)

/**
 * The number a call is screened and logged under: E.164 when it normalizes, the trimmed text when it does not, and
 * [ScreeningVerdicts.PRIVATE_KEY] for a hidden caller. Such a call is screened like any number that is not a contact.
 */
internal fun screeningNumber(raw: String?): PhoneNumber = PhoneNumber(ScreeningVerdicts.keyFor(raw))

/**
 * The full screening of an incoming call: identity, spam assessment and the decision the rules give. A hidden caller
 * never counts as a repeat caller, since two hidden calls need not come from the same number.
 */
internal fun screenCall(
    graph: AppGraph,
    number: PhoneNumber,
    cnap: String?,
    now: Long,
): Screened {
    val identity = graph.resolutionPolicy.resolve(number, LookupContext(cnap))
    val spam = graph.spamPolicy.assess(number, now)
    val inContacts = graph.isInContacts(number)
    val settings = graph.effectiveSettings()
    val repeatable = settings.repeatCallersRing && number.e164 != ScreeningVerdicts.PRIVATE_KEY
    val ringsAnyway =
        repeatCallRings(repeatable, now, graph.repos.calls.lastIncomingAt(number)) ||
            deliveryWindowRings(settings.deliveryWindowRing, now, graph.settingsStore.lastDeliveryTextAt)
    val effective = applyRingExceptions(settings, ringsAnyway, inContacts, spam.isSpam)
    val decision = graph.screeningPolicy.decide(identity, spam, effective, inContacts)
    return Screened(identity, spam, decision)
}

/** A completed full screening of one number. */
internal class Screened(
    val identity: ResolutionResult,
    val spam: SpamAssessment,
    val decision: ScreeningDecision,
)
