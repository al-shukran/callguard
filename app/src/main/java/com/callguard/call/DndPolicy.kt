package com.callguard.call

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import com.callguard.screening.ScreeningVerdicts

/**
 * Before API 34: whether the Do Not Disturb priority policy lets a call from [key] (a ScreeningVerdicts key) through.
 * Reads the policy, the phonebook and the call log, so it runs off the main thread. Reading the policy needs no
 * permission. Without READ_CONTACTS or READ_CALL_LOG, or when a read fails, that part answers no.
 */
internal fun priorityPolicyAllows(
    context: Context,
    key: String,
    now: Long,
): Boolean {
    val policy = context.getSystemService(NotificationManager::class.java)?.notificationPolicy ?: return false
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

/** Whether the call log holds an incoming call from [number] within [DND_REPEAT_CALLER_WINDOW_MILLIS] before [now]. */
private fun calledWithinRepeatWindow(
    context: Context,
    number: String,
    now: Long,
): Boolean =
    runCatching {
        context.contentResolver
            .query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE),
                "${CallLog.Calls.TYPE} != ? AND ${CallLog.Calls.DATE} > ?",
                arrayOf(CallLog.Calls.OUTGOING_TYPE.toString(), (now - DND_REPEAT_CALLER_WINDOW_MILLIS).toString()),
                null,
            )?.use { c ->
                var found = false
                while (!found && c.moveToNext()) {
                    found = c.getLong(1) <= now && ScreeningVerdicts.keyFor(c.getString(0)) == number
                }
                found
            } == true
    }.getOrDefault(false)
