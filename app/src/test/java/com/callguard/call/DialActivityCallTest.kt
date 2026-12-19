package com.callguard.call

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telecom.TelecomManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DialActivityCallTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val number = Uri.parse("tel:+919876501234")

    @Before
    fun grantCallPhone() {
        shadowOf(app).grantPermissions(Manifest.permission.CALL_PHONE)
    }

    @Test
    fun everyCallEntryRequiresCallPhone() {
        val entries =
            app.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_CALL, number).setPackage(app.packageName),
                PackageManager.MATCH_ALL,
            )
        assertTrue("no entry answers CALL", entries.isNotEmpty())
        entries.forEach {
            assertEquals(it.activityInfo.name, Manifest.permission.CALL_PHONE, it.activityInfo.permission)
            assertEquals(DialActivity.CALL_ALIAS, it.activityInfo.name)
        }
    }

    @Test
    fun callSentToTheActivityByNameOnlyFillsTheNumber() {
        val intent = Intent(Intent.ACTION_CALL, number).setClass(app, DialActivity::class.java)

        Robolectric.buildActivity(DialActivity::class.java, intent).setup()

        assertEquals(0, outgoingCalls())
    }

    @Test
    fun callThroughTheAliasPlacesTheCall() {
        val alias = ComponentName(app.packageName, "com.callguard.call.CallAlias")
        val intent = Intent(Intent.ACTION_CALL, number).setComponent(alias)

        Robolectric.buildActivity(DialActivity::class.java, intent).setup()

        assertEquals(1, outgoingCalls())
    }

    @Test
    fun callThroughTheAliasToAnOpenDialerPlacesTheCall() {
        val controller = Robolectric.buildActivity(DialActivity::class.java, Intent(Intent.ACTION_CALL_BUTTON)).setup()
        val alias = ComponentName(app.packageName, DialActivity.CALL_ALIAS)

        controller.newIntent(Intent(Intent.ACTION_CALL, number).setComponent(alias))

        assertEquals(1, outgoingCalls())
    }

    @Test
    fun callByNameToAnOpenDialerOnlyFillsTheNumber() {
        val controller = Robolectric.buildActivity(DialActivity::class.java, Intent(Intent.ACTION_CALL_BUTTON)).setup()

        controller.newIntent(Intent(Intent.ACTION_CALL, number).setClass(app, DialActivity::class.java))

        assertEquals(0, outgoingCalls())
    }

    @Test
    fun aliasCallWithNoNumberDoesNotDialTheNumberOnScreen() {
        val dial = Intent(Intent.ACTION_CALL_BUTTON, number)
        val controller = Robolectric.buildActivity(DialActivity::class.java, dial).setup()
        val alias = ComponentName(app.packageName, DialActivity.CALL_ALIAS)

        controller.newIntent(Intent(Intent.ACTION_CALL).setComponent(alias))
        controller.newIntent(Intent(Intent.ACTION_CALL, Uri.parse("tel:")).setComponent(alias))

        assertEquals(0, outgoingCalls())
    }

    private fun outgoingCalls(): Int = shadowOf(app.getSystemService(TelecomManager::class.java)).allOutgoingCalls.size
}
