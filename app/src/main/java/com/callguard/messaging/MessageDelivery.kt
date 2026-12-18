package com.callguard.messaging

import com.callguard.spam.classify.SmsKind

/** How a text reaches the user: a sound, a silent notification, or nothing in the shade. */
enum class AlertMode { SOUND, SILENT, NONE }

/** NOTIFY sounds, SILENCED posts silently, and quiet or blocked texts stay out of the shade. */
fun alertModeFor(outcome: MessageOutcome): AlertMode =
    when (outcome) {
        MessageOutcome.NOTIFY -> AlertMode.SOUND
        MessageOutcome.SILENCED -> AlertMode.SILENT
        MessageOutcome.QUIET_INBOX, MessageOutcome.BLOCKED -> AlertMode.NONE
    }

/** OTP codes stay in the shade until the user closes them. Other texts can be swiped away. */
fun keepsOpen(kind: SmsKind): Boolean = kind == SmsKind.OTP

/** An OTP text also shows the on-screen card, but only when it would make a sound. */
fun showsOtpCard(
    kind: SmsKind,
    mode: AlertMode,
): Boolean = keepsOpen(kind) && mode == AlertMode.SOUND

/** Which channel the shade notification of a text uses. */
enum class ShadeChannel { SOUND, SILENT, OTP_QUIET }

/**
 * An OTP text whose card is on screen posts to a quiet channel, so Android shows no heads-up popup over the card.
 * Without the card, the text posts as any other text would.
 */
fun shadeChannelFor(
    kind: SmsKind,
    mode: AlertMode,
    overlayShown: Boolean,
): ShadeChannel =
    when {
        showsOtpCard(kind, mode) && overlayShown -> ShadeChannel.OTP_QUIET
        mode == AlertMode.SILENT -> ShadeChannel.SILENT
        else -> ShadeChannel.SOUND
    }

/** Quiet and blocked texts are stored already read, so they never show as unread. */
fun isReadOnArrival(outcome: MessageOutcome): Boolean = outcome == MessageOutcome.QUIET_INBOX || outcome == MessageOutcome.BLOCKED

/** One SMS part as the telephony framework reports it. */
data class SmsPart(
    val address: String,
    val body: String,
    val timestamp: Long,
)

/** One message after its parts are joined. */
data class InboundSms(
    val address: String,
    val body: String,
    val timestamp: Long,
)

/**
 * Joins consecutive parts from the same sender into one message, in arrival order.
 * The first part's timestamp stands for the message.
 */
fun joinParts(parts: List<SmsPart>): List<InboundSms> {
    val out = mutableListOf<InboundSms>()
    for (part in parts) {
        val last = out.lastOrNull()
        if (last != null && last.address == part.address) {
            out[out.lastIndex] = last.copy(body = last.body + part.body)
        } else {
            out += InboundSms(part.address, part.body, part.timestamp)
        }
    }
    return out
}
