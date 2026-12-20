package com.callguard.messaging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives MMS push notifications so CallGuard can hold the default SMS role. MMS download is not built, so the
 * message is not fetched. The receiver posts a notice that a picture or group message arrived.
 */
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        MessageNotifier.postUnsupportedMms(context)
    }
}
