package com.callguard.screening

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.callguard.R
import com.callguard.bridge.OverlayCard
import com.callguard.core.PhoneNumber
import com.callguard.identity.Confidence
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.identity.confidence
import com.callguard.spam.SpamAssessment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSettings
import java.io.File

// No-break spaces (U+00A0), so that a line of the notification never splits the number.
private val SHOWN = "+91 98765 01234".replace(' ', Char(0xA0))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallerIdCardTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val n = PhoneNumber("+919876501234")
    private val clean = SpamAssessment(n, 0, false, "no spam signals")
    private val likelySpam = SpamAssessment(n, 90, true, "bundled spam list")
    private val unknown = ResolutionResult(n, null, SourceKind.NONE, Confidence.NONE)

    @Test
    fun knownCallerShowsNameAndNumberSourceAndConfidence() {
        val identity = ResolutionResult(n, "Ravi Kumar", SourceKind.CNAP, Confidence.HIGH)
        val card = callerCardText(identity, clean)
        assertEquals("Ravi Kumar", card.title)
        assertEquals("$SHOWN · CNAP · High", card.text)
    }

    @Test
    fun savedContactHasNoConfidence() {
        val identity = ResolutionResult(n, "Anita Rao", SourceKind.LOCAL_CONTACT, Confidence.HIGH)
        assertEquals("$SHOWN · Saved contact", callerCardText(identity, clean).text)
    }

    @Test
    fun theOtherSourcesAndConfidencesAreInSentenceCase() {
        val words =
            SourceKind.entries
                .filter { it != SourceKind.NONE && it != SourceKind.LOCAL_CONTACT }
                .map { callerCardText(ResolutionResult(n, "Ravi Kumar", it, it.confidence), clean).text }

        assertEquals(
            listOf(
                "$SHOWN · CNAP · High",
                "$SHOWN · Google · High",
                "$SHOWN · Operator · Medium",
                "$SHOWN · App · Medium",
                "$SHOWN · Cache · Low",
                "$SHOWN · Bundled · Medium",
                "$SHOWN · Online · Low",
            ).sorted(),
            words.sorted(),
        )
    }

    @Test
    fun unknownCallerIsTitledUnknownAndHasNoConfidence() {
        val card = callerCardText(unknown, clean)
        assertEquals("Unknown Caller", card.title)
        assertEquals("$SHOWN · No name found", card.text)
    }

    @Test
    fun likelySpamComesFirstWithTheScore() {
        assertEquals("Likely Spam · 90 · $SHOWN · No name found", callerCardText(unknown, likelySpam).text)
    }

    @Test
    fun theCallerIdNoticeHasTheIconTheAccentAndTheWholeLineWhenOpen() {
        CallerIdNotifier(context).showCard(n, unknown, clean, ScreeningDecision.ALLOW)

        val notice = posted()
        assertEquals("caller_id", notice.channelId)
        assertNotice(notice, R.drawable.ic_stat_callguard, "Unknown Caller", "$SHOWN · No name found")
    }

    @Test
    fun theBlockedNoticesKeepTheirWords() {
        val notifier = CallerIdNotifier(context)

        notifier.showBlocked(n, "Quick Loans Desk")
        assertBlocked("Blocked Quick Loans Desk", "Call rejected · $SHOWN")
        notifier.showBlocked(n, null)
        assertBlocked("Blocked $SHOWN", "Call rejected")
        notifier.showBlocked(PhoneNumber(ScreeningVerdicts.PRIVATE_KEY), null)
        assertBlocked("Blocked private number", "Call rejected")
    }

    @Test
    fun theStandInForTheCardReadsInSentenceCase() {
        ShadowSettings.setCanDrawOverlays(false)

        OverlayCard.show(context, "Quick Loans Desk", n.e164, "WhatsApp call", spam = true)

        val notice = posted()
        assertEquals("caller_id", notice.channelId)
        val text = "Likely Spam · WhatsApp call · $SHOWN"
        assertNotice(notice, R.drawable.ic_stat_callguard, "Quick Loans Desk", text)
    }

    // Android's path parser is stricter than SVG's. A notice whose small icon it cannot read is never shown.
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun everyVectorDrawableLoadsWithAndroidsPathParser() {
        val names =
            File("src/main/res")
                .walkTopDown()
                .filter { it.extension == "xml" && "<vector" in it.readText() }
                .map { it.nameWithoutExtension }
                .toList()
        assertTrue("ic_stat_block" in names)

        val broken =
            names.filter { name ->
                val id = context.resources.getIdentifier(name, "drawable", context.packageName)
                runCatching { context.getDrawable(id) }.isFailure
            }

        assertEquals(emptyList<String>(), broken)
    }

    private fun posted(): Notification = shadowOf(manager).allNotifications.single()

    private fun assertBlocked(
        title: String,
        text: String,
    ) {
        val notice = posted()
        assertEquals("blocked", notice.channelId)
        assertEquals(NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel("blocked").importance)
        assertNotice(notice, R.drawable.ic_stat_block, title, text)
        manager.cancelAll()
    }

    private fun assertNotice(
        notice: Notification,
        icon: Int,
        title: String,
        text: String,
    ) {
        assertEquals(title, notice.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(text, notice.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        assertEquals(text, notice.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString())
        assertEquals(icon, notice.smallIcon.resId)
        assertEquals(0xFF2B2530.toInt(), notice.color)
    }
}
