package com.callguard.ui.call

import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.callguard.call.DialActivity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Renders the real New Call screen in [DialActivity] on the JVM. CallGuard is not the default phone app here.
 *
 * The SDK is pinned to 35, as in the other screen tests.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class DialScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<DialActivity>()

    @Test
    fun backArrowDoesWhatSystemBackDoes() {
        var backs = 0
        compose.runOnUiThread {
            compose.activity.onBackPressedDispatcher.addCallback(
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        backs++
                    }
                },
            )
        }

        compose.onNodeWithText("New Call").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test
    fun notTheDefaultPhoneAppShowsThePromptAndKeepsTheKeys() {
        compose.onNodeWithText("Set as default phone").assertIsDisplayed()
        compose.onNodeWithText("Enter number").assertIsDisplayed()
        "123456789*0#".forEach { compose.onNodeWithText(it.toString()).assertIsDisplayed() }
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-xhdpi")
    fun onAShortScreenEveryKeyAndControlCanBeReached() {
        compose.assertReachable(hasText("Set as default phone"))
        compose.assertReachable(hasText("Enter number"))
        "123456789*0#".forEach { compose.assertReachable(hasText(it.toString())) }

        compose.onNodeWithText("7").performScrollTo().performClick()

        compose.assertReachable(hasText("7") and !hasClickAction())
        compose.assertReachable(hasContentDescription("Call"))
        compose.assertReachable(hasContentDescription("Delete digit"))
        compose.onNodeWithContentDescription("Delete digit").performClick()
        compose.assertReachable(hasText("Enter number"))
        compose.assertReachable(hasContentDescription("Back"))
    }
}
