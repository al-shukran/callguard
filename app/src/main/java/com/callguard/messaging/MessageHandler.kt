package com.callguard.messaging

import android.content.Context
import android.content.Intent
import com.callguard.CallGuardApp
import com.callguard.MainActivity
import com.callguard.bridge.OverlayCard
import com.callguard.core.PhoneNumber
import com.callguard.core.PhoneNumbers
import com.callguard.data.MessageLogEntry
import com.callguard.spam.classify.SmsKind

/** Decides what happens to a received text, then records it. */
object MessageHandler {
    /**
     * Default-SMS-app path. The text is stored in the SMS provider so nothing is lost, logged, and
     * notified according to its outcome.
     */
    fun handle(
        context: Context,
        sender: String,
        body: String,
        timestamp: Long,
    ) {
        val decision = decide(context, sender, body, timestamp)
        if (isDefaultSmsApp(context)) {
            SmsProvider.insertInbox(context, sender.trim(), body, timestamp, isReadOnArrival(decision.outcome))
        }
        record(context, decision, body, timestamp)
        val mode = alertModeFor(decision.outcome)
        val cardShown = OverlayCard.canShow(context)
        MessageNotifier.post(
            context,
            decision.number,
            decision.name,
            body,
            mode,
            keepOpen = keepsOpen(decision.kind),
            channel = shadeChannelFor(decision.kind, mode, overlayShown = cardShown),
        )
        if (showsOtpCard(decision.kind, mode) && cardShown) showOtpCard(context, decision, body)
    }

    private fun openThread(
        context: Context,
        e164: String,
    ) {
        context.startActivity(MainActivity.threadIntent(context, e164).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** The on-screen OTP card. Tapping it opens the thread; Close removes the card and the shade notification. */
    private fun showOtpCard(
        context: Context,
        decision: Decision,
        body: String,
    ) {
        val number = decision.number
        OverlayCard.showOtp(
            context,
            number = number.e164,
            title = decision.name ?: PhoneNumbers.format(number),
            body = body,
            onOpen = { openThread(context, number.e164) },
            onClose = { MessageNotifier.cancel(context, number) },
        )
    }

    /**
     * Fallback path, used while another app is the default SMS app. The system stores and alerts for those
     * texts, so this only logs them.
     */
    fun logOnly(
        context: Context,
        sender: String,
        body: String,
        timestamp: Long,
    ) {
        record(context, decide(context, sender, body, timestamp), body, timestamp)
    }

    private class Decision(
        val number: PhoneNumber,
        val name: String?,
        val outcome: MessageOutcome,
        val kind: SmsKind,
    )

    /** Classifies the text and applies the filter policy. The SMS receivers call this from a background thread. */
    private fun decide(
        context: Context,
        sender: String,
        body: String,
        timestamp: Long,
    ): Decision {
        val graph = CallGuardApp.graph(context)
        val number = addressToNumber(sender)
        val identity = graph.resolutionPolicy.resolve(number)
        val spam = graph.spamPolicy.assess(number, timestamp)
        val verdict = graph.smsClassifier.classify(sender, body)
        val outcome =
            graph.messageFilterPolicy.decide(
                identity = identity,
                spam = spam,
                verdict = verdict,
                settings = graph.effectiveSettings(),
                inContacts = graph.isInContacts(number),
            )
        return Decision(number, identity.name, outcome, verdict.kind)
    }

    private fun record(
        context: Context,
        decision: Decision,
        body: String,
        timestamp: Long,
    ) {
        val graph = CallGuardApp.graph(context)
        if (decision.kind == SmsKind.DELIVERY) graph.settingsStore.recordDeliveryText(timestamp)
        graph.repos.messages.add(
            MessageLogEntry(
                number = decision.number.e164,
                name = decision.name,
                body = body,
                outcome = decision.outcome,
                timestamp = timestamp,
            ),
        )
    }
}
