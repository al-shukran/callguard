package com.callguard.screening

import android.content.Context
import android.telephony.TelephonyManager
import com.callguard.CallGuardApp

/**
 * After an outgoing emergency call, every incoming call rings for this long, so the emergency service can call back
 * from any number. It is the platform's default for its own block list
 * (CarrierConfigManager.KEY_DURATION_BLOCKING_DISABLED_AFTER_EMERGENCY_INT, 7200 seconds).
 */
const val EMERGENCY_CALLBACK_WINDOW_MILLIS = 2 * 60 * 60_000L

/**
 * True inside the callback window after [lastEmergencyCallAt], the latest outgoing emergency call. A time up to one
 * window after [now] counts too, since the clock may have been set back after the call: an unsure case rings.
 */
fun inEmergencyCallbackWindow(
    now: Long,
    lastEmergencyCallAt: Long?,
): Boolean =
    lastEmergencyCallAt != null &&
        now - lastEmergencyCallAt in -EMERGENCY_CALLBACK_WINDOW_MILLIS until EMERGENCY_CALLBACK_WINDOW_MILLIS

/**
 * Emergency numbers and emergency callbacks. Such a call is never rejected or silenced, whatever the settings: see
 * [answerFor]. Every check answers true when it cannot tell, so an unsure case rings.
 */
object EmergencyCalls {
    /** Whether [raw] is an emergency number on this phone, by the platform's list for the SIM, network and region. */
    fun isEmergencyNumber(
        context: Context,
        raw: String?,
    ): Boolean {
        val number = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return runCatching { context.getSystemService(TelephonyManager::class.java)?.isEmergencyNumber(number) }
            .getOrNull() ?: true
    }

    /**
     * Whether an incoming call must ring: the caller is an emergency number, the phone is in emergency callback mode
     * ([inCallbackMode], Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE), or an emergency call went out within
     * [EMERGENCY_CALLBACK_WINDOW_MILLIS].
     */
    fun mustRing(
        context: Context,
        raw: String?,
        inCallbackMode: Boolean,
        now: Long,
    ): Boolean =
        inCallbackMode ||
            isEmergencyNumber(context, raw) ||
            runCatching { CallGuardApp.graph(context).settingsStore.lastEmergencyCallAt }
                .map { inEmergencyCallbackWindow(now, it) }
                .getOrDefault(true)

    /**
     * Records an outgoing call to an emergency number, which opens the callback window. [networkEmergency] is
     * Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL.
     */
    fun noteOutgoing(
        context: Context,
        raw: String?,
        networkEmergency: Boolean,
        now: Long,
    ) {
        if (networkEmergency || isEmergencyNumber(context, raw)) {
            CallGuardApp.graph(context).settingsStore.lastEmergencyCallAt = now
        }
    }
}
