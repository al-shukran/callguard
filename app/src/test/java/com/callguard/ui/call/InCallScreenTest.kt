package com.callguard.ui.call

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.callguard.call.AudioRoute
import com.callguard.call.CallPhase
import com.callguard.call.CallState
import com.callguard.data.Direction
import com.callguard.identity.Confidence
import com.callguard.identity.SourceKind
import com.callguard.ui.theme.CallGuardTheme
import com.callguard.ui.theme.CgPalette
import com.callguard.ui.theme.DayPalette
import com.callguard.ui.theme.NightPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.roundToInt

private const val NAME = "Priya Sharma"
private const val LONG_NAME = "Venkataraman Subramanian Iyengar"
private const val NUMBER = "+91 98765 00011"
private const val LONGEST_NAME = "Venkatanarasimha Raghunathan Iyer Krishnamurthy"

/** A phone in landscape. */
private const val SHORT = "w740dp-h360dp-xhdpi"
private val KEYS = "123456789*0#".map { it.toString() }

/**
 * The ringing and in-call screens of design/approved/2026-12-22-clear-air/spec.md, on a 360 x 740 dp screen. Text is
 * laid out with real fonts, so that a cut name or label shows. The SDK is pinned to 35 for the reason in
 * HomeScreenTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InCallScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val done = mutableListOf<String>()
    private var calls by mutableStateOf(emptyList<CallState>())
    private var back: OnBackPressedDispatcher? = null
    private lateinit var view: View

    private val actions =
        object : InCallActions {
            override fun answer(id: Long) {
                done += "answer $id"
            }

            override fun decline(id: Long) {
                done += "decline $id"
            }

            override fun hangUp(id: Long) {
                done += "hangUp $id"
            }

            override fun hold(
                id: Long,
                hold: Boolean,
            ) {
                done += "hold $id $hold"
            }

            override fun setMuted(muted: Boolean) {
                done += "setMuted $muted"
            }

            override fun setSpeaker(on: Boolean) {
                done += "setSpeaker $on"
            }

            override fun playDtmf(
                id: Long,
                digit: Char,
            ) {
                done += "play $id $digit"
            }

            override fun stopDtmf(id: Long) {
                done += "stop $id"
            }

            override fun addCall() {
                done += "addCall"
            }
        }

    @Test
    fun answerAnswersTheRingingCall() {
        show(ringing())

        compose.onNodeWithContentDescription("Answer").assertTouchable().performClick()

        assertEquals(listOf("answer 7"), done)
    }

    @Test
    fun declineDeclinesTheRingingCall() {
        show(ringing())

        compose.onNodeWithText("Decline").assertTouchable().performClick()

        assertEquals(listOf("decline 7"), done)
    }

    @Test
    fun endCallHangsUp() {
        show(active())

        compose.onNodeWithText("End call").assertTouchable().performClick()

        assertEquals(listOf("hangUp 7"), done)
    }

    @Test
    fun ringingShowsSourceNameNumberOneTagAndNoOtherAction() {
        show(ringing())

        assertShown("SAVED CONTACT", "Priya\nSharma", NUMBER, "is calling…", "Answer", "Decline")
        assertAbsent("Block", "Silence", "Allow", "End call")
    }

    @Test
    fun spamWinsOverSilencedOnTheOneTag() {
        show(ringing().copy(spam = true, spamScore = 87, silenced = true))

        assertShown("Likely Spam · 87")
        assertAbsent("Silenced · is calling…", "is calling…")

        calls = listOf(ringing().copy(silenced = true))

        assertShown("Silenced · is calling…")
        assertAbsent("Likely Spam · 87", "is calling…")
    }

    @Test
    fun ringingNamesTheSourceTheUnknownAndTheHiddenCaller() {
        show(ringing().copy(source = SourceKind.CNAP, confidence = Confidence.MEDIUM))
        assertShown("CNAP · MEDIUM")

        calls = listOf(ringing().copy(name = null, source = SourceKind.NONE))
        assertShown("NO NAME FOUND", "Unknown\nCaller", NUMBER)

        calls = listOf(hidden(CallPhase.RINGING))
        assertShown("HIDDEN NUMBER", "Private\nNumber", "is calling…")
        assertAbsent(NUMBER, "PRIVATE NUMBER")
    }

    @Test
    fun aLongNameTakesThreeLinesAndIsNotCut() {
        show(ringing().copy(name = LONG_NAME))

        val layout = layoutOf(LONG_NAME.replaceFirst(" ", "\n"))

        assertEquals(3, layout.lineCount)
        assertFalse(layout.isCut())
    }

    @Test
    fun aNameTooLongForThreeLinesGetsSmallerAndIsStillNotCut() {
        val name = List(4) { LONG_NAME }.joinToString(" ")
        show(ringing().copy(name = name))

        val layout = layoutOf(name.replaceFirst(" ", "\n"))

        assertEquals(24f, layout.layoutInput.style.fontSize.value)
        assertFalse(layout.isCut())
        compose.onNodeWithText("Decline").assertIsDisplayed()
        compose.onNodeWithContentDescription("Answer").assertIsDisplayed()
    }

    @Test
    fun inCallShowsItsFourControlsAndAddCallHoldAndVideoOnlyUnderMore() {
        show(active())

        assertShown("Mute", "Keypad", "Speaker", "More", "End call", "On call", NAME, NUMBER, "Saved contact")
        assertAbsent("Add call", "Hold", "Resume", "Video")
        listOf("Mute", "Keypad", "Speaker", "More").forEach { compose.onNodeWithText(it).assertTouchable() }

        compose.onNodeWithText("More").performClick()

        assertShown("Add call", "Hold", "Video")
        listOf("Add call", "Hold", "Video").forEach { compose.onNodeWithText(it).assertTouchable() }
        compose.onNodeWithText("Video").assertIsNotEnabled()
    }

    @Test
    fun muteAndSpeakerSwitchBothWays() {
        show(active())
        compose.onNodeWithText("Mute").performClick()
        compose.onNodeWithText("Speaker").performClick()

        calls = listOf(active().copy(muted = true, route = AudioRoute.SPEAKER))
        compose.onNodeWithText("Unmute").performClick()
        compose.onNodeWithText("Speaker").performClick()

        assertEquals(listOf("setMuted true", "setSpeaker true", "setMuted false", "setSpeaker false"), done)
    }

    @Test
    fun moreAddsACallHoldsAndResumes() {
        show(active())
        pickUnderMore("Add call")
        pickUnderMore("Hold")

        calls = listOf(active().copy(phase = CallPhase.HOLDING))
        assertShown("On hold")
        pickUnderMore("Resume")

        assertEquals(listOf("addCall", "hold 7 true", "hold 7 false"), done)
        assertAbsent("Add call", "Video")
    }

    @Test
    fun holdIsDisabledForACallThatCannotBeHeld() {
        show(active().copy(canHold = false))

        compose.onNodeWithText("More").performClick()

        compose.onNodeWithText("Hold").assertIsNotEnabled()
    }

    @Test
    fun backClosesTheMoreSheet() {
        show(active())
        compose.onNodeWithText("More").performClick()
        assertShown("Add call")

        compose.runOnUiThread { back!!.onBackPressed() }

        assertAbsent("Add call")
        assertEquals(emptyList<String>(), done)
    }

    @Test
    fun theStatusWordFollowsThePhase() {
        show(active().copy(connectTime = null))
        assertShown("Connected")

        val words =
            mapOf(
                CallPhase.DIALING to "Calling…",
                CallPhase.HOLDING to "On hold",
                CallPhase.DISCONNECTED to "Ended",
            )
        for ((phase, word) in words) {
            calls = listOf(active().copy(phase = phase))
            assertShown(word)
            assertAbsent("On call")
        }
    }

    @Test
    fun aCallerWhoIsNotSavedShowsSourceAndConfidence() {
        show(active().copy(source = SourceKind.GOOGLE_CONTACTS, confidence = Confidence.MEDIUM))
        assertShown("Google · Medium")
        assertAbsent("Saved contact")

        calls = listOf(active().copy(name = null, source = SourceKind.NONE))
        assertShown("??", NUMBER, "No name found")

        calls = listOf(hidden(CallPhase.ACTIVE))
        assertShown("Private number", "Hidden number")
        assertAbsent(NUMBER, "PRIVATE NUMBER")
    }

    @Test
    fun theKeypadShowsTheTypedDigitsAndSendsTheirTones() {
        show(active())
        compose.onNodeWithText("Keypad").performClick()

        compose.onNodeWithText("4").performClick()
        compose.onNodeWithText("8").performClick()

        assertShown("48", NAME, "On call", "Saved contact", "End call")
        assertEquals(listOf("play 7 4", "stop 7", "play 7 8", "stop 7"), done)

        compose.onNodeWithText("Hide keypad").assertTouchable().performClick()
        assertShown("Mute")
    }

    @Test
    fun theKeysAndTheTypedDigitsBelongToTheCallOnScreen() {
        show(active())
        compose.onNodeWithText("Keypad").performClick()
        compose.onNodeWithText("4").performClick()

        compose.onAllNodesWithText("4").assertCountEquals(2)

        calls = listOf(active().copy(id = 8))
        compose.onAllNodesWithText("4").assertCountEquals(1)
        compose.onNodeWithText("8").performClick()

        assertEquals(listOf("play 7 4", "stop 7", "play 8 8", "stop 8"), done)
    }

    @Test
    fun atTwiceTheFontSizeRingingCutsNothingAndKeepsBothButtons() {
        show(ringing().copy(name = LONG_NAME, silenced = true), fontScale = 2f)

        assertNothingIsCut()
        assertOnScreen(compose.onNodeWithContentDescription("Answer"))
        assertOnScreen(compose.onNodeWithText("Decline"))
    }

    @Test
    fun atTwiceTheFontSizeANameIsNotSplitInsideAWord() {
        show(ringing().copy(name = "Balasubramaniam Iyengar"), fontScale = 2f)

        assertEquals(2, layoutOf("Balasubramaniam\nIyengar").lineCount)
    }

    @Test
    fun atTwiceTheFontSizeEndCallAndTheControlsStillShow() {
        show(active().copy(name = LONG_NAME), fontScale = 2f)

        assertNothingIsCut()
        listOf("Mute", "Keypad", "Speaker", "More", "End call").forEach { assertOnScreen(compose.onNodeWithText(it)) }

        compose.onNodeWithText("Keypad").performClick()

        assertNothingIsCut()
        listOf("*", "0", "#", "Hide keypad", "End call").forEach { assertOnScreen(compose.onNodeWithText(it)) }
    }

    @Test
    fun theSpamWashAndTheRingsUseTheDayTokens() = assertWashAndRings(DayPalette)

    @Test
    @Config(qualifiers = "+night")
    fun theSpamWashAndTheRingsUseTheNightTokens() = assertWashAndRings(NightPalette)

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenRingingShowsEveryCallerInFullAndBothButtonsSideBySide() {
        show(ringing())

        assertRingingFits()
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenAConnectedCallHasNoAvatarAndShowsInFull() {
        show(active())

        assertConnectedFits()
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenTheOpenKeypadShowsEveryKeyAndBothButtons() {
        show(active())

        assertKeypadFits()
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenAtTwiceTheFontSizeTheCallButtonsStillShow() {
        show(ringing().copy(name = LONGEST_NAME), fontScale = 2f)
        assertSideBySide()
        assertNothingIsCut()

        calls = listOf(active().copy(name = LONGEST_NAME))
        assertInFull(compose.onNodeWithText("End call"))
        assertNothingIsCut()

        compose.onNodeWithText("Keypad").performClick()
        assertInFull(compose.onNodeWithText("End call"))
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-night-xhdpi")
    fun onAShortScreenAtNightTheThreeCallScreensFit() = assertCallScreensFit()

    /** The height that a status bar and a navigation bar of 24 dp each leave of a 360 dp window. */
    @Test
    @Config(qualifiers = "w740dp-h312dp-xhdpi")
    fun theCallScreensFitTheHeightInsideTheSystemBars() = assertCallScreensFit()

    /** Half of a split screen. */
    @Test
    @Config(qualifiers = "w360dp-h360dp-xhdpi")
    fun onAShortNarrowScreenEveryCallButtonStillShows() {
        show(ringing())
        assertSideBySide()

        calls = listOf(active())
        listOf("Mute", "Keypad", "Speaker", "More").forEach { assertInFull(compose.onNodeWithText(it)) }
        assertInFull(compose.onNodeWithText("End call"))

        compose.onNodeWithText("Keypad").performClick()
        assertKeysAndButtonsInFull()
    }

    @Test
    @Config(qualifiers = "w360dp-h360dp-xhdpi")
    fun onAShortNarrowScreenAtTwiceTheFontSizeHideKeypadSplitsNoWord() {
        show(active(), fontScale = 2f)

        compose.onNodeWithText("Keypad").performClick()

        val layout = layoutOf(compose.onNodeWithText("Hide keypad", useUnmergedTree = true).fetchSemanticsNode())
        val text = layout.layoutInput.text
        assertTrue((1 until layout.lineCount).all { text[layout.getLineStart(it) - 1] == ' ' })
        assertInFull(compose.onNodeWithText("End call"), atLeast = 64.dp)
    }

    private fun assertCallScreensFit() {
        show(ringing())
        assertRingingFits()

        calls = listOf(active())
        assertConnectedFits()
        assertKeypadFits()
    }

    private fun assertRingingFits() {
        val unknown = ringing().copy(name = null, source = SourceKind.NONE)
        val spam = ringing().copy(spam = true, spamScore = 87)
        val cases =
            listOf(
                ringing() to listOf("SAVED CONTACT", "Priya\nSharma", NUMBER, "is calling…"),
                unknown to listOf("NO NAME FOUND", "Unknown\nCaller", NUMBER, "is calling…"),
                spam to listOf("SAVED CONTACT", "Priya\nSharma", NUMBER, "Likely Spam · 87"),
                ringing().copy(name = LONGEST_NAME) to
                    listOf("SAVED CONTACT", LONGEST_NAME.replaceFirst(" ", "\n"), NUMBER, "is calling…"),
                hidden(CallPhase.RINGING) to listOf("HIDDEN NUMBER", "Private\nNumber", "is calling…"),
            )
        for ((call, texts) in cases) {
            calls = listOf(call)

            texts.forEach { assertInFull(compose.onNodeWithText(it), atLeast = 0.dp) }
            assertSideBySide()
            assertNothingIsCut()
        }

        calls = listOf(ringing())
        assertNoRings()
    }

    private fun assertConnectedFits() {
        assertAbsent("PS")
        listOf(NAME, NUMBER, "Saved contact", "On call").forEach {
            assertInFull(compose.onNodeWithText(it), atLeast = 0.dp)
        }
        assertInFull(compose.onNode(isATimer()), atLeast = 0.dp)
        listOf("Mute", "Keypad", "Speaker", "More", "End call").forEach { assertInFull(compose.onNodeWithText(it)) }
        assertNothingIsCut()
    }

    private fun assertKeypadFits() {
        compose.onNodeWithText("Keypad").performClick()

        assertKeysAndButtonsInFull()
        assertAbsent("PS")
        compose.onNodeWithText("4").performClick()
        compose.onNodeWithText("8").performClick()
        assertInFull(compose.onNodeWithText("48"), atLeast = 0.dp)
        assertNothingIsCut()
    }

    /** All twelve keys, Hide keypad and End call are whole, big enough to press, and do not cover each other. */
    private fun assertKeysAndButtonsInFull() {
        val least = with(compose.density) { 48.dp.toPx() } - 0.5f
        val keys =
            KEYS.map { digit ->
                val key =
                    compose
                        .onNodeWithText(digit)
                        .fetchSemanticsNode()
                        .layoutInfo.parentInfo!!
                val bounds = key.coordinates.boundsInRoot()

                assertTrue("key $digit is under 48 dp", bounds.width >= least && bounds.height >= least)
                assertEquals("key $digit is cut off", key.height.toFloat(), bounds.height, 1f)
                assertEquals("key $digit is cut off", key.width.toFloat(), bounds.width, 1f)
                bounds
            }
        val buttons =
            listOf("Hide keypad" to 44.dp, "End call" to 64.dp).map { (label, height) ->
                assertInFull(compose.onNodeWithText(label), atLeast = height)
                compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            }
        val all = keys + buttons

        all.forEachIndexed { i, one -> all.drop(i + 1).forEach { assertFalse("$one covers $it", one.overlaps(it)) } }
    }

    /** Decline is left of Answer, on the same line, and both are whole. */
    private fun assertSideBySide() {
        val decline = compose.onNodeWithText("Decline")
        val answer = compose.onNodeWithContentDescription("Answer")
        assertInFull(decline)
        assertInFull(answer)
        assertInFull(compose.onNodeWithText("Answer"), atLeast = 0.dp)

        val left = decline.fetchSemanticsNode().boundsInRoot
        val right = answer.fetchSemanticsNode().boundsInRoot

        assertTrue("$left is not left of $right", left.right <= right.left)
        assertTrue("$left is not beside $right", left.center.y > right.top && left.center.y < right.bottom)
    }

    /** Beside Answer, where the two rings would be, there is only the background. */
    private fun assertNoRings() {
        val answer =
            compose
                .onNodeWithContentDescription("Answer")
                .fetchSemanticsNode()
                .boundsInRoot.center
        val screen = drawScreen()
        val dp = compose.density.density
        val y = answer.y.roundToInt()

        listOf(57, 85).forEach {
            assertColor(screen[screen.width - 1, y], screen[(answer.x + it * dp).roundToInt(), y])
        }
    }

    /** The whole of [node] is on the screen, at least [atLeast] tall, so it is not squeezed either. */
    private fun assertInFull(
        node: SemanticsNodeInteraction,
        atLeast: Dp = 48.dp,
    ) {
        assertOnScreen(node)
        val found = node.fetchSemanticsNode()

        assertEquals("cut off at the side", found.size.width.toFloat(), found.boundsInRoot.width, 1f)
        assertTrue("under $atLeast tall", found.size.height >= with(compose.density) { atLeast.toPx() } - 0.5f)
    }

    private fun isATimer() =
        SemanticsMatcher("is a timer") { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text.matches(Regex("\\d\\d:\\d\\d")) }
        }

    private fun assertWashAndRings(palette: CgPalette) {
        show(ringing().copy(spam = true, spamScore = 87))

        val answer =
            compose
                .onNodeWithContentDescription("Answer")
                .fetchSemanticsNode()
                .boundsInRoot.center
        val screen = drawScreen()
        val dp = compose.density.density
        val x = answer.x.roundToInt()

        fun row(distance: Int) = (answer.y - distance * dp).roundToInt()

        assertColor(palette.dangerWash, screen[0, 0])
        assertColor(palette.paper, screen[0, screen.height - 1])
        val outerOnly = palette.ink.copy(alpha = 0.06f).compositeOver(screen[0, row(85)])
        assertColor(outerOnly, screen[x, row(85)])
        val outer = palette.ink.copy(alpha = 0.06f).compositeOver(screen[0, row(57)])
        assertColor(palette.ink.copy(alpha = 0.12f).compositeOver(outer), screen[x, row(57)])
        assertColor(palette.primary, screen[x, row(35)])
    }

    /** Drawn by the view itself: captureToImage waits for a frame that does not come under Robolectric. */
    private fun drawScreen(): PixelMap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        return bitmap.asImageBitmap().toPixelMap()
    }

    private fun ringing() = active().copy(phase = CallPhase.RINGING, connectTime = null)

    private fun active() =
        CallState(
            id = 7,
            direction = Direction.INCOMING,
            number = "+919876500011",
            displayNumber = NUMBER,
            hidden = false,
            name = NAME,
            source = SourceKind.LOCAL_CONTACT,
            confidence = Confidence.HIGH,
            spam = false,
            spamScore = 0,
            phase = CallPhase.ACTIVE,
            connectTime = System.currentTimeMillis(),
            silenced = false,
            muted = false,
            route = AudioRoute.EARPIECE,
            canHold = true,
        )

    private fun hidden(phase: CallPhase) =
        active().copy(
            number = "PRIVATE",
            displayNumber = "PRIVATE NUMBER",
            hidden = true,
            name = null,
            source = SourceKind.NONE,
            confidence = Confidence.NONE,
            phase = phase,
        )

    private fun show(
        call: CallState,
        fontScale: Float = 1f,
    ) {
        calls = listOf(call)
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            view = LocalView.current
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                CallGuardTheme { InCallScreen(calls, actions) }
            }
        }
    }

    private fun pickUnderMore(label: String) {
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText(label).performClick()
        compose.waitForIdle()
    }

    private fun assertShown(vararg texts: String) = texts.forEach { compose.onNodeWithText(it).assertIsDisplayed() }

    private fun assertAbsent(vararg texts: String) = texts.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

    /** The touch area, which Compose makes larger than a small button looks, is at least 48 x 48 dp. */
    private fun SemanticsNodeInteraction.assertTouchable(): SemanticsNodeInteraction {
        val touch = fetchSemanticsNode().touchBoundsInRoot
        val least = with(compose.density) { 48.dp.toPx() } - 0.5f

        assertTrue("touch area $touch is under 48 dp", touch.width >= least && touch.height >= least)
        return this
    }

    /** The whole of [node] is inside the screen. */
    private fun assertOnScreen(node: SemanticsNodeInteraction) {
        val found = node.fetchSemanticsNode()
        val screen = compose.onRoot().fetchSemanticsNode().size
        val bounds = found.boundsInRoot

        assertEquals("cut off at the top or bottom", found.size.height.toFloat(), bounds.height, 1f)
        assertTrue("$bounds is outside $screen", bounds.top >= 0f && bounds.bottom <= screen.height)
    }

    private fun layoutOf(text: String): TextLayoutResult = layoutOf(compose.onNodeWithText(text).fetchSemanticsNode())

    private fun layoutOf(node: SemanticsNode): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        return layouts.single()
    }

    /**
     * A line limit, an ellipsis or the box takes a part of the text. TextLayoutResult.hasVisualOverflow is not used:
     * for a plain Text narrower than its limit it reports the unused width as overflow.
     */
    private fun TextLayoutResult.isCut() =
        multiParagraph.didExceedMaxLines ||
            didOverflowHeight ||
            (0 until lineCount).any { isLineEllipsized(it) || getLineRight(it) - getLineLeft(it) > size.width + 1 }

    /** No text on the screen loses a part to its box. */
    private fun assertNothingIsCut() {
        val texts =
            compose
                .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
                .fetchSemanticsNodes()
        assertTrue(texts.isNotEmpty())
        for (node in texts) {
            val layout = layoutOf(node)
            assertFalse("\"${layout.layoutInput.text}\" is cut", layout.isCut())
        }
    }

    private fun assertColor(
        expected: Color,
        actual: Color,
    ) {
        val far = abs(expected.red - actual.red) + abs(expected.green - actual.green) + abs(expected.blue - actual.blue)

        assertTrue("expected $expected, got $actual", far < 0.04f)
    }
}
