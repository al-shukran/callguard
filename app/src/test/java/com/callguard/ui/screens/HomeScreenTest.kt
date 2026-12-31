package com.callguard.ui.screens

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.spam.classify.SmsKind
import com.callguard.ui.AppNav
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real GUARD screen on the JVM. HomeScreen reads its state from the application graph, so this runs against
 * the real [com.callguard.CallGuardApp] that Robolectric builds from the debug manifest.
 *
 * The SDK is pinned to 35: on the app's target SDK 37, Robolectric's application frame reflects into JDK-internal
 * packages that JDK 17+ does not export, and the Compose test rule cannot start. The window is pinned to a phone-sized
 * screen so the sections below the fold can be scrolled to instead of being clipped away.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun guardScreenShowsStatusAndEverySettingInOneScroll() {
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }

        // Above the fold: the title and the protection status card. The settings section with the same label sits
        // lower on the screen, so the status card is the first match.
        compose.onNodeWithText("CallGuard").assertIsDisplayed()
        compose.onAllNodesWithText("PROTECTION")[0].assertIsDisplayed()
        // The separate Settings entry is gone, so no gear icon is left in the header.
        compose.onNodeWithContentDescription("Settings").assertDoesNotExist()

        // Under the status card: today's counts and the last identified callers, before the settings.
        compose.onNodeWithText("TODAY").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("LAST IDENTIFIED").performScrollTo().assertIsDisplayed()

        // Below them, on the same scroll: the settings sections, the lists row and the debug preview.
        compose.onNodeWithText("Silence Mode").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Ignore Mode").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Allow / Block Lists").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("PERMISSIONS").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Preview Call").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tabLabelsAreNotCapitals() {
        compose.setContent {
            CallGuardTheme {
                AppNav()
            }
        }

        // Without the dialer role the app starts on GUARD.
        compose.onNodeWithText("Guard").assertIsSelected()
        // Guard has rows with a tab's word, such as Contacts, so only the tab is matched.
        listOf("Keypad", "Recents", "Messages", "Contacts").forEach {
            compose.onNode(hasText(it) and isSelectable()).assertIsDisplayed().assertIsNotSelected()
        }
    }

    @Test
    fun protectionCardCountsEveryOpenRow() {
        val store = CallGuardApp.graph(ApplicationProvider.getApplicationContext<Context>()).settingsStore
        store.update { it.copy(contactsOnly = true) }
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }

        compose.onNodeWithText("3 to set up").assertIsDisplayed()
        compose.onNodeWithText("Action needed").assertIsDisplayed()
    }

    @Test
    fun dataButtonsAskBeforeTheyClear() {
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }
        compose.onNodeWithText("Export All Data, Including Texts").performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Clear Cache & Logs").performScrollTo().performClick()
        compose.onNodeWithText("Clear Cache & Logs?").assertIsDisplayed()
        compose
            .onNodeWithText("Call and message logs and learned names go. Your lists, spam marks and settings stay.")
            .assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithText("Reset All").performScrollTo().performClick()
        compose.onNodeWithText("Reset All?").assertIsDisplayed()
        compose
            .onNodeWithText(
                "Lists and settings go back to defaults. Logs and learned names are cleared. Your spam marks stay.",
            ).assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Reset All?").assertDoesNotExist()
    }

    // Native graphics measure real text, so a cut label shows.
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "w360dp-h740dp")
    fun longSectionLabelWrapsAtALargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }

        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("IDENTITY SOURCES · ORDER")
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        val label = layouts.single()
        assertFalse("section label is cut", label.isLineEllipsized(label.lineCount - 1))
    }

    @Test
    fun listsRowOpensTheListsScreen() {
        var opened = false
        compose.setContent {
            CallGuardTheme {
                HomeScreen(onOpenLists = { opened = true })
            }
        }

        compose.onNodeWithText("Allow / Block Lists").performScrollTo().performClick()

        assertTrue(opened)
    }

    @Test
    fun guardScreenShowsTextsThatRingWithARowPerKind() {
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }

        compose.onNodeWithText("TEXTS THAT RING").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Promotions").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Banks & Investments").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun tappingAKindRowTurnsThatKindOnAndOff() {
        val store = CallGuardApp.graph(ApplicationProvider.getApplicationContext<Context>()).settingsStore
        compose.setContent {
            CallGuardTheme {
                HomeScreen()
            }
        }
        assertFalse(SmsKind.PROMOTIONAL in store.settings.value.ringKinds)

        compose.onNodeWithText("Promotions").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue(SmsKind.PROMOTIONAL in store.settings.value.ringKinds)

        compose.onNodeWithText("Promotions").performScrollTo().performClick()
        compose.waitForIdle()
        assertFalse(SmsKind.PROMOTIONAL in store.settings.value.ringKinds)
    }
}
