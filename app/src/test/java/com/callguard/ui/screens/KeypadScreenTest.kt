package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.ui.theme.CallGuardTheme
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
    }
}
