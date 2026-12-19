package com.callguard

import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.callguard.core.PhoneNumber
import com.callguard.identity.Confidence
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.screening.CallerIdNotifier
import com.callguard.screening.EXTRA_INCOMING_NUMBER
import com.callguard.screening.ScreeningDecision
import com.callguard.spam.SpamAssessment
import com.callguard.ui.incomingRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The incoming-call screen opens only from CallGuard's own caller ID card (#42). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MainActivityRequestTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val number = "+919876501234"

    @Test
    fun incomingNumberSentToTheActivityByAnotherAppIsIgnored() {
        val intent = Intent().setClassName(app, MainActivity::class.java.name).putExtra(EXTRA_INCOMING_NUMBER, number)

        assertNull(MainActivity.requestFrom(intent))
    }

    @Test
    fun incomingNumberThroughTheAliasOpensTheIncomingScreen() {
        val intent = Intent().setClassName(app, MainActivity.INCOMING_ALIAS).putExtra(EXTRA_INCOMING_NUMBER, number)

        assertEquals(incomingRoute(number), MainActivity.requestFrom(intent)?.route)
    }

    @Test
    fun incomingAliasIsNotExported() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity.INCOMING_ALIAS), 0)

        assertFalse(info.exported)
    }

    @Test
    fun callerIdCardOpensTheIncomingScreenThroughTheAlias() {
        val caller = PhoneNumber(number)
        val identity = ResolutionResult(caller, "Asha Verma", SourceKind.LOCAL_CONTACT, Confidence.HIGH)
        val spam = SpamAssessment(caller, 0, false, "no spam signals")

        CallerIdNotifier(app).showCard(caller, identity, spam, ScreeningDecision.ALLOW)

        val manager = app.getSystemService(NotificationManager::class.java)
        val card = shadowOf(manager).allNotifications.single()
        val opened = shadowOf(card.contentIntent).savedIntent
        assertEquals(MainActivity.INCOMING_ALIAS, opened.component?.className)
        assertEquals(incomingRoute(number), MainActivity.requestFrom(opened)?.route)
    }
}
