package com.callguard.ui.components

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.callguard.ui.call.keyboardLeavesLittleRoom
import com.callguard.ui.theme.CgColors
import com.callguard.ui.theme.CgTheme
import kotlin.math.min

/** Horizontal gutter every screen uses for headings, cards and rows. */
val CgGutter: Dp = 20.dp

/** The bottom padding of a list under [CgFab], so its last row can scroll clear. */
val CgFabListPadding: Dp = 96.dp

/** spec.md, "Large font": the cap for screen titles, the caller name, typed numbers and top bar text. */
const val TITLE_FONT_CAP = 1.5f

/** spec.md, "Large font": the cap for keys, tab labels, initials and labels under round buttons. */
const val SMALL_FONT_CAP = 1.3f

/** spec.md, "Motion": the fade that is left when system animations are off. */
internal const val MOTION_OFF_FADE_MS = 100

private const val LARGE_FONT = 1.5f
private const val DISABLED_ALPHA = 0.38f
private const val PRESSED_SCALE = 0.98f
private const val PRESS_STIFFNESS = 1400f
private const val SHEET_DAMPING = 0.9f
private const val SHEET_STIFFNESS = 520f
private const val SCRIM_FADE_MS = 200
private const val DIALOG_MS = 200
private const val DIALOG_START_SCALE = 0.96f
private const val TAB_PILL_MS = 150
private const val SELECT_MS = 100
private const val ACTION_COLUMNS = 3

private val DialogEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val Round = RoundedCornerShape(percent = 50)

/** Drops the colour from contact photos, so they sit in the monochrome palette. */
private val Greyscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** True when the system turns animations off. */
internal fun motionOff(): Boolean = !ValueAnimator.areAnimatorsEnabled()

/** spec.md, "Large font": true at a system font scale of 1.5 or more. */
@Composable
fun isLargeFont(): Boolean = LocalDensity.current.fontScale >= LARGE_FONT

/** Text in [content] grows to at most [max] times its size. */
@Composable
fun FontScaleCap(
    max: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val capped = Density(density.density, min(density.fontScale, max))
    CompositionLocalProvider(LocalDensity provides capped, content = content)
}

/** spec.md, "Motion": a press shrinks a row, button, chip or key to 98 %. */
@Composable
fun Modifier.pressScale(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !motionOff()) PRESSED_SCALE else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = PRESS_STIFFNESS),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** A [shape] filled with [fill] that takes a click, with the press scale. Without a click it is only the fill. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.clickableSurface(
    shape: Shape,
    fill: Color,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
): Modifier {
    if (onClick == null && onLongClick == null) return clip(shape).background(fill)
    val source = remember { MutableInteractionSource() }
    return pressScale(source)
        .clip(shape)
        .background(fill)
        .combinedClickable(
            interactionSource = source,
            indication = LocalIndication.current,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick ?: {},
            onLongClick = onLongClick,
        )
}

/** The text and icon colour that reads on a [fill]. */
@Composable
@ReadOnlyComposable
private fun contentOn(fill: Color): Color {
    val colors = CgTheme.colors
    return when (fill) {
        colors.danger -> colors.onDanger
        colors.primary, colors.ink -> colors.onPrimary
        colors.dangerWash -> colors.danger
        else -> colors.ink
    }
}

private fun Modifier.dashedOutline(
    color: Color,
    width: Dp = 1.dp,
): Modifier =
    drawBehind {
        val stroke = width.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(size.height / 2f),
            style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))),
        )
    }

/**
 * Round avatar: [photo] when there is one, otherwise the initials. [dashed] marks an unknown sender, with a dashed
 * outline and no fill. A call screen passes a [size] of 96 dp.
 */
@Composable
fun PillAvatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    photo: ImageBitmap? = null,
    dashed: Boolean = false,
) {
    val colors = CgTheme.colors
    val large = size >= 96.dp
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .then(if (dashed) Modifier.dashedOutline(colors.edge, 1.5.dp) else Modifier.background(colors.raised)),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = Greyscale,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            FontScaleCap(SMALL_FONT_CAP) {
                Text(
                    text = initials.uppercase(),
                    style = avatarStyle(large),
                    color = if (dashed) colors.ink2 else colors.ink,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun avatarStyle(large: Boolean): TextStyle {
    val label = CgTheme.type.label
    val size = if (large) 30.sp else 13.sp
    return label.copy(fontSize = size, lineHeight = if (large) 36.sp else 18.sp)
}

/** Heading on one line, in the screen title style unless [style] says otherwise. */
@Composable
fun DotHeading(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = CgTheme.type.display,
    color: Color = CgColors.White,
    textAlign: TextAlign? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** The title of a tab screen, with its subtitle and an optional [action] at the end. */
@Composable
fun ScreenTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = CgGutter, end = CgGutter, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            FontScaleCap(TITLE_FONT_CAP) { DotHeading(title) }
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = CgTheme.type.small, color = CgTheme.colors.ink2)
            }
        }
        action?.invoke()
    }
}

/**
 * Bar at the top of a pushed screen: [navigation] (back or close), the title, then [actions]. [selecting] is the
 * select mode look. The icon buttons are [CgIconButton].
 */
@Composable
fun TopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selecting: Boolean = false,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = CgTheme.colors
    Column(modifier.fillMaxWidth().background(if (selecting) colors.island else colors.paper)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Without a button the title still starts at the gutter.
            if (navigation != null) navigation() else Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                FontScaleCap(TITLE_FONT_CAP) { TopBarText(title, subtitle) }
            }
            actions()
        }
        if (selecting) CgDivider()
    }
}

@Composable
private fun TopBarText(
    title: String,
    subtitle: String?,
) {
    Text(
        text = title,
        style = CgTheme.type.titleL,
        color = CgTheme.colors.ink,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (subtitle != null) {
        Text(subtitle, style = CgTheme.type.number, color = CgTheme.colors.ink2)
    }
}

/** A 48 dp icon button. */
@Composable
fun CgIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = CgColors.White,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp).pressScale(source),
        enabled = enabled,
        interactionSource = source,
    ) {
        val shade = if (enabled) tint else tint.copy(alpha = DISABLED_ALPHA)
        Icon(icon, contentDescription = contentDescription, tint = shade)
    }
}

/** Section label, in capitals. */
@Composable
fun CgLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = CgColors.TextDim,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = CgTheme.type.eyebrow,
        color = color,
        maxLines = if (isLargeFont()) 2 else 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Section label above a list group, such as a day or a letter, with its spacing. */
@Composable
fun SectionLetter(
    text: String,
    modifier: Modifier = Modifier,
) {
    CgLabel(text, modifier.padding(start = CgGutter, end = CgGutter, top = 20.dp, bottom = 8.dp))
}

/** Thin full-width divider. */
@Composable
fun CgDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = 0.dp,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = startInset)
                .height(1.dp)
                .background(CgColors.Divider),
    )
}

/** A card. Put [CgDivider] between its rows. */
@Composable
fun CgCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = CgGutter)
                .clip(shape)
                .background(CgTheme.colors.island)
                .border(1.dp, CgTheme.colors.hairline, shape),
        content = content,
    )
}

/**
 * List row: an optional [leading] slot (avatar), title, subtitle and [trailing] (time, tags), right-aligned. At a
 * large font [trailing] moves under the text, and [end] (a switch or an X button) stays. [below] is a second line at
 * the end side. [inCard] takes the card padding. [titleColor] lets a row flag itself, such as a missed call. The
 * subtitle is one line, and wraps at a large font unless [subtitleMaxLines] limits it. The parts are centred against
 * each other, or with [topAligned] all start at the top of the row, so a tall end column lines up with the title.
 */
@Composable
fun MonoRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable ColumnScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    divider: Boolean = false,
    titleColor: Color = CgColors.White,
    onLongClick: (() -> Unit)? = null,
    inCard: Boolean = false,
    titleStyle: TextStyle = CgTheme.type.rowTitle,
    subtitleStyle: TextStyle = CgTheme.type.small,
    below: (@Composable RowScope.() -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
    subtitleMaxLines: Int? = null,
    topAligned: Boolean = false,
) {
    val large = isLargeFont()
    val side = if (inCard) 16.dp else CgGutter
    Column(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.clickableSurface(RectangleShape, Color.Transparent, onClick, onLongClick)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = side, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = if (topAligned) Alignment.Top else Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Column(modifier = Modifier.weight(1f)) {
                    RowText(title, titleStyle.copy(color = titleColor), subtitle, subtitleStyle, subtitleMaxLines)
                    if (large && trailing != null) EndColumn(Alignment.Start, trailing)
                }
                if (!large && trailing != null) EndColumn(Alignment.End, trailing)
                end?.invoke()
            }
            if (below != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = side, end = side, bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    content = below,
                )
            }
        }
        if (divider) CgDivider()
    }
}

/** A row title and its second line. At a large font the title takes two lines and the second line wraps. */
@Composable
private fun RowText(
    title: String,
    titleStyle: TextStyle,
    subtitle: String?,
    subtitleStyle: TextStyle,
    subtitleMaxLines: Int?,
) {
    val large = isLargeFont()
    Text(text = title, style = titleStyle, maxLines = if (large) 2 else 1, overflow = TextOverflow.Ellipsis)
    if (subtitle != null) {
        Text(
            text = subtitle,
            style = subtitleStyle,
            color = CgTheme.colors.ink2,
            maxLines = subtitleMaxLines ?: if (large) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EndColumn(
    alignment: Alignment.Horizontal,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

/** A setting: its name and description, the control at the [end], and an optional control [below]. */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickableSurface(RectangleShape, Color.Transparent, onClick)
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = CgTheme.type.rowTitle, color = CgTheme.colors.ink)
                if (subtitle != null) Text(subtitle, style = CgTheme.type.small, color = CgTheme.colors.ink2)
            }
            end?.invoke()
        }
        if (below != null) {
            Spacer(Modifier.height(12.dp))
            below()
        }
    }
}

/**
 * Round key (dialer, floating and call buttons). [outlined] has no fill. Without a [contentColor] the content takes
 * the colour that reads on [containerColor].
 */
@Composable
fun RoundKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    containerColor: Color = CgColors.Surface,
    contentColor: Color = Color.Unspecified,
    outlined: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val fill = if (outlined) Color.Transparent else containerColor
    val tint = contentColor.takeOrElse { contentOn(fill) }
    Box(
        modifier =
            modifier
                .size(size)
                .clickableSurface(CircleShape, fill, onClick, onLongClick)
                .then(if (outlined) Modifier.border(1.5.dp, CgTheme.colors.edge, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tint, content = content)
    }
}

/** The floating button. Align it to the bottom end above the tab bar, and give the list [CgFabListPadding]. */
@Composable
fun CgFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // With little room over the keyboard it would lie over the field.
    if (keyboardLeavesLittleRoom()) return
    RoundKey(
        onClick = onClick,
        modifier = modifier.padding(end = CgGutter, bottom = 16.dp),
        size = 56.dp,
        containerColor = CgTheme.colors.primary,
    ) {
        Icon(icon, contentDescription = contentDescription)
    }
}

/** The fill, content colour and border of a tag or button. */
private data class Tone(
    val fill: Color,
    val content: Color,
    val line: Color? = null,
    val dashed: Boolean = false,
)

private fun Modifier.outline(
    tone: Tone,
    shape: Shape,
): Modifier =
    when {
        tone.line == null -> this
        tone.dashed -> dashedOutline(tone.line)
        else -> border(1.dp, tone.line, shape)
    }

/** The tag looks of spec.md, "Components". */
enum class TagKind { PLAIN, SAFE, DANGER, STRONG_DANGER, QUIET, SOURCE }

/** A tag. [large] is the size of the call screens. */
@Composable
fun CgTag(
    text: String,
    modifier: Modifier = Modifier,
    kind: TagKind = TagKind.PLAIN,
    large: Boolean = false,
    icon: ImageVector? = null,
) {
    val colors = CgTheme.colors
    val tone =
        when (kind) {
            TagKind.PLAIN -> Tone(colors.raised, colors.ink)
            TagKind.SAFE -> Tone(colors.safeWash, colors.safe)
            TagKind.DANGER -> Tone(colors.dangerWash, colors.danger)
            TagKind.STRONG_DANGER -> Tone(colors.danger, colors.onDanger)
            TagKind.QUIET -> Tone(Color.Transparent, colors.ink2, colors.edge)
            TagKind.SOURCE -> Tone(Color.Transparent, colors.ink2, colors.hairline)
        }
    TagBox(text, tone, modifier, large, if (kind == TagKind.SOURCE) CgTheme.type.sourceTag else CgTheme.type.tag, icon)
}

@Composable
private fun TagBox(
    text: String,
    tone: Tone,
    modifier: Modifier,
    large: Boolean = false,
    style: TextStyle = CgTheme.type.tag,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier =
            modifier
                .heightIn(min = if (large) 28.dp else 22.dp)
                .clip(shape)
                .background(tone.fill)
                .outline(tone, shape)
                .padding(horizontal = if (large) 12.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val side = if (large) 14.dp else 12.dp
            Icon(icon, contentDescription = null, tint = tone.content, modifier = Modifier.size(side))
        }
        Text(text = text, style = if (large) CgTheme.type.label else style, color = tone.content, maxLines = 1)
    }
}

/** A tag, or a small button when it has an [onClick]. New code takes [CgTag], [CgChip] or [CgButton]. */
@Composable
fun CgPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = CgColors.SurfaceHigh,
    contentColor: Color = Color.Unspecified,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val tone = Tone(containerColor, contentColor.takeOrElse { contentOn(containerColor) }, borderColor)
    if (onClick == null) {
        TagBox(text, tone, modifier)
    } else {
        ButtonBox(tone, onClick, modifier, minHeight = 36.dp, side = 14.dp) {
            Text(text = text, style = CgTheme.type.label, color = tone.content, maxLines = 1)
        }
    }
}

/**
 * Small red pill. [filled] gives a solid red tag or button. [dashed] with [filled] false gives the dashed button of
 * "+ Add contact".
 */
@Composable
fun RedPill(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    dashed: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val red = CgColors.Red
    when {
        filled -> CgPill(text, modifier, containerColor = red, onClick = onClick)
        onClick == null -> CgTag(text, modifier, TagKind.DANGER)
        dashed -> CgButton(text, onClick, modifier, ButtonKind.DASHED, ButtonTone.DANGER, small = true)
        else -> CgButton(text, onClick, modifier, ButtonKind.OUTLINE, ButtonTone.DANGER, small = true)
    }
}

/** Call outcome tag. Expects a stored outcome: ALLOWED, SILENCED, BLOCKED or QUIET (any case). */
@Composable
fun OutcomeTag(
    outcome: String,
    modifier: Modifier = Modifier,
) {
    when (outcome.uppercase()) {
        "BLOCKED" -> CgTag("Blocked", modifier, TagKind.STRONG_DANGER)
        "SILENCED" -> CgTag("Silenced", modifier, TagKind.QUIET)
        "QUIET" -> CgTag("Quiet", modifier, TagKind.QUIET)
        "ALLOWED" -> CgTag("Allowed", modifier)
        else -> CgTag(outcome, modifier)
    }
}

/** Where a name came from: "Source · Confidence". */
@Composable
fun SourceChip(
    source: String,
    confidence: String,
    modifier: Modifier = Modifier,
) {
    CgTag("$source · $confidence", modifier, TagKind.SOURCE)
}

/** A filter chip. A chip of a set where more than one can be on takes [Role.Checkbox] as its [role]. */
@Composable
fun CgChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
) {
    val colors = CgTheme.colors
    val source = remember { MutableInteractionSource() }
    Box(
        modifier =
            modifier
                .pressScale(source)
                .heightIn(min = 36.dp)
                .clip(Round)
                .background(if (selected) colors.primary else colors.raised)
                .selectable(
                    selected = selected,
                    interactionSource = source,
                    indication = LocalIndication.current,
                    role = role,
                    onClick = onClick,
                ).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val content = if (selected) colors.onPrimary else colors.ink
        Text(text = text, style = CgTheme.type.label, color = content, maxLines = 1)
    }
}

/** One line field with a hint. [trailing] is for a clear button. A null [icon] makes a plain field. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Filled.Search,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = CgTheme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = CgTheme.type.body.copy(color = colors.ink),
        cursorBrush = SolidColor(colors.spark),
        decorationBox = { field ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(Round)
                        .background(colors.raised)
                        .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = colors.ink2, modifier = Modifier.size(20.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(hint, style = CgTheme.type.body, color = colors.ink2)
                    field()
                }
                trailing?.invoke()
            }
        },
    )
}

/** The button shapes of spec.md, "Components". [DASHED] is the outline button of "+ Add contact". */
enum class ButtonKind { FILLED, OUTLINE, DASHED, TEXT, LINK }

/** [QUIET] is second-level text, such as "Hide keypad". */
enum class ButtonTone { NORMAL, DANGER, QUIET }

@Composable
fun CgButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.FILLED,
    tone: ButtonTone = ButtonTone.NORMAL,
    small: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val look = buttonTone(kind, tone)
    val style = if (small || kind == ButtonKind.LINK) CgTheme.type.label else CgTheme.type.button
    ButtonBox(look, onClick, modifier, kind.minHeight(small), kind.sidePadding(small), enabled) {
        if (icon != null) Icon(icon, contentDescription = null, tint = look.content, modifier = Modifier.size(20.dp))
        Text(
            text = text,
            style = if (kind == ButtonKind.LINK) style.copy(textDecoration = TextDecoration.Underline) else style,
            color = look.content,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
@ReadOnlyComposable
private fun buttonTone(
    kind: ButtonKind,
    tone: ButtonTone,
): Tone {
    val colors = CgTheme.colors
    val accent =
        when (tone) {
            ButtonTone.NORMAL -> colors.ink
            ButtonTone.DANGER -> colors.danger
            ButtonTone.QUIET -> colors.ink2
        }
    val danger = tone == ButtonTone.DANGER
    val fill = if (danger) colors.danger else colors.primary
    val onFill = if (danger) colors.onDanger else colors.onPrimary
    val line = if (danger) colors.danger else colors.edge
    return when (kind) {
        ButtonKind.FILLED -> Tone(fill, onFill)
        ButtonKind.OUTLINE -> Tone(Color.Transparent, accent, line)
        ButtonKind.DASHED -> Tone(Color.Transparent, accent, accent, dashed = true)
        ButtonKind.TEXT, ButtonKind.LINK -> Tone(Color.Transparent, accent)
    }
}

private fun ButtonKind.minHeight(small: Boolean): Dp =
    when (this) {
        ButtonKind.FILLED -> if (small) 44.dp else 56.dp
        ButtonKind.OUTLINE, ButtonKind.DASHED -> if (small) 36.dp else 48.dp
        ButtonKind.TEXT, ButtonKind.LINK -> 44.dp
    }

private fun ButtonKind.sidePadding(small: Boolean): Dp =
    when (this) {
        ButtonKind.FILLED -> 24.dp
        ButtonKind.OUTLINE, ButtonKind.DASHED -> if (small) 14.dp else 24.dp
        ButtonKind.TEXT -> 16.dp
        ButtonKind.LINK -> 4.dp
    }

@Composable
private fun ButtonBox(
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier,
    minHeight: Dp,
    side: Dp,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clickableSurface(Round, tone.fill, onClick, enabled = enabled)
                .outline(tone, Round)
                .heightIn(min = minHeight)
                .padding(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Thin spam meter. Turns red at or above [threshold]. */
@Composable
fun ScoreBar(
    score: Int,
    modifier: Modifier = Modifier,
    threshold: Int = 70,
) {
    val fraction = score.coerceIn(0, 100) / 100f
    val fill = if (score >= threshold) CgTheme.colors.danger else CgTheme.colors.safe
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(Round)
                .background(CgTheme.colors.raised),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(fill),
        )
    }
}

/** The switch: a primary track when on. */
@Composable
fun CgToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CgTheme.colors
    val thumb by animateColorAsState(if (checked) colors.onPrimary else colors.ink2, tween(SELECT_MS), label = "thumb")
    val track by animateColorAsState(if (checked) colors.primary else colors.raised, tween(SELECT_MS), label = "track")
    val line by animateColorAsState(if (checked) colors.primary else colors.edge, tween(SELECT_MS), label = "line")
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors =
            SwitchDefaults.colors(
                checkedThumbColor = thumb,
                checkedTrackColor = track,
                checkedBorderColor = line,
                uncheckedThumbColor = thumb,
                uncheckedTrackColor = track,
                uncheckedBorderColor = line,
            ),
    )
}

/** One choice out of [options], such as Allow or Block. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CgTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(Round)
            .background(colors.raised)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        options.forEachIndexed { index, option ->
            val on = index == selected
            val target = if (on) colors.primary else Color.Transparent
            val fill by animateColorAsState(target, tween(SELECT_MS), label = "segment")
            val ink = if (on) colors.onPrimary else colors.ink2
            val content by animateColorAsState(ink, tween(SELECT_MS), label = "segmentText")
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                        .clip(Round)
                        .background(fill)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(index) })
                        .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(option, style = CgTheme.type.label, color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/** One tab of [CgTabBar]. */
data class CgTab(
    val label: String,
    val icon: ImageVector,
)

/** The bottom tab bar. The selected icon sits in a pill. */
@Composable
fun CgTabBar(
    tabs: List<CgTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(CgTheme.colors.paper)) {
        CgDivider()
        Row(Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets).selectableGroup()) {
            tabs.forEachIndexed { index, tab ->
                TabItem(tab, index == selected, { onSelect(index) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TabItem(
    tab: CgTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = CgTheme.colors
    val pill by animateFloatAsState(if (selected) 1f else 0f, tween(TAB_PILL_MS), label = "tabPill")
    val content = if (selected) colors.ink else colors.ink2
    Column(
        modifier = modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick).heightIn(min = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .clip(Round)
                    .background(colors.raised.copy(alpha = pill)),
            contentAlignment = Alignment.Center,
        ) {
            // The label under it names the tab.
            Icon(tab.icon, contentDescription = null, tint = content)
        }
        FontScaleCap(SMALL_FONT_CAP) {
            Text(tab.label, style = CgTheme.type.tabLabel, color = content, maxLines = 1, overflow = TextOverflow.Clip)
        }
    }
}

/**
 * One round button with a label under it: in a sheet or among the call controls. A disabled action is drawn dim and
 * takes no taps.
 */
data class SheetAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/** Draws [action]. [on] is the look of a call control that is switched on. */
@Composable
fun RoundAction(
    action: SheetAction,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    on: Boolean = false,
) {
    val colors = CgTheme.colors
    val fill =
        when {
            on -> colors.primary
            action.danger -> colors.dangerWash
            else -> colors.raised
        }
    val source = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .pressScale(source)
                .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
                .clickable(
                    interactionSource = source,
                    indication = null,
                    enabled = action.enabled,
                    role = Role.Button,
                    onClick = action.onClick,
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(fill)
                    .indication(source, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            Icon(action.icon, contentDescription = null, tint = contentOn(fill))
        }
        FontScaleCap(SMALL_FONT_CAP) {
            Text(action.label, style = CgTheme.type.label, color = colors.ink, textAlign = TextAlign.Center)
        }
    }
}

/** [actions] in one line. Each takes one of [columns] equal places. */
@Composable
fun ActionRow(
    actions: List<SheetAction>,
    modifier: Modifier = Modifier,
    columns: Int = actions.size,
) {
    Row(modifier.fillMaxWidth()) {
        actions.forEach { RoundAction(it, Modifier.weight(1f)) }
        repeat(columns - actions.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** The title of a sheet, then the number. */
@Composable
fun SheetHeader(
    title: String,
    modifier: Modifier = Modifier,
    number: String? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = CgTheme.type.titleL,
            color = CgTheme.colors.ink,
            maxLines = if (isLargeFont()) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (number != null) Text(number, style = CgTheme.type.number, color = CgTheme.colors.ink2)
    }
}

/**
 * Bottom-sheet content for one call or contact: the name and number, then [actions] in three columns, followed by
 * Edit, Share and, when [onDelete] is set, Delete. Place it inside [SheetOverlay] at the call site.
 */
@Composable
fun ActionSheet(
    name: String?,
    number: String,
    actions: List<SheetAction>,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    onShare: () -> Unit = {},
    onEdit: () -> Unit = {},
) {
    val all =
        actions +
            SheetAction("Edit", Icons.Filled.Edit, onClick = onEdit) +
            SheetAction("Share", Icons.Filled.Share, onClick = onShare) +
            listOfNotNull(onDelete?.let { SheetAction("Delete", Icons.Filled.Delete, danger = true, onClick = it) })
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = CgGutter, end = CgGutter, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SheetHeader(name ?: "Unknown number", Modifier.padding(bottom = 4.dp), number)
        all.chunked(ACTION_COLUMNS).forEach { ActionRow(it, columns = ACTION_COLUMNS) }
    }
}

/**
 * A bottom sheet over the whole window: the scrim (tap it to close) dims the status bar and the tab bar too, and
 * the panel slides up from the bottom of the screen. System Back closes it. The window stays until the panel has
 * slid out.
 */
@Composable
fun BoxScope.SheetOverlay(
    open: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = open
    if (!shown.currentState && !shown.targetState) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BareDialogWindow()
        val off = motionOff()
        val fade = if (off) MOTION_OFF_FADE_MS else SCRIM_FADE_MS
        val slide = spring(SHEET_DAMPING, SHEET_STIFFNESS, IntOffset.VisibilityThreshold)
        AnimatedVisibility(shown, Modifier.fillMaxSize(), EnterTransition.None, ExitTransition.None) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .matchParentSize()
                            .animateEnterExit(enter = fadeIn(tween(fade)), exit = fadeOut(tween(fade)))
                            .background(CgTheme.colors.scrim)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismiss,
                            ),
                )
                SheetPanel(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .statusBarsPadding()
                            .animateEnterExit(
                                enter = if (off) fadeIn(tween(fade)) else slideInVertically(slide) { it },
                                exit = if (off) fadeOut(tween(fade)) else slideOutVertically(slide) { it },
                            ),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun SheetPanel(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // A sheet taller than the screen scrolls, at every font size.
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(CgTheme.colors.island)
                // A tap on the panel stays on the panel and never reaches the scrim under it.
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(Round)
                    .background(CgTheme.colors.edge),
        )
        Spacer(Modifier.height(16.dp))
        content()
    }
}

/** A dialog card over the scrim: [title], [content], then [buttons] at the end. At a large font they stack. */
@Composable
fun CgDialog(
    title: String,
    onDismiss: () -> Unit,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BareDialogWindow()
        val off = motionOff()
        val progress = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            progress.animateTo(1f, if (off) tween(MOTION_OFF_FADE_MS) else tween(DIALOG_MS, easing = DialogEasing))
        }
        val dismiss by rememberUpdatedState(onDismiss)
        val scrim = CgTheme.colors.scrim
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(scrim, alpha = progress.value) }
                    .pointerInput(Unit) { detectTapGestures { dismiss() } }
                    .safeDrawingPadding()
                    // The margin shrinks with little room over the keyboard, so a field in the card shows whole.
                    .padding(horizontal = 24.dp, vertical = if (keyboardLeavesLittleRoom()) 4.dp else 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val grow =
                Modifier.graphicsLayer {
                    alpha = progress.value
                    val scale = if (off) 1f else DIALOG_START_SCALE + (1f - DIALOG_START_SCALE) * progress.value
                    scaleX = scale
                    scaleY = scale
                }
            DialogCard(title, buttons, grow, content)
        }
    }
}

/**
 * The window of a dialog or a sheet. The content draws the scrim, in the token colour, and the motion, so the window
 * adds neither. The system bars are clear: below Android 15 a window paints its own unless told not to.
 */
@Composable
@Suppress("DEPRECATION")
private fun BareDialogWindow() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    val night = isSystemInDarkTheme()
    SideEffect {
        window.setDimAmount(0f)
        window.setWindowAnimations(android.R.style.Animation)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.isAppearanceLightStatusBars = !night
        bars.isAppearanceLightNavigationBars = !night
    }
}

@Composable
private fun DialogCard(
    title: String,
    buttons: @Composable () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier =
            modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(CgTheme.colors.island)
                .border(1.dp, CgTheme.colors.hairline, shape)
                // A tap on the card stays in the card.
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
    ) {
        Text(title, style = CgTheme.type.titleL, color = CgTheme.colors.ink)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(24.dp))
        if (isLargeFont()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.End,
            ) { buttons() }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) { buttons() }
        }
    }
}

/** Two-button confirm: Cancel, and a danger text button that runs [onConfirm]. */
@Composable
fun CgConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    CgDialog(
        title = title,
        onDismiss = onDismiss,
        buttons = {
            CgButton("Cancel", onDismiss, kind = ButtonKind.TEXT)
            CgButton(confirmLabel, onConfirm, kind = ButtonKind.TEXT, tone = ButtonTone.DANGER)
        },
    ) {
        Text(body, style = CgTheme.type.body, color = CgTheme.colors.ink2)
    }
}

/** A drop-down menu of [CgMenuItem]s. Only a menu has a drop shadow. */
@Composable
fun CgMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier.widthIn(min = 200.dp),
        shape = RoundedCornerShape(12.dp),
        containerColor = CgTheme.colors.island,
        border = BorderStroke(1.dp, CgTheme.colors.edge),
        content = content,
    )
}

@Composable
fun CgMenuItem(
    text: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val color = if (danger) CgTheme.colors.danger else CgTheme.colors.ink
    DropdownMenuItem(
        text = { Text(text, style = CgTheme.type.rowTitle, color = color) },
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

/** What a list shows when it has no rows, with an optional [action] under the words. */
@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(start = CgGutter, end = CgGutter, top = 64.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = CgTheme.type.small, color = CgTheme.colors.ink2, textAlign = TextAlign.Center)
        action?.invoke()
    }
}
