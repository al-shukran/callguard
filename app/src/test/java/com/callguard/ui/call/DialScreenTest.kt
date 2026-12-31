package com.callguard.ui.call

import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
}
