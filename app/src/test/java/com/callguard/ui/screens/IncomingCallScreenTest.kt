package com.callguard.ui.screens

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.screening.ScreeningDecision
import com.callguard.screening.ScreeningVerdicts
import com.callguard.ui.theme.CallGuardTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val NUMBER = "+919876501234"
private const val TIMEOUT_MS = 5_000L

/** Renders the real incoming-call preview on the JVM, against the application graph. SDK 35: see HomeScreenTest. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class IncomingCallScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var dismissed = 0

    @After
    fun forgetTheVerdict() = ScreeningVerdicts.forget(ScreeningVerdicts.keyFor(NUMBER))

    private fun settings() =
        CallGuardApp
            .graph(ApplicationProvider.getApplicationContext<Context>())
            .settingsStore.settings.value

    private fun show(
        number: String? = NUMBER,
        fontScale: Float = 1f,
    ) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                CallGuardTheme {
                    IncomingCallScreen(number = number, onDismiss = { dismissed++ })
                }
            }
        }
    }

    @Test
    fun blockPutsTheNumberOnTheBlockListAndCloses() {
        show()

        compose.onNodeWithText("Block").performClick()

        assertEquals(setOf(NUMBER), settings().blockList)
        assertEquals(emptySet<String>(), settings().allowList)
        assertEquals(1, dismissed)
    }

    @Test
    fun allowPutsTheNumberOnTheAllowListAndCloses() {
        show()

        compose.onNodeWithText("Allow").performClick()

        assertEquals(setOf(NUMBER), settings().allowList)
        assertEquals(emptySet<String>(), settings().blockList)
        assertEquals(1, dismissed)
    }

    @Test
    fun silenceOnlyCloses() {
        show()

        compose.onNodeWithText("Silence").performClick()

        assertEquals(emptySet<String>(), settings().blockList)
        assertEquals(emptySet<String>(), settings().allowList)
        assertEquals(1, dismissed)
    }

    @Test
    fun answerOnlyCloses() {
        show()

        compose.onNodeWithContentDescription("Answer").performClick()

        assertEquals(emptySet<String>(), settings().blockList)
        assertEquals(emptySet<String>(), settings().allowList)
        assertEquals(1, dismissed)
        compose.onNodeWithText("Answer").assertDoesNotExist()
    }

    @Test
    fun aSilencedCallSaysSo() {
        ScreeningVerdicts.record(ScreeningVerdicts.keyFor(NUMBER), ScreeningDecision.SILENCE)

        show()

        compose.onNodeWithText("Silenced · is calling…").assertIsDisplayed()
    }

    @Test
    fun aCallThatRangIsNotSilenced() {
        ScreeningVerdicts.record(ScreeningVerdicts.keyFor(NUMBER), ScreeningDecision.ALLOW)

        show()

        compose.onNodeWithText("is calling…").assertIsDisplayed()
        compose.onNodeWithText("Silenced", substring = true).assertDoesNotExist()
    }

    @Test
    fun spamWinsOverSilenced() {
        val graph = CallGuardApp.graph(ApplicationProvider.getApplicationContext<Context>())
        runBlocking(Dispatchers.IO) { graph.spamPolicy.mark(PhoneNumber(NUMBER), spam = true) }
        ScreeningVerdicts.record(ScreeningVerdicts.keyFor(NUMBER), ScreeningDecision.SILENCE)

        show()

        val spamTag = compose.onAllNodesWithText("Likely Spam · 100")
        compose.waitUntil(TIMEOUT_MS) { spamTag.fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("is calling", substring = true).assertDoesNotExist()
    }

    @Test
    fun tappingTheSampleNameShowsTheSpamCaller() {
        show(number = null)
        compose.onNodeWithText("is calling…").assertIsDisplayed()

        compose.onNodeWithText("Priya\nSharma").performClick()

        compose.onNodeWithText("Loan\nDesk").assertIsDisplayed()
        compose.onNodeWithText("Likely Spam · 87").assertIsDisplayed()
        compose.onNodeWithText("is calling…").assertDoesNotExist()
    }

    @Test
    fun theBridgeCardShowsAndHides() {
        show(number = null)

        compose.onNodeWithText("Show Bridge Card").performClick()
        compose.onNodeWithText("Priya Sharma").assertIsDisplayed()

        compose.onNodeWithText("Hide Bridge Card").performClick()
        compose.onNodeWithText("Priya Sharma").assertDoesNotExist()
        assertEquals(0, dismissed)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun everyControlIsOnScreenAtTwiceTheFontSize() {
        show(number = null, fontScale = 2f)

        compose.onNodeWithText("+91 98765 01010").assertIsDisplayed()
        compose.onNodeWithContentDescription("Answer").assertIsDisplayed()
        compose.onNodeWithText("Block").assertIsDisplayed()
        compose.onNodeWithText("Silence").assertIsDisplayed()
        compose.onNodeWithText("Allow").assertIsDisplayed()
        compose.onNodeWithText("Show Bridge Card").assertIsDisplayed()
    }
}
