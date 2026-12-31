package com.callguard.ui.call

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified

/** Under this height inside the system bars a screen is short, as a phone in landscape is. */
internal val SHORT_SCREEN_HEIGHT = 480.dp

/** On a short screen the part above the tab bar is lower than this. */
internal val SHORT_TAB_HEIGHT = SHORT_SCREEN_HEIGHT - 72.dp

/** Under this height above the keyboard there is room for a field and its action, and for little else. */
private val LITTLE_ROOM_HEIGHT = 240.dp

/**
 * True while the keyboard leaves little room, as it does in landscape. Headers, titles, counters and floating buttons
 * then give way to the field being typed in: they scroll or hide.
 */
@Composable
internal fun keyboardLeavesLittleRoom(): Boolean {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current
    val keyboard = WindowInsets.ime
    val statusBar = WindowInsets.statusBars
    val little by remember(density, window, keyboard, statusBar) {
        derivedStateOf {
            val bottom = keyboard.getBottom(density)
            val above = window.containerSize.height - statusBar.getTop(density) - bottom
            bottom > 0 && above < with(density) { LITTLE_ROOM_HEIGHT.roundToPx() }
        }
    }
    return little
}

/**
 * Whether the header of a list screen scrolls with the rows, as it does on a [short] screen. The answer holds while the
 * keyboard is open: a field that moves into or out of the list loses its focus, and the keyboard closes.
 */
@Composable
internal fun headerScrollsWithRows(short: Boolean): Boolean {
    var scrolls by remember { mutableStateOf(short) }
    if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) scrolls = short
    return scrolls
}

/**
 * For a column of a field over its list, when the keyboard leaves little room: the list gets the whole height, and a
 * drag moves the field out of its way before it moves the rows. [field] is the height of what lies over the list.
 */
@Composable
internal fun Modifier.fieldGivesWay(field: Dp): Modifier {
    val scroll = rememberScrollState()
    val fieldFirst =
        remember(scroll) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ) = if (available.y < 0) Offset(0f, -scroll.dispatchRawDelta(-available.y)) else Offset.Zero
            }
        }
    return nestedScroll(fieldFirst).scrollWhenUnder(LITTLE_ROOM_HEIGHT, scroll) { it + field }
}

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
