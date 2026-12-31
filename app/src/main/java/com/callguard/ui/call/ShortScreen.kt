package com.callguard.ui.call

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/** Under this height inside the system bars a screen is short, as a phone in landscape is. */
internal val SHORT_SCREEN_HEIGHT = 480.dp

/**
 * For a dialer, whose keys would be cut off on a part of the screen under [limit] high: the content is then laid out
 * [height] high, or as high as it needs when that is unspecified, and scrolls. On a higher part it fills the part, as
 * without this. It follows a modifier that fills the part.
 */
internal fun Modifier.scrollWhenUnder(
    limit: Dp,
    scroll: ScrollState,
    height: Dp = Dp.Unspecified,
): Modifier =
    verticalScroll(scroll).layout { measurable, constraints ->
        // Inside verticalScroll the minimum height is the height of the part on the screen.
        val part = constraints.minHeight
        val full =
            when {
                part >= limit.roundToPx() -> part
                height.isSpecified -> height.roundToPx()
                else -> measurable.maxIntrinsicHeight(constraints.maxWidth)
            }
        val placeable = measurable.measure(constraints.copy(minHeight = full, maxHeight = full))
        layout(placeable.width, full) { placeable.place(0, 0) }
    }
