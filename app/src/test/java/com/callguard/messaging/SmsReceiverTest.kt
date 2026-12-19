package com.callguard.messaging

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SmsReceiverTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun everyExportedReceiverRequiresAPermission() {
        val receivers =
            app.packageManager
                .getPackageInfo(app.packageName, PackageManager.GET_RECEIVERS)
                .receivers
                .orEmpty()
        val open = receivers.filter { it.exported && it.permission == null }.map { it.name }
        assertEquals(emptyList<String>(), open)
    }

    @Test
    fun smsReceivedBroadcastGivesItsText() {
        val parts = smsParts(withPdu(Intent(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)))
        assertNotNull(parts)
        assertEquals("hi", parts!!.single().body)
    }

    @Test
    fun otherActionsGiveNoText() {
        assertNull(smsParts(withPdu(Intent("com.example.NOT_AN_SMS"))))
        assertNull(smsParts(withPdu(Intent())))
    }

    /** One SMS-DELIVER PDU from +919876501234 with the 7-bit text "hi". */
    private fun withPdu(intent: Intent): Intent {
        val hex = "00040C91198967052143000062219180000000" + "02E834"
        val pdu = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return intent.putExtra("pdus", arrayOf<Any>(pdu)).putExtra("format", "3gpp")
    }
}
