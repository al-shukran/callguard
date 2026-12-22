package com.callguard.call

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import com.callguard.screening.ScreeningVerdicts

/**
 * Before API 34: whether the Do Not Disturb priority policy lets a call from [key] (a ScreeningVerdicts key) through.
 * Reads the policy, the phonebook and the call log, so it runs off the main thread. Reading the policy needs no
 * permission. From API 30 the policy is the one in effect, which includes the settings of an active schedule. API 29
 * has no public way to read that, so it uses the default Do Not Disturb settings. Without READ_CONTACTS or
 * READ_CALL_LOG, or when a read fails, that part answers no.
 */
internal fun priorityPolicyAllows(
    context: Context,
    key: String,
    now: Long,
): Boolean {
    val policy = policyInEffect(context) ?: return false
    val number = key.takeIf { it != ScreeningVerdicts.PRIVATE_KEY }
    val starred = number?.let { starredContact(context, it) }
    return priorityPolicyAllowsCall(
        priorityCategories = policy.priorityCategories,
        priorityCallSenders = policy.priorityCallSenders,
        contact = starred != null,
        starred = starred == true,
        repeatCaller = number != null && calledWithinRepeatWindow(context, number, now),
    )
}

/** The Do Not Disturb policy in effect from API 30. API 29 gives only the default settings. */
private fun policyInEffect(context: Context): NotificationManager.Policy? {
    val manager = context.getSystemService(NotificationManager::class.java)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager?.consolidatedNotificationPolicy
    } else {
        manager?.notificationPolicy
    }
}

/** Null when [number] is not in the phonebook, else whether its contact is starred. */
private fun starredContact(
    context: Context,
    number: String,
): Boolean? =
    runCatching {
        context.contentResolver
            .query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                arrayOf(ContactsContract.PhoneLookup.STARRED),
                null,
                null,
                null,
            )?.use { c -> if (c.moveToFirst()) c.getInt(0) == 1 else null }
    }.getOrNull()

/**
 * Whether the call log holds a call from [number] within [DND_REPEAT_CALLER_WINDOW_MILLIS] before [now] that reached
 * the phone. A blocked call does not count: the platform counts only calls that rang or were shown.
 */
private fun calledWithinRepeatWindow(
    context: Context,
    number: String,
    now: Long,
): Boolean =
    runCatching {
        context.contentResolver
            .query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.TYPE),
                "${CallLog.Calls.TYPE} NOT IN (?, ?) AND ${CallLog.Calls.DATE} > ?",
                (NOT_REPEAT_TYPES.map { it.toString() } + "${now - DND_REPEAT_CALLER_WINDOW_MILLIS}").toTypedArray(),
                null,
            )?.use { c ->
                var found = false
                while (!found && c.moveToNext()) {
                    found = c.getInt(2) !in NOT_REPEAT_TYPES && c.getLong(1) <= now &&
                        ScreeningVerdicts.keyFor(c.getString(0)) == number
                }
                found
            } == true
    }.getOrDefault(false)

/** Call log types that never make a repeat caller: calls placed from the phone, and blocked calls. */
private val NOT_REPEAT_TYPES = setOf(CallLog.Calls.OUTGOING_TYPE, CallLog.Calls.BLOCKED_TYPE)
