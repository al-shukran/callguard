package com.callguard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumbers
import com.callguard.identity.ResolutionResult
import com.callguard.identity.SourceKind
import com.callguard.screening.ScreeningDecision
import com.callguard.screening.ScreeningVerdicts
import com.callguard.spam.SpamAssessment
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgLabel
import com.callguard.ui.components.CgTag
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.RoundAction
import com.callguard.ui.components.SheetAction
import com.callguard.ui.components.TITLE_FONT_CAP
import com.callguard.ui.components.TagKind
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.components.pressScale
import com.callguard.ui.screenLabel
import com.callguard.ui.theme.CgColors
import com.callguard.ui.theme.CgTheme
import com.callguard.ui.theme.CgType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SAMPLE_SPAM_SCORE = 87

// spec.md, "Ringing": where the spam wash fades, from the top of the screen.
private const val WASH_UPPER_STOP = 0.22f
private const val WASH_LOWER_STOP = 0.42f
private const val WASH_END_STOP = 0.62f
private const val NAME_LINES = 3
private const val NAME_MIN_SP = 24f
private const val NAME_STEP_SP = 2f

/** A resolved incoming number and its spam assessment, computed off the main thread. */
private class LiveCaller(
    val result: ResolutionResult,
    val spam: SpamAssessment,
)

/**
 * With [number] null the screen shows the sample caller (tap the name to flip it to spam).
 * With a number it shows the resolved name, source, confidence and spam score; Block and Allow write to the lists.
 */
@Composable
fun IncomingCallScreen(
    number: String? = null,
    onDismiss: () -> Unit,
) {
    val graph = CallGuardApp.graph(LocalContext.current)
    val live by produceState<LiveCaller?>(null, number) {
        value =
            number?.let { raw ->
                withContext(Dispatchers.IO) {
                    graph.resolve(raw)?.let { LiveCaller(it, graph.spamPolicy.assess(it.number)) }
                }
            }
    }
    val target = number?.let { PhoneNumbers.normalize(it) }
    var sampleSpam by remember { mutableStateOf(false) }
    var showCard by remember { mutableStateOf(false) }
    // Screening keeps its decision for the call in memory. It is only read here.
    val silenced =
        remember(number) {
            number != null && ScreeningVerdicts.peek(ScreeningVerdicts.keyFor(number)) == ScreeningDecision.SILENCE
        }
    val spam = if (number != null) live?.spam?.isSpam == true else sampleSpam

    val caller = live?.result
    val sourceText =
        when {
            number == null -> "CNAP · High"
            caller == null -> "No caller ID"
            !caller.isKnown -> "No name found"
            caller.source == SourceKind.LOCAL_CONTACT -> "Saved contact"
            else -> "${caller.source.screenLabel()} · ${caller.confidence.screenLabel()}"
        }
    val name =
        if (number == null) {
            if (sampleSpam) "Loan\nDesk" else "Priya\nSharma"
        } else {
            splitName(caller?.name)
        }
    val numberText =
        if (number == null) {
            if (sampleSpam) "+91 98765 01009" else "+91 98765 01010"
        } else {
            target?.let { PhoneNumbers.format(it) } ?: number
        }

    val colors = CgTheme.colors
    // The spam wash of spec.md, "Ringing": it fades from the top into the paper. Other calls have no glow.
    val wash by animateColorAsState(if (spam) colors.dangerWash else colors.paper, label = "wash")
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colors.paper)
                .drawBehind {
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                0f to wash,
                                WASH_UPPER_STOP to wash.copy(alpha = 0.45f).compositeOver(colors.paper),
                                WASH_LOWER_STOP to wash.copy(alpha = 0.12f).compositeOver(colors.paper),
                                WASH_END_STOP to colors.paper,
                            ),
                    )
                }.systemBarsPadding()
                .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The caller and Answer scroll when they do not fit, with a large font or the card. The controls stay.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(32.dp))
                CgLabel(sourceText)

                AnimatedVisibility(visible = showCard) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        OverlayCardPreview()
                    }
                }

                Spacer(Modifier.height(48.dp))
                CallerName(name, onClick = if (number == null) ({ sampleSpam = !sampleSpam }) else null)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = numberText,
                    style = CgTheme.type.number,
                    color = colors.ink2,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                if (spam) {
                    val score = live?.spam?.score ?: SAMPLE_SPAM_SCORE
                    CgTag("Likely Spam · $score", kind = TagKind.DANGER, large = true)
                } else {
                    val words = if (silenced) "Silenced · is calling…" else "is calling…"
                    CgTag(words, kind = TagKind.QUIET, large = true)
                }

                Spacer(Modifier.weight(1f))
                CallAnswerRings(onAnswer = onDismiss)
                Spacer(Modifier.weight(1f))
            }
        }

        // Three places of 100 dp put 48 dp between the 52 dp buttons.
        Row(horizontalArrangement = Arrangement.Center) {
            val block =
                SheetAction("Block", Icons.Filled.Block) {
                    target?.let { graph.settingsStore.block(it) }
                    onDismiss()
                }
            val silence = SheetAction("Silence", Icons.Filled.NotificationsOff, onClick = onDismiss)
            val allow =
                SheetAction("Allow", Icons.Filled.Check) {
                    target?.let { graph.settingsStore.allow(it) }
                    onDismiss()
                }
            listOf(block, silence, allow).forEach { RoundAction(it, Modifier.width(100.dp)) }
        }

        Spacer(Modifier.height(20.dp))
        CgButton(
            text = if (showCard) "Hide Bridge Card" else "Show Bridge Card",
            onClick = { showCard = !showCard },
            kind = ButtonKind.OUTLINE,
            small = true,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** The caller's name on two lines; a missing name reads Unknown Caller. */
private fun splitName(name: String?): String {
    if (name.isNullOrBlank()) return "Unknown\nCaller"
    return name.trim().split(' ', limit = 2).joinToString("\n")
}

/** A name that needs more than three lines gets smaller, down to 24 sp. It is never cut. */
@Composable
private fun CallerName(
    name: String,
    onClick: (() -> Unit)?,
) {
    FontScaleCap(TITLE_FONT_CAP) {
        val style = CgTheme.type.callerName
        var size by remember(name, LocalDensity.current) { mutableFloatStateOf(style.fontSize.value) }
        Text(
            text = name,
            modifier =
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            style = style.copy(fontSize = size.sp, lineHeight = style.lineHeight * (size / style.fontSize.value)),
            color = CgTheme.colors.ink,
            textAlign = TextAlign.Center,
            onTextLayout = { if (it.lineCount > NAME_LINES && size > NAME_MIN_SP) size -= NAME_STEP_SP },
        )
    }
}

/** Answer in two still rings. A large font leaves the rings out. */
@Composable
private fun CallAnswerRings(onAnswer: () -> Unit) {
    val colors = CgTheme.colors
    val rings = !isLargeFont()
    val source = remember { MutableInteractionSource() }
    Box(Modifier.size(if (rings) 200.dp else 88.dp), contentAlignment = Alignment.Center) {
        if (rings) {
            Box(Modifier.size(200.dp).clip(CircleShape).background(colors.ink.copy(alpha = 0.06f)))
            Box(Modifier.size(140.dp).clip(CircleShape).background(colors.ink.copy(alpha = 0.12f)))
        }
        Box(
            Modifier
                .size(88.dp)
                .pressScale(source)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(
                    interactionSource = source,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = onAnswer,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Call,
                contentDescription = "Answer",
                tint = colors.onPrimary,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

/** Bridge card shown over WhatsApp calls: pill avatar, dot-matrix name, source chip. */
@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun OverlayCardPreview() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CgColors.Surface)
            .border(1.dp, CgColors.Divider, RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 34.dp)
                .clip(RoundedCornerShape(50))
                .background(CgColors.SurfaceHigh)
                .border(1.5.dp, CgColors.White, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "PS",
                style = CgType.Title.copy(fontSize = 13.sp, lineHeight = 14.sp),
                color = CgColors.White,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "PRIYA SHARMA",
                style = CgType.Title.copy(fontSize = 18.sp, lineHeight = 22.sp),
                color = CgColors.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "WHATSAPP CALL",
                style = CgType.RowSub.copy(fontSize = 11.sp, letterSpacing = 1.5.sp),
                color = CgColors.TextDim,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(CgColors.SurfaceHigh)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = "CNAP",
                style = CgType.Label.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
                color = CgColors.White,
            )
        }
    }
}
