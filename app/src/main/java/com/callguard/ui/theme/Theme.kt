package com.callguard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.callguard.R

/**
 * The Clear Air colour tokens (design/approved/2026-12-22-clear-air/spec.md, "Colour"): [DayPalette] and
 * [NightPalette]. Composable code reads the one for the system setting as [CgTheme.colors]. Code outside composition
 * (draw code, plain views) takes a colour from composable code or picks a palette itself.
 */
@Immutable
data class CgPalette(
    /** Screen background. */
    val paper: Color,
    /** Cards, sheets, dialogs, menus, select bars. */
    val island: Color,
    /** Chips, fields, avatars, keys, round buttons. */
    val raised: Color,
    /** Card borders and dividers. */
    val hairline: Color,
    /** Main text and icons. */
    val ink: Color,
    /** Second text, hints, quiet tags. */
    val ink2: Color,
    /** Disabled and decoration only. Never for text that must be read. */
    val ink3: Color,
    /** Borders of outline buttons, switches and fields. */
    val edge: Color,
    /** Filled buttons, selected chips. */
    val primary: Color,
    /** Text on [primary]. */
    val onPrimary: Color,
    /** Tab line, caret, letter dot, selected bubble line. Never text. */
    val spark: Color,
    /** Warning text. */
    val caution: Color,
    /** Warning background. */
    val cautionWash: Color,
    /** Saved contact, granted, on call, links. */
    val safe: Color,
    /** Safe tag background. */
    val safeWash: Color,
    /** Spam, block, delete, missed, errors. */
    val danger: Color,
    /** Danger tag and spam background. */
    val dangerWash: Color,
    /** Text on [danger]. */
    val onDanger: Color,
    /** Behind sheets and dialogs. */
    val scrim: Color,
)

val DayPalette =
    CgPalette(
        paper = Color(0xFFFBF6EC),
        island = Color(0xFFFFFDF8),
        raised = Color(0xFFF2ECE0),
        hairline = Color(0xFFE6DDCC),
        ink = Color(0xFF2B2530),
        ink2 = Color(0xFF665E6B),
        ink3 = Color(0xFF8E8692),
        edge = Color(0xFF8B838F),
        primary = Color(0xFF2B2530),
        onPrimary = Color(0xFFFBF6EC),
        spark = Color(0xFFF2A14A),
        caution = Color(0xFF94500C),
        cautionWash = Color(0xFFFAE8D2),
        safe = Color(0xFF2A56A8),
        safeWash = Color(0xFFE3EAF6),
        danger = Color(0xFFB3261E),
        dangerWash = Color(0xFFF8E1DE),
        onDanger = Color(0xFFFFFDF8),
        scrim = Color(0xFF2B2530).copy(alpha = 0.34f),
    )

val NightPalette =
    CgPalette(
        paper = Color(0xFF151317),
        island = Color(0xFF1F1C22),
        raised = Color(0xFF2A262E),
        hairline = Color(0xFF36313B),
        ink = Color(0xFFF5EFE4),
        ink2 = Color(0xFFABA3AE),
        ink3 = Color(0xFF8A828D),
        edge = Color(0xFF8A828D),
        primary = Color(0xFFFBF6EC),
        onPrimary = Color(0xFF2B2530),
        spark = Color(0xFFF2A14A),
        caution = Color(0xFFF2A14A),
        cautionWash = Color(0xFF382A1F),
        safe = Color(0xFF8DBBFF),
        safeWash = Color(0xFF1E2A3D),
        danger = Color(0xFFFF8A80),
        dangerWash = Color(0xFF3A1F22),
        onDanger = Color(0xFF2B2530),
        scrim = Color(0xFF050406).copy(alpha = 0.58f),
    )

private val LocalCgPalette = staticCompositionLocalOf { DayPalette }

/** The tokens of the theme. [CallGuardTheme] sets the colours. */
object CgTheme {
    val colors: CgPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCgPalette.current

    val type = CgTypeStyles
}

/**
 * The old colour names, each mapped to a token by spec.md, "Old colour names". Screens that are not yet redesigned use
 * them. New code uses [CgTheme.colors].
 */
object CgColors {
    val Black: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.paper

    /** Keys and chips. */
    val Surface: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.raised

    /** Pills, avatars and fields. A sheet or menu takes [CgPalette.island] instead. */
    val SurfaceHigh: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.raised

    val Divider: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.hairline

    val Red: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.danger

    val White: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.ink

    val TextDim: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.ink2

    /** Mostly text, so it stays readable. A line takes [CgPalette.edge], a disabled part [CgPalette.ink3]. */
    val TextFaint: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.ink2

    val Green: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.safe

    val Amber: Color
        @Composable
        @ReadOnlyComposable
        get() = CgTheme.colors.caution
}

/** Dot-matrix display face for names, numbers, and headings. */
val DotFont =
    FontFamily(
        Font(R.font.doto_bold, FontWeight.Bold),
        Font(R.font.doto_black, FontWeight.Black),
    )

/** Monospaced face for list rows and labels (set in caps with wide tracking). */
val MonoFont =
    FontFamily(
        Font(R.font.space_mono_regular, FontWeight.Normal),
        Font(R.font.space_mono_bold, FontWeight.Bold),
    )

object CgType {
    val DisplayXL = TextStyle(fontFamily = DotFont, fontWeight = FontWeight.Black, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = 2.sp)
    val Display = TextStyle(fontFamily = DotFont, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = 1.sp)
    val Title = TextStyle(fontFamily = DotFont, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = 1.sp)
    val Row = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, letterSpacing = 2.sp)
    val RowSub = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, letterSpacing = 1.sp)
    val Label = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
}

/** Archivo with its `wdth` axis at [width], in each weight the styles use. */
@OptIn(ExperimentalTextApi::class)
private fun archivo(width: Float): FontFamily =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
            Font(
                R.font.archivo_variable,
                weight,
                variationSettings = FontVariation.Settings(weight, FontStyle.Normal, FontVariation.width(width)),
            )
        },
    )

private val ArchivoWide = archivo(width = 114f)
private val ArchivoText = archivo(width = 92f)

@OptIn(ExperimentalTextApi::class)
private val JetBrainsMono =
    FontFamily(
        listOf(FontWeight.Medium, FontWeight.SemiBold).map { weight ->
            Font(
                R.font.jetbrains_mono_variable,
                weight,
                variationSettings = FontVariation.Settings(weight, FontStyle.Normal),
            )
        },
    )

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: TextUnit,
    line: TextUnit,
    tracking: Double = 0.0,
) = TextStyle(fontFamily = family, fontWeight = weight, fontSize = size, lineHeight = line, letterSpacing = tracking.em)

/**
 * The type styles of spec.md, "Type", read as [CgTheme.type]. Sizes and line heights are in sp, tracking is in em. A
 * style sets no colour. [eyebrow] and [keyLetters] are for capital letters, so the caller passes the text in capitals.
 * The caps of spec.md, "Large font", are the caller's job too.
 */
object CgTypeStyles {
    /** Screen titles. */
    val display = style(ArchivoWide, FontWeight.Bold, 32.sp, 36.sp, -0.035)

    /** Name on a call screen. */
    val callerName = style(ArchivoWide, FontWeight.Bold, 34.sp, 38.sp, -0.035)

    /** Top bar, sheet and dialog titles. */
    val titleL = style(ArchivoWide, FontWeight.Bold, 20.sp, 25.sp, -0.02)

    /** Row titles, setting names. */
    val rowTitle = style(ArchivoWide, FontWeight.SemiBold, 15.sp, 20.sp)

    /** Large buttons. */
    val button = style(ArchivoWide, FontWeight.SemiBold, 15.5.sp, 20.sp)

    /** Bubble text, fields. */
    val body = style(ArchivoText, FontWeight.Normal, 15.sp, 22.sp)

    /** Second lines. */
    val small = style(ArchivoText, FontWeight.Normal, 13.sp, 18.sp)

    /** Chips, small buttons, large tags. */
    val label = style(ArchivoText, FontWeight.SemiBold, 13.sp, 18.sp)

    /** Tab bar. */
    val tabLabel = style(ArchivoText, FontWeight.SemiBold, 12.sp, 16.sp)

    /** Section labels, in capitals. */
    val eyebrow = style(ArchivoText, FontWeight.SemiBold, 11.sp, 14.sp, 0.09)

    /** Tags. */
    val tag = style(ArchivoText, FontWeight.SemiBold, 11.sp, 14.sp)

    /** Phone numbers. */
    val number = style(JetBrainsMono, FontWeight.Medium, 15.sp, 20.sp, -0.01)

    /** Typed number, call timer. */
    val numberL = style(JetBrainsMono, FontWeight.Medium, 26.sp, 32.sp, -0.02)

    /** Today counts. */
    val stat = style(JetBrainsMono, FontWeight.SemiBold, 28.sp, 32.sp, -0.03)

    /** Times, counters, links. */
    val time = style(JetBrainsMono, FontWeight.Medium, 12.sp, 16.sp)

    /** Source tags in lists. */
    val sourceTag = style(JetBrainsMono, FontWeight.Medium, 10.5.sp, 14.sp)

    /** Keypad digits. */
    val keyDigit = style(JetBrainsMono, FontWeight.Medium, 30.sp, 32.sp)

    /** Keypad letters, in capitals. */
    val keyLetters = style(JetBrainsMono, FontWeight.Medium, 8.sp, 10.sp, 0.15)

    /** In-call and New Call keys. */
    val dtmfDigit = style(JetBrainsMono, FontWeight.Medium, 26.sp, 28.sp)
}

/**
 * The Material colours from the tokens, so that dialogs, menus, switches and fields follow the theme too. Every role
 * that a Material component reads is set, so none keeps a colour of the Material baseline.
 */
private fun CgPalette.toColorScheme(base: ColorScheme): ColorScheme =
    base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = raised,
        onPrimaryContainer = ink,
        inversePrimary = onPrimary,
        secondary = danger,
        onSecondary = onDanger,
        secondaryContainer = raised,
        onSecondaryContainer = ink,
        tertiary = safe,
        onTertiary = island,
        tertiaryContainer = safeWash,
        onTertiaryContainer = safe,
        background = paper,
        onBackground = ink,
        surface = paper,
        onSurface = ink,
        surfaceVariant = raised,
        onSurfaceVariant = ink2,
        surfaceTint = paper,
        inverseSurface = ink,
        inverseOnSurface = paper,
        error = danger,
        onError = onDanger,
        errorContainer = dangerWash,
        onErrorContainer = danger,
        outline = edge,
        outlineVariant = hairline,
        scrim = scrim,
        surfaceBright = island,
        surfaceDim = paper,
        surfaceContainerLowest = paper,
        surfaceContainerLow = island,
        surfaceContainer = island,
        surfaceContainerHigh = island,
        surfaceContainerHighest = raised,
    )

private val DayScheme = DayPalette.toColorScheme(lightColorScheme())
private val NightScheme = NightPalette.toColorScheme(darkColorScheme())

/** The app theme. Day or night follows the system setting. */
@Composable
fun CallGuardTheme(content: @Composable () -> Unit) {
    val night = isSystemInDarkTheme()
    CompositionLocalProvider(LocalCgPalette provides if (night) NightPalette else DayPalette) {
        MaterialTheme(colorScheme = if (night) NightScheme else DayScheme, typography = Typography(), content = content)
    }
}
