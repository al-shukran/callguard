package com.callguard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws [linkified] text with real fonts (native graphics). The SDK is pinned to 35 for the reason in HomeScreenTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LinkedTextTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun linkAtTheEndOfALeftToRightTextDrawsAfterItInARightToLeftLayout() {
        val shown = linkified("Your parcel is here: https://example.com/p/42")
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(Modifier.width(600.dp)) { Text(shown) }
            }
        }

        val layout = layoutOf(shown.text)
        val sentence = layout.getBoundingBox(shown.text.indexOf("Your")).left
        val link = layout.getBoundingBox(shown.text.indexOf("https")).left

        assertTrue("text drawn at $sentence, link at $link", sentence < link)
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val action =
            compose
                .onNodeWithText(text)
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
        action?.invoke(results)
        return results.single()
    }
}
