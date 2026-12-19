package com.callguard.messaging

import android.content.Intent
import android.provider.Telephony

/** The only actions whose broadcasts carry texts from the system. */
private val SMS_ACTIONS = setOf(Telephony.Sms.Intents.SMS_DELIVER_ACTION, Telephony.Sms.Intents.SMS_RECEIVED_ACTION)

/**
 * The SMS parts an SMS_DELIVER or SMS_RECEIVED broadcast carries, or null when the intent has none. Null also for any
 * other action, so an intent that only names a receiver cannot hand it texts.
 */
fun smsParts(intent: Intent): List<SmsPart>? {
    if (intent.action !in SMS_ACTIONS) return null
    return Telephony.Sms.Intents.getMessagesFromIntent(intent)?.map { sms ->
        SmsPart(
            address = sms.originatingAddress.orEmpty(),
            body = sms.messageBody.orEmpty(),
            timestamp = sms.timestampMillis,
        )
    }
}
