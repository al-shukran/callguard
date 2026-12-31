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

/** On a short screen the part above the tab bar is lower than this. */
internal val SHORT_TAB_HEIGHT = SHORT_SCREEN_HEIGHT - 72.dp

/**
 * For a dialer, whose keys would be cut off on a part of the screen under [limit] high: the content is then laid out
 * higher and scrolls. [height] gives that height from the height of the part, or unspecified for as high as the content
 * needs. On a part of [limit] or more the content fills the part, as without this. It follows a modifier that fills the
 * part.
 */
internal fun Modifier.scrollWhenUnder(
    limit: Dp,
    scroll: ScrollState,
    height: (part: Dp) -> Dp = { Dp.Unspecified },
): Modifier =
    verticalScroll(scroll).layout { measurable, constraints ->
        // Inside verticalScroll the minimum height is the height of the part on the screen.
        val part = constraints.minHeight
        val full =
            if (part >= limit.roundToPx()) {
                part
            } else {
                val given = height(part.toDp())
                if (given.isSpecified) given.roundToPx() else measurable.maxIntrinsicHeight(constraints.maxWidth)
            }
        val placeable = measurable.measure(constraints.copy(minHeight = full, maxHeight = full))
        layout(placeable.width, full) { placeable.place(0, 0) }
    }
