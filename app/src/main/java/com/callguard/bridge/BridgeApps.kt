package com.callguard.bridge

import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import java.security.MessageDigest

/**
 * SHA-256 digests of the certificate that signs WhatsApp and WhatsApp Business, and of its rotated successor
 * (APK signature scheme v3). Both apps are signed by the same key.
 */
private val WHATSAPP_CERTS =
    setOf(
        "3987d043d10aefaf5a8710b3671418fe57e0e19b653c9df82558feb5ffce5d44",
        "fb920d381bee1b2093f27dc8f13d994da629dc91887d0529b35c9a2dc4f4a6c2",
    )

/** The signing certificates of each app the App Bridge reads, by package name. */
val BRIDGE_SIGNING_CERTS: Map<String, Set<String>> =
    mapOf("com.whatsapp" to WHATSAPP_CERTS, "com.whatsapp.w4b" to WHATSAPP_CERTS)

/**
 * True when the installed [pkg] is signed by one of its certificates in [certs]. Any app can be installed under a
 * bridged app's package name where that app is missing, so the name alone proves nothing. False for a package with no
 * entry in [certs], one that is not installed, or one with several signers that are not all trusted.
 */
fun isGenuineBridgeApp(
    pm: PackageManager,
    pkg: String,
    certs: Map<String, Set<String>> = BRIDGE_SIGNING_CERTS,
): Boolean {
    val trusted = certs[pkg].orEmpty()
    val signing = if (trusted.isEmpty()) null else signingInfoOf(pm, pkg)
    // The history ends with the current certificate; a past one counts only through the platform-verified rotation.
    val multiple = signing?.hasMultipleSigners() == true
    val signers =
        when {
            signing == null -> null
            multiple -> signing.apkContentsSigners
            else -> signing.signingCertificateHistory
        }
    val digests = signers.orEmpty().map { sha256Hex(it.toByteArray()) }
    return when {
        digests.isEmpty() -> false
        multiple -> digests.all { it in trusted }
        else -> digests.any { it in trusted }
    }
}

/** The installed package's signing details, or null when it is not installed or not visible. */
private fun signingInfoOf(
    pm: PackageManager,
    pkg: String,
): SigningInfo? =
    runCatching { pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo }
        .getOrNull()

private fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
}
