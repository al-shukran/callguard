package com.callguard.bridge

import android.app.Notification
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.data.CacheEntry
import com.callguard.identity.APP_ORIGIN_PREFIX
import com.callguard.identity.AppProfileSource
import com.callguard.identity.LookupContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import java.security.MessageDigest

/** The App Bridge trusts an app by its signing certificate, not by its package name (#64). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BridgeSignatureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pm = context.packageManager
    private val graph = CallGuardApp.graph(context)
    private val caller = PhoneNumber("+919876501270")
    private val marker = PhoneNumber("+919876500001")

    @Test
    fun appWithTheBridgedPackageNameAndAnotherCertificateIsNotGenuine() {
        installSigned(context, "com.whatsapp", OTHER_CERT)

        assertFalse(isGenuineBridgeApp(pm, "com.whatsapp"))
    }

    @Test
    fun appSignedByATrustedCertificateIsGenuine() {
        val digest = installSigned(context, "com.whatsapp", TEST_CERT)

        assertTrue(isGenuineBridgeApp(pm, "com.whatsapp", mapOf("com.whatsapp" to setOf(digest))))
    }

    @Test
    fun missingOrUnlistedPackageIsNotGenuine() {
        assertFalse(isGenuineBridgeApp(pm, "com.whatsapp"))
        val digest = installSigned(context, "com.example.chat", TEST_CERT)
        assertFalse(isGenuineBridgeApp(pm, "com.example.chat", mapOf("com.whatsapp" to setOf(digest))))
    }

    @Test
    fun bridgedPackagesHaveTheWhatsAppCertificates() {
        assertEquals(setOf("com.whatsapp", "com.whatsapp.w4b"), BRIDGE_SIGNING_CERTS.keys)
        val whatsApp = "3987d043d10aefaf5a8710b3671418fe57e0e19b653c9df82558feb5ffce5d44"
        assertTrue(BRIDGE_SIGNING_CERTS.values.all { whatsApp in it })
    }

    @Test
    fun listenerIgnoresAnAppThatOnlyHasTheBridgedPackageName() {
        val installed = installSigned(context, "com.whatsapp", OTHER_CERT)
        val listener = Robolectric.buildService(AppBridgeListener::class.java).create().get()
        listener.signingCerts = mapOf("com.whatsapp" to setOf("00".repeat(32)))

        post(listener, "+91 98765 01270 ~SBI Bank")
        // Trust the installed certificate, so the marker is handled; notifications are handled in order.
        listener.signingCerts = mapOf("com.whatsapp" to setOf(installed))
        post(listener, "+91 98765 00001 ~Marker")
        awaitMarker()

        assertNull(graph.repos.cache.get(caller))
    }

    @Test
    fun nameLearnedWhileAnotherAppHeldThePackageNameIsNotShown() {
        val cache = graph.repos.cache
        cache.put(CacheEntry(caller.e164, "SBI Bank", APP_ORIGIN_PREFIX + "com.whatsapp", 1L))

        val impostor = AppProfileSource(cache, graph.settingsStore.settings) { false }
        val genuine = AppProfileSource(cache, graph.settingsStore.settings) { true }

        assertNull(impostor.lookup(caller, LookupContext()))
        assertEquals("SBI Bank", genuine.lookup(caller, LookupContext()))
    }

    @Test
    fun graphDoesNotShowAProfileNameFromAnImpostorWhileTheBridgeIsOn() {
        installSigned(context, "com.whatsapp", OTHER_CERT)
        graph.repos.cache.put(CacheEntry(caller.e164, "SBI Bank", APP_ORIGIN_PREFIX + "com.whatsapp", 1L))

        assertNull(graph.resolve(caller.e164)?.name)
    }

    @Test
    fun packageWithAnUntrustedSecondSignerIsNotGenuine() {
        installSignedByBoth(context, "com.whatsapp", TEST_CERT, OTHER_CERT)

        assertFalse(isGenuineBridgeApp(pm, "com.whatsapp", mapOf("com.whatsapp" to setOf(sha256Hex(TEST_CERT)))))
    }

    @Test
    fun packageWhoseSignersAreAllTrustedIsGenuine() {
        installSignedByBoth(context, "com.whatsapp", TEST_CERT, OTHER_CERT)
        val trusted = setOf(sha256Hex(TEST_CERT), sha256Hex(OTHER_CERT))

        assertTrue(isGenuineBridgeApp(pm, "com.whatsapp", mapOf("com.whatsapp" to trusted)))
    }

    private fun installSignedByBoth(
        context: Context,
        pkg: String,
        first: ByteArray,
        second: ByteArray,
    ) {
        val signing = Shadow.newInstanceOf(SigningInfo::class.java)
        shadowOf(signing).setSignatures(arrayOf(Signature(first), Signature(second)))
        val info =
            PackageInfo().apply {
                packageName = pkg
                signingInfo = signing
            }
        shadowOf(context.packageManager).installPackage(info)
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun awaitMarker() {
        val deadline = System.currentTimeMillis() + 10_000
        while (graph.repos.cache.get(marker) == null) {
            check(System.currentTimeMillis() < deadline) { "the listener did not handle the marker" }
            Thread.sleep(10)
        }
    }

    private var nextId = 0

    private fun post(
        listener: AppBridgeListener,
        title: String,
    ) {
        val notification = Notification()
        notification.extras.putCharSequence(Notification.EXTRA_TITLE, title)
        nextId += 1
        val app = "com.whatsapp"

        @Suppress("DEPRECATION")
        val posted = StatusBarNotification(app, app, nextId, null, 0, 0, 0, notification, Process.myUserHandle(), 1L)
        listener.onNotificationPosted(posted)
    }
}
