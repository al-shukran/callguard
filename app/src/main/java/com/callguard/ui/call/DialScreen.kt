package com.callguard.ui.call

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.TITLE_FONT_CAP
import com.callguard.ui.components.TopBar
import com.callguard.ui.components.pressScale
import com.callguard.ui.theme.CgTheme

/**
 * The dialer that DIAL, VIEW and CALL intents open, and that "Add call" opens during a call. [number] is what has
 * been typed so far. [message] explains a refused call or a missing permission. [isDefaultDialer] false shows the
 * prompt that makes CallGuard the default phone app.
 */
@Composable
fun DialScreen(
    number: String,
    isDefaultDialer: Boolean,
    message: String?,
    onNumberChange: (String) -> Unit,
    onCall: (String) -> Unit,
    onSetDefault: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = CgTheme.colors
    val callSource = remember { MutableInteractionSource() }
    val deleteSource = remember { MutableInteractionSource() }
    val idle = if (number.isEmpty()) 0.35f else 1f
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colors.paper)
                .systemBarsPadding()
                // A short screen cannot hold the bar, the keys and Call, so there the whole screen scrolls.
                .scrollWhenUnder(SHORT_SCREEN_HEIGHT, rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(
            title = "New Call",
            navigation = { CgIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
        )
        // The top part scrolls, so the keys keep their place at a large font.
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CgGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!isDefaultDialer) {
                Spacer(Modifier.height(12.dp))
                CgButton(
                    text = "Set as default phone",
                    onClick = onSetDefault,
                    modifier = Modifier.fillMaxWidth(),
                    tone = ButtonTone.DANGER,
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(24.dp))
            FontScaleCap(TITLE_FONT_CAP) {
                Text(
                    text = number.ifEmpty { "Enter number" },
                    style = CgTheme.type.numberL,
                    color = if (number.isEmpty()) colors.ink2 else colors.ink,
                    textAlign = TextAlign.Center,
                )
            }
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = CgTheme.type.small,
                    color = colors.danger,
                    textAlign = TextAlign.Center,
                )
            }
            // Keeps the keys off the number where the screen scrolls and this part is as high as its text.
            Spacer(Modifier.height(12.dp))
        }
        DialPad(
            onPress = { onNumberChange(number + it) },
            modifier = Modifier.fillMaxWidth(),
            keySize = 68.dp,
        )
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // As wide as the gap and Backspace at the other side, so Call stays in the middle.
            Spacer(Modifier.width(104.dp))
            Box(
                modifier =
                    Modifier
                        .size(84.dp)
                        .pressScale(callSource)
                        .alpha(idle)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable(callSource, LocalIndication.current, number.isNotEmpty(), role = Role.Button) {
                            onCall(number)
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Call",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.width(48.dp))
            Box(
                modifier =
                    Modifier
                        .size(56.dp)
                        .pressScale(deleteSource)
                        .alpha(idle)
                        .clip(CircleShape)
                        .background(colors.dangerWash)
                        .clickable(deleteSource, LocalIndication.current, number.isNotEmpty(), role = Role.Button) {
                            onNumberChange(number.dropLast(1))
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Delete digit",
                    tint = colors.danger,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}
