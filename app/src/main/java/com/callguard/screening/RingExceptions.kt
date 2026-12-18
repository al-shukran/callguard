package com.callguard.screening

import com.callguard.prefs.Settings

/** A repeat call rings when it comes within this long after the same number's previous incoming call. */
const val REPEAT_CALL_WINDOW_MILLIS = 5 * 60_000L

/** Calls from non-contacts ring for this long after a DELIVERY text arrives. */
const val DELIVERY_WINDOW_MILLIS = 2 * 60 * 60_000L

/** True when the same number's previous incoming call, [previousCallAt], is inside the repeat window before [now]. */
fun repeatCallRings(
    enabled: Boolean,
    now: Long,
    previousCallAt: Long?,
): Boolean = enabled && previousCallAt != null && now - previousCallAt in 0 until REPEAT_CALL_WINDOW_MILLIS

/** True when [now] is inside the delivery window after [lastDeliveryTextAt], the latest DELIVERY text. */
fun deliveryWindowRings(
    enabled: Boolean,
    now: Long,
    lastDeliveryTextAt: Long?,
): Boolean = enabled && lastDeliveryTextAt != null && now - lastDeliveryTextAt in 0 until DELIVERY_WINDOW_MILLIS

/**
 * Settings for one call. A non-contact that is not spam, inside a repeat or delivery window, is not held by
 * contacts only or silence mode. The block list and the spam rules are not changed here.
 */
fun applyRingExceptions(
    settings: Settings,
    ringsAnyway: Boolean,
    inContacts: Boolean,
    isSpam: Boolean,
): Settings {
    if (!ringsAnyway || inContacts || isSpam) return settings
    return settings.copy(contactsOnly = false, silenceMode = false)
}
