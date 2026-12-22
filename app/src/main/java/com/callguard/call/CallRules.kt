package com.callguard.call

import android.app.NotificationManager
import android.media.AudioManager
import com.callguard.data.Direction

/** What the ringer does for one incoming call. */
data class RingPlan(
    val sound: Boolean,
    val vibrate: Boolean,
) {
    val any: Boolean get() = sound || vibrate
}

/**
 * The ringer output for an incoming call. Screening silence or Do Not Disturb turns off both sound and vibration.
 * Otherwise the ringer mode decides: silent mode does nothing, vibrate mode vibrates only, normal mode rings and vibrates.
 */
fun ringPlan(
    silenced: Boolean,
    dndSuppressed: Boolean,
    ringerMode: Int,
): RingPlan =
    when {
        silenced || dndSuppressed -> RingPlan(sound = false, vibrate = false)
        ringerMode == AudioManager.RINGER_MODE_SILENT -> RingPlan(sound = false, vibrate = false)
        ringerMode == AudioManager.RINGER_MODE_VIBRATE -> RingPlan(sound = false, vibrate = true)
        else -> RingPlan(sound = true, vibrate = true)
    }

/** From this release the platform reports Do Not Disturb per call (EXTRA_IS_SUPPRESSED_BY_DO_NOT_DISTURB). */
internal const val PLATFORM_DND_SIGNAL_SDK = 34

/**
 * Whether Do Not Disturb suppresses one call's ringing. From API 34 the platform's per-call flag decides. Before that,
 * CallGuard applies the filter itself, since it rings in place of the system ringer. ALL rings every call. PRIORITY rings
 * an [emergency] call and a call the priority policy lets through ([priorityAllows], see [priorityPolicyAllowsCall]).
 * ALARMS, NONE and an unknown filter ring an emergency call only.
 */
fun dndSuppresses(
    platformSaysSuppressed: Boolean,
    sdkInt: Int,
    interruptionFilter: Int,
    emergency: Boolean,
    priorityAllows: Boolean,
): Boolean =
    when {
        sdkInt >= PLATFORM_DND_SIGNAL_SDK -> platformSaysSuppressed
        interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL -> false
        emergency -> false
        interruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY -> !priorityAllows
        else -> true
    }

/**
 * A second call from the same number within this long is a repeat caller for Do Not Disturb. It is the platform's
 * default (config_zen_repeat_callers_threshold, 15 minutes).
 */
const val DND_REPEAT_CALLER_WINDOW_MILLIS = 15 * 60_000L

/**
 * Whether the Do Not Disturb priority policy lets a call through, the way the platform reads NotificationManager.Policy:
 * a repeat caller when repeat callers are allowed, and otherwise anyone, a contact or a starred contact, as the call
 * senders setting says, when calls are allowed.
 */
fun priorityPolicyAllowsCall(
    priorityCategories: Int,
    priorityCallSenders: Int,
    contact: Boolean,
    starred: Boolean,
    repeatCaller: Boolean,
): Boolean {
    val repeat = priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS != 0 && repeatCaller
    val calls =
        priorityCategories and NotificationManager.Policy.PRIORITY_CATEGORY_CALLS != 0 &&
            when (priorityCallSenders) {
                NotificationManager.Policy.PRIORITY_SENDERS_ANY -> true
                NotificationManager.Policy.PRIORITY_SENDERS_CONTACTS -> contact
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED -> starred
                else -> false
            }
    return repeat || calls
}

/**
 * The outcome logged for a call CallGuard did not screen. Placed calls are OUTGOING. Incoming calls are ALLOWED when
 * answered and MISSED otherwise; a declined call counts as missed.
 */
fun unscreenedOutcome(
    direction: Direction,
    answered: Boolean,
): String =
    when {
        direction == Direction.OUTGOING -> "OUTGOING"
        answered -> "ALLOWED"
        else -> "MISSED"
    }
