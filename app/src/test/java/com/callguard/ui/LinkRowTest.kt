package com.callguard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Measures the link row with real fonts (native graphics), at the width it has in the widest bubble: 300.dp less the
 * bubble's 14.dp padding on each side. The SDK is pinned to 35 for the reason in HomeScreenTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LinkRowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rowDrawsTheWholeLongHost() {
        val shown = "www.hdfcbank.com.secure-login-verify.example…"
        compose.setContent {
            Box(Modifier.width(272.dp)) {
                LinkRow("https://www.hdfcbank.com.secure-login-verify.example/kyc", Color.Gray, Color.Gray)
            }
        }

        val layout = layoutOf(shown)
        val drawn =
            (0 until layout.lineCount).joinToString("") {
                shown.substring(layout.getLineStart(it), layout.getLineEnd(it, visibleEnd = true))
            }

        assertFalse((0 until layout.lineCount).any { layout.isLineEllipsized(it) })
        assertEquals(shown, drawn)
    }

    @Test
    fun rowDoesNotShowTheUserPartBeforeAt() {
        compose.setContent {
            Box(Modifier.width(272.dp)) {
                LinkRow("https://www.hdfcbank.com.secure-login@evil.example/kyc", Color.Gray, Color.Gray)
            }
        }

        compose.onNodeWithText("evil.example/kyc").assertExists()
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
