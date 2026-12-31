package com.callguard.call

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.callguard.ui.call.DialScreen
import com.callguard.ui.theme.CallGuardTheme

/**
 * The dialer that the dialer role requires: it answers DIAL, VIEW tel:, CALL tel: and CALL_BUTTON. A CALL that names a
 * number and arrives through [CALL_ALIAS] places the call at once; that manifest entry requires CALL_PHONE of the
 * sender. The other intents open the dialer with the number filled in, and "Add call" during a call opens it empty.
 * Placing a call needs CALL_PHONE, which this activity asks for when it is missing.
 */
class DialActivity : ComponentActivity() {
    private var number by mutableStateOf("")
    private var message by mutableStateOf<String?>(null)
    private var isDefaultDialer by mutableStateOf(false)

    /** The number waiting for the CALL_PHONE answer. */
    private var pendingCall: String? = null

    private val callPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val pending = pendingCall
            pendingCall = null
            if (granted && pending != null) {
                placeCall(pending)
            } else {
                message = "Calls need the phone permission."
            }
        }

    private val roleRequest =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshDefault()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        number = numberFrom(intent)
        setContent {
            CallGuardTheme {
                DialScreen(
                    number = number,
                    isDefaultDialer = isDefaultDialer,
                    message = message,
                    onNumberChange = {
                        number = it
                        message = null
                    },
                    onCall = ::requestCall,
                    onSetDefault = ::requestDefault,
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                )
            }
        }
        if (savedInstanceState == null) callIfAsked(intent)
    }

    /** A launch while this screen is open, such as a CALL with FLAG_ACTIVITY_SINGLE_TOP, gets the same handling. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        numberFrom(intent).takeIf { it.isNotEmpty() }?.let {
            number = it
            message = null
        }
        callIfAsked(intent)
    }

    /** Places the call at once for a CALL through [CALL_ALIAS] that names a number. */
    private fun callIfAsked(intent: Intent) {
        val named = numberFrom(intent)
        if (placesCallAtOnce(intent) && named.isNotBlank()) requestCall(named)
    }

    override fun onResume() {
        super.onResume()
        refreshDefault()
    }

    private fun refreshDefault() {
        isDefaultDialer = Dialer.isDefaultDialer(this)
    }

    /** Places the call when CALL_PHONE is granted, and asks for it first when it is not. */
    private fun requestCall(raw: String) {
        val digits = raw.trim()
        if (digits.isEmpty()) return
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            placeCall(digits)
        } else {
            pendingCall = digits
            callPermission.launch(Manifest.permission.CALL_PHONE)
        }
    }

    /** Hands the call to Telecom and shows it on the in-call screen. Telecom refusing the call keeps this screen open. */
    private fun placeCall(raw: String) {
        if (Dialer.placeCall(this, raw)) {
            InCallActivity.start(this)
            finish()
        } else {
            message = "This number cannot be called."
        }
    }

    private fun requestDefault() {
        Dialer.requestRoleIntent(this)?.let { roleRequest.launch(it) }
    }

    companion object {
        /** The manifest alias that carries the CALL filter. Only a sender that holds CALL_PHONE can start it. */
        const val CALL_ALIAS = "com.callguard.call.CallAlias"

        /**
         * True for a CALL that arrived through [CALL_ALIAS]. A CALL sent to this activity by its own name skips the
         * alias's permission check, so it only fills in the number.
         */
        fun placesCallAtOnce(intent: Intent?): Boolean {
            if (intent?.action != Intent.ACTION_CALL) return false
            return intent.component?.className == CALL_ALIAS
        }

        /** The number an intent names: the decoded scheme-specific part of a tel: URI. Empty for any other intent. */
        fun numberFrom(intent: Intent?): String {
            val data: Uri = intent?.data ?: return ""
            if (!data.scheme.equals("tel", ignoreCase = true)) return ""
            return Uri.decode(data.schemeSpecificPart.orEmpty()).trim()
        }
    }
}
