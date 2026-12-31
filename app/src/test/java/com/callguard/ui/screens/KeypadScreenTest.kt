package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.ui.AppNav
import com.callguard.ui.call.assertReachable
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Renders the real Keypad tab on the JVM and presses its keys. The typed number is the text that is not a key: the keys
 * show their letters too, so `*` also sits under `#`, and `+` under `0`.
 *
 * The SDK is pinned to 35, as in [HomeScreenTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class KeypadScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun longPressOnHashTypesStar() {
        setKeypad()

        compose.onNode(dialKey("#", "*")).performTouchInput { longClick() }

        compose.onAllNodes(typedNumber("*")).assertCountEquals(1)
    }

    @Test
    fun longPressOnZeroTypesPlus() {
        setKeypad()

        compose.onNode(dialKey("0", "+")).performTouchInput { longClick() }

        compose.onAllNodes(typedNumber("+")).assertCountEquals(1)
    }

    @Test
    fun tapOnHashTypesHash() {
        setKeypad()

        compose.onNode(dialKey("#", "*")).performClick()

        compose.onAllNodes(typedNumber("#")).assertCountEquals(1)
    }

    @Test
    fun tapOnZeroTypesZero() {
        setKeypad()

        compose.onNode(dialKey("0", "+")).performClick()

        compose.onAllNodes(typedNumber("+91 0")).assertCountEquals(1)
    }

    @Test
    fun codeThatStartsWithStarShowsAsTypedWithoutPlus91() {
        setKeypad()

        compose.onNode(dialKey("#", "*")).performTouchInput { longClick() }
        compose.onNode(dialKey("1")).performClick()
        compose.onNode(dialKey("2", "ABC")).performClick()
        compose.onNode(dialKey("3", "DEF")).performClick()
        compose.onNode(dialKey("#", "*")).performClick()

        compose.onAllNodes(typedNumber("*123#")).assertCountEquals(1)
        compose.onAllNodes(hasText("+91", substring = true)).assertCountEquals(0)
    }

    @Test
    fun dialLinkWithStarOrHashShowsTheCodeAsGiven() {
        setKeypad(initialNumber = "*123#")

        compose.onAllNodes(typedNumber("*123#")).assertCountEquals(1)
        compose.onAllNodes(hasText("+91", substring = true)).assertCountEquals(0)
    }

    @Test
    fun dialLinkWithUnreadablePlusNumberKeepsPlus() {
        setKeypad(initialNumber = "+12")

        compose.onAllNodes(typedNumber("+12")).assertCountEquals(1)
        compose.onAllNodes(hasText("+91", substring = true)).assertCountEquals(0)
    }

    @Test
    fun dialLinkWithIndianNumberShowsNationalDigits() {
        setKeypad(initialNumber = "+919876501001")

        compose.onAllNodes(typedNumber("+91 98765 01001")).assertCountEquals(1)
    }

    @Test
    fun withNoRecentCallsSaysSo() {
        // A debug build starts with demo calls.
        CallGuardApp
            .graph(ApplicationProvider.getApplicationContext())
            .repos.calls
            .clear()
        setKeypad()

        compose.onNodeWithText("No recent calls").assertIsDisplayed()
        compose.onAllNodes(hasText("Who is this?")).assertCountEquals(0)
    }

    @Test
    fun typedDigitsWithoutAMatchOfferLookupAndAddContact() {
        setKeypad()

        repeat(3) { compose.onNode(dialKey("9", "WXYZ")).performClick() }

        compose.onNodeWithText("No matches").assertIsDisplayed()
        compose.onNodeWithText("Who is this?").assertIsDisplayed()
        compose.onNodeWithText("+ Add contact").assertIsDisplayed()
    }

    @Test
    fun lookupCardUsesTheSourceAndConfidenceWords() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.READ_CONTACTS)
        setKeypad(initialNumber = "+919876509999")

        compose.onNodeWithText("Who is this?").performClick()
        compose.waitUntil(LOOKUP_TIMEOUT_MS) {
            compose.onAllNodes(hasText("Unknown")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("No match · None").assertIsDisplayed()
        compose.onNodeWithText("None").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenEveryKeyAndControlCanBeReached() {
        openKeypadTab()

        KEYS.forEach { (digit, letters) -> compose.assertReachable(dialKey(digit, letters)) }
        listOf("Backspace", "Recents", "Call", "Contacts").forEach {
            compose.assertReachable(hasContentDescription(it))
        }
        // The recent calls of a debug build sit above the number, each with a button of its own.
        compose.waitUntil(LOOKUP_TIMEOUT_MS) {
            compose.onAllNodes(hasText("Call")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.assertReachable(hasText("Call"))
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenATypedNumberAndItsLookupCanBeReached() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.READ_CONTACTS)
        openKeypadTab()

        repeat(3) { compose.onNode(dialKey("9", "WXYZ")).performScrollTo().performClick() }

        compose.assertReachable(typedNumber("+91 999"))
        compose.assertReachable(hasText("+ Add contact"))
        compose.onNodeWithText("Who is this?").performScrollTo().performClick()
        compose.waitUntil(LOOKUP_TIMEOUT_MS) {
            compose.onAllNodes(hasText("Unknown")).fetchSemanticsNodes().isNotEmpty()
        }
        // The answer is on the screen at once, not above it.
        val name = compose.onNodeWithText("Unknown", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("the name is off the screen", name.size.height.toFloat(), name.boundsInRoot.height, 1f)
    }

    /** A part of 495 dp is what a 360 x 640 dp phone has between its system bars and the tab bar. */
    @Test
    fun whereOnlyTheLastKeysDoNotFitTheKeysStayInPlaceAndCanBeReached() {
        compose.setContent {
            CallGuardTheme {
                KeypadScreen(modifier = Modifier.height(495.dp))
            }
        }

        // The keys start under the space, the number, its buttons and the space, as on a taller screen with no list.
        assertEquals(
            102f,
            compose
                .onNode(dialKey("1"))
                .getUnclippedBoundsInRoot()
                .top.value,
            1f,
        )
        compose.assertReachable(hasContentDescription("Call"))
    }

    /** The tab as the app shows it: the tab bar takes part of a short screen. */
    private fun openKeypadTab() {
        compose.setContent {
            CallGuardTheme {
                AppNav()
            }
        }
        compose.onNode(hasText("Keypad") and isSelectable()).performClick()
    }

    private fun setKeypad(initialNumber: String? = null) {
        compose.setContent {
            CallGuardTheme {
                KeypadScreen(initialNumber = initialNumber)
            }
        }
    }

    /**
     * A dial key: its digit is text, and so are the letters under it. A suggestion row can show `#` as its avatar,
     * so the digit alone does not pick out `#` or `0`.
     */
    private fun dialKey(
        digit: String,
        letters: String? = null,
    ): SemanticsMatcher = letters?.let { hasText(digit) and hasText(it) } ?: hasText(digit)

    /** A text node that is not a key. The keys are clickable, and each one carries its letters as text too. */
    private fun typedNumber(text: String): SemanticsMatcher = hasText(text) and !hasClickAction()

    private companion object {
        const val LOOKUP_TIMEOUT_MS = 5_000L
        const val SHORT = "w740dp-h360dp-xhdpi"
        val KEYS =
            listOf("1" to null, "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL", "6" to "MNO") +
                listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "#" to "*", "0" to "+")
    }
}
