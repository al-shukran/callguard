package com.callguard.ui.call

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.SMALL_FONT_CAP
import com.callguard.ui.components.pressScale
import com.callguard.ui.theme.CgTheme

private val KEY_ROWS = listOf("123", "456", "789", "*0#")

/** The room between the keys of [DialPad], across and down. */
internal val KEY_GAP = DpSize(24.dp, 12.dp)

/**
 * The 3 by 4 keypad. [onPress] runs when a key goes down and [onRelease] when it comes up, so the in-call keypad can
 * hold a DTMF tone while a key is pressed. The dial screen uses [onPress] alone.
 */
@Composable
internal fun DialPad(
    onPress: (Char) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 68.dp,
    gap: DpSize = KEY_GAP,
    onRelease: () -> Unit = {},
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap.height),
    ) {
        KEY_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gap.width)) {
                row.forEach { digit -> DialKey(digit, keySize, onPress, onRelease) }
            }
        }
    }
}

@Composable
private fun DialKey(
    digit: Char,
    diameter: Dp,
    onPress: (Char) -> Unit,
    onRelease: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(diameter)
                .pressScale(source)
                .clip(CircleShape)
                .background(CgTheme.colors.raised)
                .indication(source, LocalIndication.current)
                .pointerInput(digit) {
                    detectTapGestures(
                        onPress = { at ->
                            val press = PressInteraction.Press(at)
                            source.tryEmit(press)
                            onPress(digit)
                            val released = tryAwaitRelease()
                            val end = if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                            source.tryEmit(end)
                            onRelease()
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        FontScaleCap(SMALL_FONT_CAP) {
            Text(text = digit.toString(), style = CgTheme.type.dtmfDigit, color = CgTheme.colors.ink)
        }
    }
}
