package com.callguard.bridge

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadow.api.Shadow
import java.security.MessageDigest

/** Installs [pkg] signed by a throwaway certificate made of [certBytes], and returns that certificate's digest. */
internal fun installSigned(
    context: Context,
    pkg: String,
    certBytes: ByteArray,
): String {
    val signing = Shadow.newInstanceOf(SigningInfo::class.java)
    shadowOf(signing).setSignatures(arrayOf(Signature(certBytes)))
    val info =
        PackageInfo().apply {
            packageName = pkg
            signingInfo = signing
        }
    shadowOf(context.packageManager).installPackage(info)
    return MessageDigest.getInstance("SHA-256").digest(certBytes).joinToString("") { "%02x".format(it) }
}

/** Certificate bytes for a test package. Not a real certificate: only its digest is compared. */
internal val TEST_CERT = byteArrayOf(0x30, 0x01, 0x02, 0x03)
internal val OTHER_CERT = byteArrayOf(0x30, 0x09, 0x08, 0x07)
