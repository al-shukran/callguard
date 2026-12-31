package com.callguard.bridge

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inspector.WindowInspector
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.callguard.ui.theme.DayPalette
import com.callguard.ui.theme.NightPalette
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings
import java.time.Duration
import kotlin.math.roundToInt

private const val NUMBER = "+919876501234"
private const val SHOWN_NUMBER = "+91 98765 01234"
private const val SENDER = "+919876504321"
private const val CODE_TEXT = "482915 is your one-time code. Do not share it."
private const val NO_CODE_TEXT = "Your one-time password is in the Nimbus app. Open the app to see it."

/** The words, the closing and the copying of the cards over other apps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xxhdpi")
class OverlayCardTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var opened = 0
    private var closed = 0

    @Before
    fun allowOverlays() = ShadowSettings.setCanDrawOverlays(true)

    @After
    fun removeCards() {
        OverlayCard.closeOtp(SENDER)
        idle(10_000)
    }

    @Test
    fun theCallerCardShowsTheNameAsStoredAndClosesOnATap() {
        showCall("Anita Rao", "Incoming call")

        assertEquals(listOf("AR", "Incoming call", "Anita Rao", SHOWN_NUMBER), texts())
        described("Incoming call from Anita Rao, $SHOWN_NUMBER").performClick()
        idle(500)

        assertEquals(0, cards().size)
    }

    @Test
    fun aSpamCallerWithNoNameReadsUnknownCallerAndLikelySpam() {
        showCall(null, "Silenced call", spam = true)

        assertEquals(listOf("??", "Silenced call", "Unknown Caller", SHOWN_NUMBER, "Likely Spam"), texts())
        described("Incoming call from Unknown Caller, $SHOWN_NUMBER, likely spam")
    }

    @Test
    fun theCallerCardSitsUnderThePhoneAppPopUpAndClosesAfterSixSeconds() {
        showCall("Anita Rao", "Incoming call")
        val params = cards().single().layoutParams as WindowManager.LayoutParams

        assertEquals(statusBarHeight() + dp(200), params.y)
        idle(5_000)
        assertEquals(1, cards().size)
        idle(1_500)
        assertEquals(0, cards().size)
    }

    @Test
    fun closeRemovesTheOtpCardAndReportsIt() {
        showOtp("Nimbus Bank", CODE_TEXT)

        val words = texts()
        assertTrue(words[1].startsWith("SMS · "))
        assertEquals(listOf("CallGuard", "NB", "Nimbus Bank", "482915", CODE_TEXT, "Copy OTP"), words - words[1])
        described("Close").performClick()
        idle(500)

        assertEquals(0, cards().size)
        assertEquals(1, closed)
        assertEquals(0, opened)
    }

    @Test
    fun copyPutsTheCodeOnTheClipboardAndKeepsTheCard() {
        showOtp("Nimbus Bank", CODE_TEXT)
        val label = textView("Copy OTP")

        (label.parent as View).performClick()

        val clip = context.getSystemService(ClipboardManager::class.java).primaryClip!!
        assertEquals("482915", clip.getItemAt(0).text.toString())
        assertEquals("One-time code", clip.description.label.toString())
        assertTrue(clip.description.extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        assertEquals("Copied", label.text.toString())
        idle(1_500)
        assertEquals("Copy OTP", label.text.toString())
        assertEquals(1, cards().size)
        assertEquals(0, closed)
    }

    @Test
    fun aTapOnTheOtpCardOpensTheThreadAndTheCardStays() {
        showOtp("Nimbus Bank", CODE_TEXT)

        described("One-time code from Nimbus Bank").performClick()
        idle(10_000)

        assertEquals(1, opened)
        assertEquals(1, cards().size)
    }

    @Test
    fun aTextWithNoCodeFromANumberShowsTheTextAndNoCopyButton() {
        showOtp("+91 98765 04321", NO_CODE_TEXT)

        val words = texts()
        assertEquals(listOf("CallGuard", "??", "+91 98765 04321", NO_CODE_TEXT), words - words[1])
    }

    @Test
    fun largeTextDropsTheAvatarAndGivesTheNameAThirdLine() {
        RuntimeEnvironment.setFontScale(2f)

        showCall("Anita Rao", "Incoming call")

        assertEquals(listOf("Incoming call", "Anita Rao", SHOWN_NUMBER), texts())
        assertEquals(3, textView("Anita Rao").maxLines)
    }

    @Test
    fun largeTextDropsTheSenderAvatarAndPutsTheTimeUnderTheBrand() {
        RuntimeEnvironment.setFontScale(2f)

        showOtp("Nimbus Bank", CODE_TEXT)

        assertTrue("NB" !in texts())
        val time = views().filterIsInstance<TextView>().single { it.text.startsWith("SMS · ") }
        assertEquals(LinearLayout.VERTICAL, (time.parent as LinearLayout).orientation)
    }

    @Test
    fun theColoursFollowTheDayTokens() {
        showCall("Anita Rao", "Incoming call")

        assertEquals(DayPalette.ink.toArgb(), textView("Anita Rao").currentTextColor)
    }

    @Test
    @Config(qualifiers = "+night")
    fun theColoursFollowTheNightTokens() {
        showCall("Anita Rao", "Incoming call")

        assertEquals(NightPalette.ink.toArgb(), textView("Anita Rao").currentTextColor)
    }

    @Test
    fun closeAndCopyAreAtLeast48DpAndCloseStaysInTheCard() {
        showOtp("Nimbus Bank", CODE_TEXT)
        val root = cards().single()
        root.measure(
            MeasureSpec.makeMeasureSpec(dp(360), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)

        val close = described("Close")
        val copy = textView("Copy OTP").parent as View
        assertTrue(close.width >= dp(48) && close.height >= dp(48))
        assertTrue(copy.width >= dp(48) && copy.height >= dp(48))
        val card = described("One-time code from Nimbus Bank") as ViewGroup
        val bounds = Rect(0, 0, close.width, close.height)
        card.offsetDescendantRectToMyCoords(close, bounds)
        assertEquals(card.width - dp(4), bounds.right)
    }

    private fun showCall(
        name: String?,
        subtitle: String,
        spam: Boolean = false,
    ) {
        OverlayCard.show(context, name, NUMBER, subtitle, spam)
        idle(500)
    }

    private fun showOtp(
        title: String,
        body: String,
    ) {
        OverlayCard.showOtp(context, SENDER, title, body, onOpen = { opened++ }, onClose = { closed++ })
        idle(500)
    }

    private fun idle(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun cards(): List<View> = WindowInspector.getGlobalWindowViews()

    private fun views(): List<View> = cards().flatMap { it.tree() }

    private fun texts(): List<String> = views().filterIsInstance<TextView>().map { it.text.toString() }

    private fun textView(text: String): TextView {
        val all = views().filterIsInstance<TextView>()
        return all.single { it.text.toString() == text }
    }

    private fun described(description: String): View {
        val named = views().filter { it.contentDescription?.toString() == description }
        return named.single()
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt()

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return context.resources.getDimensionPixelSize(id)
    }
}

/** This view and every view inside it. */
internal fun View.tree(): List<View> {
    val group = this as? ViewGroup ?: return listOf(this)
    return listOf(this) + (0 until group.childCount).flatMap { group.getChildAt(it).tree() }
}
