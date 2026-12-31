package com.callguard.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.test.core.app.ApplicationProvider
import com.callguard.MainActivity
import com.callguard.R
import com.callguard.call.InCallActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

/**
 * The colours and type styles of design/approved/2026-12-22-clear-air/spec.md, and what follows the system day and
 * night setting. The expected values are copied from the spec. The SDK is pinned to 35 for the reason in
 * HomeScreenTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun dayTokensMatchTheSpec() {
        val spec =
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

        assertEquals(spec, DayPalette)
    }

    @Test
    fun nightTokensMatchTheSpec() {
        val spec =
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

        assertEquals(spec, NightPalette)
    }

    @Test
    fun textPairsReadInDayAndNight() {
        for (palette in listOf(DayPalette, NightPalette)) {
            assertContrast(4.5f, textPairs(palette))
        }
    }

    @Test
    fun edgesShowInDayAndNight() {
        for (palette in listOf(DayPalette, NightPalette)) {
            assertContrast(
                3f,
                grounds(palette).map { (name, ground) -> Triple("edge on $name", palette.edge, ground) },
            )
        }
    }

    @Test
    fun themeFollowsTheSystemSettingWhileItRuns() {
        var night by mutableStateOf(false)
        var colors: CgPalette? = null
        var scheme: ColorScheme? = null
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current)
            configuration.uiMode = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                CallGuardTheme {
                    colors = CgTheme.colors
                    scheme = MaterialTheme.colorScheme
                }
            }
        }

        for ((isNight, palette) in listOf(false to DayPalette, true to NightPalette, false to DayPalette)) {
            night = isNight
            compose.waitForIdle()

            assertEquals(palette, colors)
            assertDialogMenuAndSwitchColours(palette, scheme!!)
        }
    }

    @Test
    @Config(qualifiers = "notnight")
    fun dayWindowIsDayPaper() {
        assertEquals(DayPalette.paper.toArgb(), windowBackground())
    }

    @Test
    @Config(qualifiers = "night")
    fun nightWindowIsNightPaper() {
        assertEquals(NightPalette.paper.toArgb(), windowBackground())
    }

    @Test
    @Config(qualifiers = "notnight")
    fun dayActivitiesDrawDarkIconsOnTheSystemBars() {
        assertDarkBarIcons(true)
    }

    @Test
    @Config(qualifiers = "night")
    fun nightActivitiesDrawLightIconsOnTheSystemBars() {
        assertDarkBarIcons(false)
    }

    @Test
    fun titleStylesAreWideArchivo() {
        val type = CgTheme.type

        assertStyles(
            R.font.archivo_variable,
            114f,
            listOf(
                Expected(type.display, 700, 32.0, 36, -0.035),
                Expected(type.callerName, 700, 34.0, 38, -0.035),
                Expected(type.titleL, 700, 20.0, 25, -0.02),
                Expected(type.rowTitle, 600, 15.0, 20),
                Expected(type.button, 600, 15.5, 20),
            ),
        )
    }

    @Test
    fun textStylesAreNarrowArchivo() {
        val type = CgTheme.type

        assertStyles(
            R.font.archivo_variable,
            92f,
            listOf(
                Expected(type.body, 400, 15.0, 22),
                Expected(type.small, 400, 13.0, 18),
                Expected(type.label, 600, 13.0, 18),
                Expected(type.tabLabel, 600, 12.0, 16),
                Expected(type.eyebrow, 600, 11.0, 14, 0.09),
                Expected(type.tag, 600, 11.0, 14),
            ),
        )
    }

    @Test
    fun numberStylesAreJetBrainsMono() {
        val type = CgTheme.type

        assertStyles(
            R.font.jetbrains_mono_variable,
            null,
            listOf(
                Expected(type.number, 500, 15.0, 20, -0.01),
                Expected(type.numberL, 500, 26.0, 32, -0.02),
                Expected(type.stat, 600, 28.0, 32, -0.03),
                Expected(type.time, 500, 12.0, 16),
                Expected(type.sourceTag, 500, 10.5, 14),
                Expected(type.keyDigit, 500, 30.0, 32),
                Expected(type.keyLetters, 500, 8.0, 10, 0.15),
                Expected(type.dtmfDigit, 500, 26.0, 28),
            ),
        )
    }

    private data class Expected(
        val style: TextStyle,
        val weight: Int,
        val size: Double,
        val line: Int,
        val tracking: Double = 0.0,
    )

    /** The size, line, tracking and weight of each style, and the font file and axes that draw it. */
    @OptIn(ExperimentalTextApi::class)
    private fun assertStyles(
        font: Int,
        width: Float?,
        expected: List<Expected>,
    ) {
        for (want in expected) {
            val style = want.style

            assertEquals(want.weight, style.fontWeight?.weight)
            assertEquals(want.size.sp, style.fontSize)
            assertEquals(want.line.sp, style.lineHeight)
            assertEquals(want.tracking.em, style.letterSpacing)

            val family = style.fontFamily as FontListFontFamily
            val face = family.fonts.filterIsInstance<ResourceFont>().single { it.weight == style.fontWeight }
            val axes = face.variationSettings.settings.associate { it.axisName to it.toVariationValue(null) }
            assertEquals(font, face.resId)
            assertEquals(want.weight.toFloat(), axes["wght"])
            assertEquals(width, axes["wdth"])
        }
    }

    private fun grounds(p: CgPalette) = listOf("paper" to p.paper, "island" to p.island, "raised" to p.raised)

    /** The text pairs of spec.md, "Accessibility". */
    private fun textPairs(palette: CgPalette): List<Triple<String, Color, Color>> =
        with(palette) {
            val pendingBubble = primary.copy(alpha = 0.72f).compositeOver(paper)
            val sentLinkAddress = onPrimary.copy(alpha = 0.75f).compositeOver(primary)
            grounds(this).flatMap { (name, ground) ->
                listOf(
                    Triple("ink on $name", ink, ground),
                    Triple("ink2 on $name", ink2, ground),
                    Triple("safe on $name", safe, ground),
                )
            } +
                listOf(
                    Triple("ink2 on dangerWash", ink2, dangerWash),
                    Triple("onPrimary on primary", onPrimary, primary),
                    Triple("onPrimary on a pending bubble", onPrimary, pendingBubble),
                    Triple("sent link address on primary", sentLinkAddress, primary),
                    Triple("danger on paper", danger, paper),
                    Triple("danger on island", danger, island),
                    Triple("danger on dangerWash", danger, dangerWash),
                    Triple("onDanger on danger", onDanger, danger),
                    Triple("safe on safeWash", safe, safeWash),
                    Triple("caution on paper", caution, paper),
                    Triple("caution on cautionWash", caution, cautionWash),
                )
        }

    private fun assertContrast(
        minimum: Float,
        pairs: List<Triple<String, Color, Color>>,
    ) {
        for ((name, front, back) in pairs) {
            val lighter = max(front.luminance(), back.luminance())
            val darker = min(front.luminance(), back.luminance())
            val ratio = (lighter + 0.05f) / (darker + 0.05f)

            assertTrue("$name is $ratio on $back", ratio >= minimum)
        }
    }

    /** The Material roles that AlertDialog, DropdownMenu and Switch read. */
    private fun assertDialogMenuAndSwitchColours(
        palette: CgPalette,
        scheme: ColorScheme,
    ) {
        assertEquals(palette.island, scheme.surfaceContainerHigh)
        assertEquals(palette.island, scheme.surfaceContainer)
        assertEquals(palette.ink, scheme.onSurface)
        assertEquals(palette.ink2, scheme.onSurfaceVariant)
        assertEquals(palette.primary, scheme.primary)
        assertEquals(palette.onPrimary, scheme.onPrimary)
        assertEquals(palette.raised, scheme.surfaceContainerHighest)
        assertEquals(palette.edge, scheme.outline)
    }

    private fun windowBackground(): Int {
        val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext<Context>(), R.style.Theme_CallGuard)
        val value = TypedValue()
        context.theme.resolveAttribute(android.R.attr.windowBackground, value, true)
        return value.data
    }

    private fun assertDarkBarIcons(dark: Boolean) {
        for (activity in listOf(MainActivity::class.java, InCallActivity::class.java)) {
            Robolectric.buildActivity(activity).setup().use {
                val window = it.get().window
                val bars = WindowCompat.getInsetsController(window, window.decorView)

                assertEquals("${activity.simpleName} status bar", dark, bars.isAppearanceLightStatusBars)
                assertEquals("${activity.simpleName} navigation bar", dark, bars.isAppearanceLightNavigationBars)
            }
        }
    }
}
