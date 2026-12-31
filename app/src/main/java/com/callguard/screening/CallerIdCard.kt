package com.callguard.screening

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.callguard.MainActivity
import com.callguard.R
import com.callguard.bridge.OverlayCard
import com.callguard.core.PhoneNumber
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.spam.SpamAssessment
import com.callguard.ui.displayNumber
import com.callguard.ui.screenLabel

/** Channel for the caller ID card. Heads-up but silent: the ringtone already announces the call. */
const val CHANNEL_CALLER_ID = "caller_id"

/** Channel for the caller ID card while it is on screen. Low importance: no heads-up popup covers the card. */
const val CHANNEL_CALLER_ID_QUIET = "caller_id_quiet"

/** Channel for notices about rejected calls. Low importance: no sound and no pop-up. */
const val CHANNEL_BLOCKED = "blocked"

/** The name of a caller with no name. */
const val UNKNOWN_CALLER = "Unknown Caller"

/** Intent extra holding the E.164 number whose incoming-call screen MainActivity should open. */
const val EXTRA_INCOMING_NUMBER = "incoming_number"

/** The system removes the card after this long if nobody acts on it. */
private const val CARD_TIMEOUT_MILLIS = 30_000L

/** Title and text of the caller ID card. */
data class CardText(
    val title: String,
    val text: String,
)

private val NO_BREAK_SPACE = Char(0xA0)

/** A number as a notification shows it. A formatted number gets no-break spaces, so that a line never splits it. */
fun notificationNumber(e164: String): String {
    val shown = displayNumber(e164)
    return if (shown == e164) shown else shown.replace(' ', NO_BREAK_SPACE)
}

/**
 * Card wording. The title is the name, or [UNKNOWN_CALLER]. The text is the formatted number, the source and the
 * confidence. Likely spam comes first, with its score.
 */
fun callerCardText(
    identity: ResolutionResult,
    spam: SpamAssessment,
): CardText {
    val parts =
        listOfNotNull(
            if (spam.isSpam) "Likely Spam · ${spam.score}" else null,
            notificationNumber(identity.number.e164),
            sourceWords(identity),
        )
    return CardText(title = identity.name ?: UNKNOWN_CALLER, text = parts.joinToString(" · "))
}

/** The source of the name and how sure it is. A saved contact and no match stand alone. */
private fun sourceWords(identity: ResolutionResult): String =
    when (identity.source) {
        SourceKind.LOCAL_CONTACT -> "Saved contact"
        SourceKind.NONE -> "No name found"
        else -> "${identity.source.screenLabel()} · ${identity.confidence.screenLabel()}"
    }

/**
 * Posts the caller ID card for answered calls and a notice for rejected ones. Nothing is posted while notifications are off
 * for the app. All channels are created before a post, which is harmless when they already exist.
 */
class CallerIdNotifier(
    private val context: Context,
) {
    fun showCard(
        number: PhoneNumber,
        identity: ResolutionResult,
        spam: SpamAssessment,
        decision: ScreeningDecision,
    ) {
        val text = callerCardText(identity, spam)
        val overlay = OverlayCard.canShow(context)
        // With the card on screen, a heads-up popup would cover it. The notification stays in the shade.
        val channel = if (overlay && !isKeyguardLocked()) CHANNEL_CALLER_ID_QUIET else CHANNEL_CALLER_ID
        val open =
            PendingIntent.getActivity(
                context,
                cardId(number),
                Intent()
                    .setClassName(context, MainActivity.INCOMING_ALIAS)
                    .putExtra(EXTRA_INCOMING_NUMBER, number.e164)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val card =
            Notification
                .Builder(context, channel)
                .setSmallIcon(R.drawable.ic_stat_callguard)
                .setColor(context.getColor(R.color.notification_accent))
                .setContentTitle(text.title)
                .setContentText(text.text)
                .setStyle(Notification.BigTextStyle().bigText(text.text))
                .setAutoCancel(true)
                .setTimeoutAfter(CARD_TIMEOUT_MILLIS)
                .setContentIntent(open)
                .build()
        post(cardId(number), card)
        // The overlay needs "display over other apps". Without it, OverlayCard would post a second notification instead.
        if (overlay) {
            OverlayCard.show(
                context,
                name = identity.name,
                number = number.e164,
                subtitle = if (decision == ScreeningDecision.SILENCE) "Silenced call" else "Incoming call",
                spam = spam.isSpam,
            )
        }
    }

    fun showBlocked(
        number: PhoneNumber,
        name: String?,
    ) {
        val open =
            PendingIntent.getActivity(
                context,
                blockedId(number),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        val shown = notificationNumber(number.e164)
        val caller = name ?: if (number.e164 == ScreeningVerdicts.PRIVATE_KEY) "private number" else shown
        val details = if (name != null) "Call rejected · $shown" else "Call rejected"
        val notice =
            Notification
                .Builder(context, CHANNEL_BLOCKED)
                .setSmallIcon(R.drawable.ic_stat_block)
                .setColor(context.getColor(R.color.notification_accent))
                .setContentTitle("Blocked $caller")
                .setContentText(details)
                .setStyle(Notification.BigTextStyle().bigText(details))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
        post(blockedId(number), notice)
    }

    private fun post(
        id: Int,
        notification: Notification,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(manager)
        if (manager.areNotificationsEnabled()) manager.notify(id, notification)
    }

    private fun ensureChannels(manager: NotificationManager) {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_CALLER_ID, "Caller ID", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Caller name card for incoming calls"
                setSound(null, null)
                enableVibration(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_CALLER_ID_QUIET, "Caller card", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Caller name card while it is on screen. No heads-up popup covers it."
                setSound(null, null)
                enableVibration(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BLOCKED, "Blocked calls", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Calls CallGuard rejected"
            },
        )
    }

    /** True while the lock screen is up. When the state is unknown, the card keeps its heads-up popup. */
    private fun isKeyguardLocked(): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return true
        return keyguard.isKeyguardLocked
    }

    private fun cardId(number: PhoneNumber): Int = "card:${number.e164}".hashCode()

    private fun blockedId(number: PhoneNumber): Int = "blocked:${number.e164}".hashCode()
}
