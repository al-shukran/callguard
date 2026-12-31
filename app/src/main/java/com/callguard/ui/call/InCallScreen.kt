package com.callguard.ui.call

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callguard.call.AudioRoute
import com.callguard.call.CallPhase
import com.callguard.call.CallState
import com.callguard.call.formatElapsed
import com.callguard.identity.SourceKind
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgLabel
import com.callguard.ui.components.CgTag
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.RoundAction
import com.callguard.ui.components.RoundKey
import com.callguard.ui.components.SMALL_FONT_CAP
import com.callguard.ui.components.SheetAction
import com.callguard.ui.components.SheetHeader
import com.callguard.ui.components.SheetOverlay
import com.callguard.ui.components.TITLE_FONT_CAP
import com.callguard.ui.components.TagKind
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.components.pressScale
import com.callguard.ui.initialsOf
import com.callguard.ui.screenLabel
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.delay

/** The sizes a caller name tries, in sp: from the callerName size down to the smallest that spec.md allows. */
private val NAME_SIZES = listOf(34, 32, 30, 28, 26, 24)
private const val NAME_LINE_EXTRA = 4
private const val SAVED_CONTACT = "Saved contact"

/** The room that Answer without rings and Decline need under the caller, so that neither needs a scroll. */
private val ANSWER_AND_DECLINE_HEIGHT = 232.dp

/** A screen with less height than this inside the system bars is short: no avatar, and less space. */
private val SHORT_SCREEN_HEIGHT = 480.dp

/** A short screen at least this wide has the keys, or End call, beside the rest. */
private val SIDE_BY_SIDE_WIDTH = 560.dp

/** The keys of a short screen get smaller with its height, down to the smallest size that is easy to press. */
private val SHORT_KEY_SIZES = 48.dp..64.dp
private val SHORT_KEY_GAP = DpSize(16.dp, 8.dp)

/** The height that the keys of a short screen leave free, when they are beside the rest and when they are not. */
private val FREE_BESIDE_KEYS = 40.dp
private val FREE_AROUND_KEYS = 200.dp

/** The height of Answer with its rings and label. */
private val RINGS_HEIGHT = 232.dp
private const val RING_OUTER_ALPHA = 0.06f
private const val RING_INNER_ALPHA = 0.12f

/** spec.md, "Ringing": the stops of the spam background and the strength of dangerWash at each. */
private const val WASH_MID_STOP = 0.22f
private const val WASH_MID_STRENGTH = 0.45f
private const val WASH_LOW_STOP = 0.42f
private const val WASH_LOW_STRENGTH = 0.12f
private const val WASH_END_STOP = 0.62f

/** Every action the in-call screens can take. The in-call activity connects these to CallManager. */
interface InCallActions {
    fun answer(id: Long)

    fun decline(id: Long)

    fun hangUp(id: Long)

    fun hold(
        id: Long,
        hold: Boolean,
    )

    fun setMuted(muted: Boolean)

    fun setSpeaker(on: Boolean)

    fun playDtmf(
        id: Long,
        digit: Char,
    )

    fun stopDtmf(id: Long)

    fun addCall()
}

/**
 * The in-call UI. A ringing call gets the incoming screen with Answer and Decline. Otherwise the main call gets the
 * call screen with its controls and the hang-up button. Nothing is drawn when no call is left.
 */
@Composable
fun InCallScreen(
    calls: List<CallState>,
    actions: InCallActions,
) {
    val ringing = calls.firstOrNull { it.phase == CallPhase.RINGING }
    val primary =
        ringing
            ?: calls.firstOrNull { it.phase == CallPhase.ACTIVE }
            ?: calls.firstOrNull { it.phase == CallPhase.HOLDING || it.phase == CallPhase.DIALING }
            ?: calls.lastOrNull()
    when {
        ringing != null -> RingingContent(ringing, actions)
        primary != null -> ActiveContent(primary, actions)
    }
}

@Composable
private fun RingingContent(
    call: CallState,
    actions: InCallActions,
) {
    val large = isLargeFont()
    BoxWithConstraints(Modifier.fillMaxSize().background(ringingBackground(call.spam)).systemBarsPadding()) {
        val short = maxHeight < SHORT_SCREEN_HEIGHT
        val callerHeight = (maxHeight - ANSWER_AND_DECLINE_HEIGHT).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (short) {
                RingingCaller(call, Modifier.weight(1f), short = true)
                DeclineAndAnswer(call, actions)
                Spacer(Modifier.height(8.dp))
            } else {
                RingingCaller(call, Modifier.heightIn(max = callerHeight))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    AnswerButton(rings = !large && maxHeight >= RINGS_HEIGHT) { actions.answer(call.id) }
                }
                Spacer(Modifier.height(16.dp))
                CallPill("Decline") { actions.decline(call.id) }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

/** The two buttons of a short screen, side by side. Answer has no rings. */
@Composable
private fun DeclineAndAnswer(
    call: CallState,
    actions: InCallActions,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        // Level with the middle of the 88 dp Answer key.
        Box(Modifier.padding(top = 12.dp)) { CallPill("Decline") { actions.decline(call.id) } }
        AnswerButton(rings = false) { actions.answer(call.id) }
    }
}

/** The spam wash from the top of the screen. Other calls get plain paper. */
@Composable
private fun ringingBackground(spam: Boolean): Brush {
    val colors = CgTheme.colors
    val wash by animateColorAsState(if (spam) colors.dangerWash else colors.paper, label = "wash")
    return Brush.verticalGradient(
        0f to wash,
        WASH_MID_STOP to wash.copy(alpha = WASH_MID_STRENGTH).compositeOver(colors.paper),
        WASH_LOW_STOP to wash.copy(alpha = WASH_LOW_STRENGTH).compositeOver(colors.paper),
        WASH_END_STOP to colors.paper,
    )
}

/** Who is calling: the source of the name, the name, the number and one tag. It scrolls when it has too little room. */
@Composable
private fun RingingCaller(
    call: CallState,
    modifier: Modifier,
    short: Boolean = false,
) {
    val name = call.knownName() ?: if (call.hidden) "Private Number" else "Unknown Caller"
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(if (short) 8.dp else 28.dp))
        CgLabel(sourceWords(call))
        Spacer(Modifier.height(if (short) 8.dp else 48.dp))
        // The first word has its own line, so that a name reads on two lines.
        CallerName(name.trim().replaceFirst(" ", "\n"), lines = if (short) 2 else 3)
        if (!call.hidden) {
            Spacer(Modifier.height(8.dp))
            NumberLine(call.displayNumber)
        }
        Spacer(Modifier.height(if (short) 8.dp else 12.dp))
        RingingTag(call)
    }
}

/** One tag. Spam wins over silenced. */
@Composable
private fun RingingTag(call: CallState) {
    val text =
        when {
            call.spam -> "Likely Spam · ${call.spamScore}"
            call.silenced -> "Silenced · is calling…"
            else -> "is calling…"
        }
    CgTag(text, kind = if (call.spam) TagKind.DANGER else TagKind.QUIET, large = true)
}

/** The Answer button, with two still [rings] around it when the font is not large and there is room. */
@Composable
private fun AnswerButton(
    rings: Boolean,
    onAnswer: () -> Unit,
) {
    val colors = CgTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (rings) {
                Box(Modifier.size(200.dp).background(colors.ink.copy(alpha = RING_OUTER_ALPHA), CircleShape))
                Box(Modifier.size(140.dp).background(colors.ink.copy(alpha = RING_INNER_ALPHA), CircleShape))
            }
            RoundKey(onClick = onAnswer, size = 88.dp, containerColor = colors.primary) {
                Icon(Icons.Filled.Call, contentDescription = "Answer", modifier = Modifier.size(34.dp))
            }
        }
        FontScaleCap(SMALL_FONT_CAP) { Text("Answer", style = CgTheme.type.label, color = colors.ink) }
    }
}

@Composable
private fun ActiveContent(
    call: CallState,
    actions: InCallActions,
) {
    var keypadShown by rememberSaveable { mutableStateOf(false) }
    var moreShown by rememberSaveable { mutableStateOf(false) }
    // Held in memory only, not in saved state: the typed digits can be a PIN or an account number.
    var typed by remember(call.id) { mutableStateOf("") }
    BackHandler(enabled = moreShown) { moreShown = false }
    Box(Modifier.fillMaxSize().background(CgTheme.colors.paper)) {
        if (keypadShown) {
            KeypadContent(call, typed, actions, onType = { typed += it }, onHide = { keypadShown = false })
        } else {
            ControlsContent(call, actions, onKeypad = { keypadShown = true }, onMore = { moreShown = true })
        }
        SheetOverlay(open = moreShown, onDismiss = { moreShown = false }) {
            MoreSheet(call, actions, onPick = { moreShown = false })
        }
    }
}

/** The caller, the four controls and End call. A short and wide screen has End call beside the controls. */
@Composable
private fun ControlsContent(
    call: CallState,
    actions: InCallActions,
    onKeypad: () -> Unit,
    onMore: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val short = maxHeight < SHORT_SCREEN_HEIGHT
        val beside = short && maxWidth >= SIDE_BY_SIDE_WIDTH
        val endCall = @Composable { CallPill("End call") { actions.hangUp(call.id) } }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            CallerDetails(call, short, Modifier.weight(1f))
            if (beside) {
                Row(Modifier.padding(end = 20.dp)) {
                    CallControls(call, actions, onKeypad, onMore, Modifier.weight(1f))
                    // Level with the middle of the 72 dp controls.
                    Box(Modifier.padding(top = 4.dp)) { endCall() }
                }
                Spacer(Modifier.height(8.dp))
            } else {
                CallControls(call, actions, onKeypad, onMore)
                Spacer(Modifier.height(if (short) 8.dp else 36.dp))
                endCall()
                Spacer(Modifier.height(if (short) 8.dp else 28.dp))
            }
        }
    }
}

/**
 * The typed digits, the keys, Hide keypad and End call. A short and wide screen has the keys beside the rest. A short
 * and narrow one has the two buttons side by side under the keys.
 */
@Composable
private fun KeypadContent(
    call: CallState,
    typed: String,
    actions: InCallActions,
    onType: (Char) -> Unit,
    onHide: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
        val short = maxHeight < SHORT_SCREEN_HEIGHT
        val beside = short && maxWidth >= SIDE_BY_SIDE_WIDTH
        val free = if (beside) FREE_BESIDE_KEYS else FREE_AROUND_KEYS
        val keySize = if (short) ((maxHeight - free) / 4).coerceIn(SHORT_KEY_SIZES) else 68.dp
        val keys = @Composable {
            DialPad(
                onPress = {
                    onType(it)
                    actions.playDtmf(call.id, it)
                },
                keySize = keySize,
                gap = if (short) SHORT_KEY_GAP else KEY_GAP,
                onRelease = { actions.stopDtmf(call.id) },
            )
        }
        Row(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                AboveKeypad(call, typed, Modifier.weight(1f), short)
                if (!beside) {
                    keys()
                    Spacer(Modifier.height(if (short) 8.dp else 16.dp))
                }
                KeypadButtons(call, actions, onHide, inARow = short && !beside)
                Spacer(Modifier.height(if (short) 8.dp else 28.dp))
            }
            if (beside) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { keys() }
            }
        }
    }
}

/** Hide keypad and End call, one above the other, or [inARow] where there is no height for that. */
@Composable
private fun KeypadButtons(
    call: CallState,
    actions: InCallActions,
    onHide: () -> Unit,
    inARow: Boolean,
) {
    val hide = @Composable { modifier: Modifier ->
        CgButton(
            text = "Hide keypad",
            onClick = onHide,
            modifier = modifier,
            kind = ButtonKind.TEXT,
            tone = ButtonTone.QUIET,
            icon = Icons.Filled.Dialpad,
        )
    }
    val endCall = @Composable { CallPill("End call") { actions.hangUp(call.id) } }
    if (inARow) {
        FontScaleCap(SMALL_FONT_CAP) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                // The weight gives End call its room first.
                hide(Modifier.weight(1f, fill = false))
                endCall()
            }
        }
    } else {
        hide(Modifier)
        Spacer(Modifier.height(8.dp))
        endCall()
    }
}

/**
 * The caller and the call's status. At a large font and on a [short] screen there is no avatar. It scrolls when it has
 * too little room.
 */
@Composable
private fun CallerDetails(
    call: CallState,
    short: Boolean,
    modifier: Modifier,
) {
    val name = call.knownName()
    val elapsed = elapsedTime(call)
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            short -> {
                Spacer(Modifier.height(8.dp))
            }

            isLargeFont() -> {
                Spacer(Modifier.height(24.dp))
            }

            else -> {
                Spacer(Modifier.height(44.dp))
                PillAvatar(initialsOf(name), size = 96.dp, dashed = name == null)
                Spacer(Modifier.height(20.dp))
            }
        }
        CallerIdentity(call, nameLines = if (short) 1 else 2)
        Spacer(Modifier.height(if (short) 8.dp else 12.dp))
        SourceTag(call, large = true)
        Spacer(Modifier.height(if (short) 12.dp else 32.dp))
        StatusWord(call.phase, timed = elapsed != null)
        if (elapsed != null) {
            Spacer(Modifier.height(4.dp))
            FontScaleCap(TITLE_FONT_CAP) { Text(elapsed, style = CgTheme.type.numberL, color = CgTheme.colors.ink) }
        }
    }
}

/** The name and the number. Without a name it is the number alone, or words for a hidden number. */
@Composable
private fun CallerIdentity(
    call: CallState,
    nameLines: Int,
) {
    val name = call.knownName()
    if (name == null && !call.hidden) {
        FontScaleCap(TITLE_FONT_CAP) {
            Text(
                text = call.displayNumber,
                style = CgTheme.type.numberL,
                color = CgTheme.colors.ink,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        CallerName(callerTitle(call), lines = nameLines)
        if (!call.hidden) {
            Spacer(Modifier.height(8.dp))
            NumberLine(call.displayNumber)
        }
    }
}

/**
 * A name in the callerName style. A long one gets smaller, down to 24 sp, until it fits in [lines] lines with no word
 * split. One that still does not fit takes more lines, so that it is never cut.
 */
@Composable
private fun CallerName(
    name: String,
    lines: Int,
) {
    val style = CgTheme.type.callerName.copy(color = CgTheme.colors.ink, textAlign = TextAlign.Center)
    FontScaleCap(TITLE_FONT_CAP) {
        val measurer = rememberTextMeasurer()
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = Constraints(maxWidth = constraints.maxWidth)
            val sizes = NAME_SIZES.map { style.copy(fontSize = it.sp, lineHeight = (it + NAME_LINE_EXTRA).sp) }
            val fitting = sizes.firstOrNull { measurer.measure(name, it, constraints = width).fits(lines) }
            Text(name, Modifier.fillMaxWidth(), style = fitting ?: sizes.last())
        }
    }
}

private fun TextLayoutResult.fits(lines: Int): Boolean =
    lineCount <= lines &&
        (1 until lineCount).none { line ->
            val before = layoutInput.text[getLineStart(line) - 1]
            !before.isWhitespace() && before != '-'
        }

@Composable
private fun NumberLine(number: String) {
    Text(number, style = CgTheme.type.number, color = CgTheme.colors.ink2, textAlign = TextAlign.Center)
}

/** Where the name came from, as a tag. */
@Composable
private fun SourceTag(
    call: CallState,
    large: Boolean,
) {
    val words = sourceWords(call)
    val saved = words == SAVED_CONTACT
    CgTag(
        text = words,
        kind = if (saved) TagKind.SAFE else TagKind.QUIET,
        large = large,
        icon = if (saved) Icons.Filled.Check else null,
    )
}

/** The timer while connected, otherwise null. */
@Composable
private fun elapsedTime(call: CallState): String? {
    val connectTime = call.connectTime
    if (call.phase != CallPhase.ACTIVE || connectTime == null) return null
    val now by produceState(initialValue = System.currentTimeMillis(), key1 = connectTime) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    return formatElapsed(now - connectTime)
}

/** A dot and the call's state in words. The dot is lit while the timer runs. */
@Composable
private fun StatusWord(
    phase: CallPhase,
    timed: Boolean,
) {
    val colors = CgTheme.colors
    val word =
        when (phase) {
            CallPhase.RINGING -> "Incoming"
            CallPhase.DIALING -> "Calling…"
            CallPhase.ACTIVE -> if (timed) "On call" else "Connected"
            CallPhase.HOLDING -> "On hold"
            CallPhase.DISCONNECTED -> "Ended"
        }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(if (timed) colors.safe else colors.ink3, CircleShape))
        Text(word, style = CgTheme.type.label, color = colors.ink)
    }
}

/**
 * A small header and the typed digits, which sit between the header and the keys. It scrolls when it has to. On a
 * [short] screen it has no avatar and starts at its end, so that the typed digits show.
 */
@Composable
private fun AboveKeypad(
    call: CallState,
    typed: String,
    modifier: Modifier,
    short: Boolean,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState(), reverseScrolling = short)
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            CallerHeader(call, avatar = !short && !isLargeFont())
            FontScaleCap(TITLE_FONT_CAP) {
                Text(typed, style = CgTheme.type.numberL, color = CgTheme.colors.ink, textAlign = TextAlign.Center)
            }
            Spacer(Modifier)
        }
    }
}

@Composable
private fun CallerHeader(
    call: CallState,
    avatar: Boolean,
) {
    val name = call.knownName()
    val elapsed = elapsedTime(call)
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (avatar) PillAvatar(initialsOf(name), dashed = name == null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FontScaleCap(TITLE_FONT_CAP) {
                Text(callerTitle(call), style = CgTheme.type.titleL, color = CgTheme.colors.ink)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusWord(call.phase, timed = elapsed != null)
                if (elapsed != null) Text(elapsed, style = CgTheme.type.number, color = CgTheme.colors.ink2)
            }
            SourceTag(call, large = false)
        }
    }
}

@Composable
private fun CallControls(
    call: CallState,
    actions: InCallActions,
    onKeypad: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speaker = call.route == AudioRoute.SPEAKER
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        val place = Modifier.weight(1f)
        RoundAction(
            action =
                SheetAction(if (call.muted) "Unmute" else "Mute", Icons.Filled.MicOff) {
                    actions.setMuted(!call.muted)
                },
            modifier = place,
            size = 72.dp,
            on = call.muted,
        )
        RoundAction(SheetAction("Keypad", Icons.Filled.Dialpad, onClick = onKeypad), place, size = 72.dp)
        RoundAction(
            action = SheetAction("Speaker", Icons.AutoMirrored.Filled.VolumeUp) { actions.setSpeaker(!speaker) },
            modifier = place,
            size = 72.dp,
            on = speaker,
        )
        RoundAction(
            action = SheetAction("More", Icons.Filled.MoreVert, onClick = onMore),
            modifier = place,
            size = 72.dp,
            on = call.phase == CallPhase.HOLDING,
        )
    }
}

/** What More opens: the name and number, then Add call, Hold and Video. [onPick] closes the sheet. */
@Composable
private fun MoreSheet(
    call: CallState,
    actions: InCallActions,
    onPick: () -> Unit,
) {
    val onHold = call.phase == CallPhase.HOLDING
    val holdable = call.canHold && (call.phase == CallPhase.ACTIVE || onHold)
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = maxOf(28.dp, navigationBar)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SheetHeader(
            title = callerTitle(call),
            number = call.displayNumber.takeIf { call.knownName() != null && !call.hidden },
        )
        Row(Modifier.fillMaxWidth()) {
            val place = Modifier.weight(1f)
            RoundAction(
                action =
                    SheetAction("Add call", Icons.Filled.Add) {
                        onPick()
                        actions.addCall()
                    },
                modifier = place,
            )
            RoundAction(
                action =
                    SheetAction(
                        label = if (onHold) "Resume" else "Hold",
                        icon = if (onHold) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        enabled = holdable,
                    ) {
                        onPick()
                        actions.hold(call.id, !onHold)
                    },
                modifier = place,
                on = onHold,
            )
            // Video calls are not supported, so the button stays visible but cannot be pressed.
            RoundAction(SheetAction("Video", Icons.Filled.Videocam, enabled = false) {}, place)
        }
    }
}

/** The danger pill of the call screens: Decline and End call. */
@Composable
private fun CallPill(
    text: String,
    onClick: () -> Unit,
) {
    val colors = CgTheme.colors
    val source = remember { MutableInteractionSource() }
    Row(
        modifier =
            Modifier
                .pressScale(source)
                .clip(CircleShape)
                .background(colors.danger)
                .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(horizontal = 36.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CallEnd, contentDescription = null, tint = colors.onDanger, modifier = Modifier.size(28.dp))
        Text(text, style = CgTheme.type.button, color = colors.onDanger)
    }
}

private fun CallState.knownName(): String? = name?.takeIf { it.isNotBlank() }

private fun callerTitle(call: CallState): String {
    val numberWords = if (call.hidden) "Private number" else call.displayNumber
    return call.knownName() ?: numberWords
}

/** The source line of the ringing screen and the source tag of the call screen. */
private fun sourceWords(call: CallState): String =
    when {
        call.hidden -> "Hidden number"
        call.knownName() == null -> "No name found"
        call.source == SourceKind.LOCAL_CONTACT -> SAVED_CONTACT
        else -> "${call.source.screenLabel()} · ${call.confidence.screenLabel()}"
    }
