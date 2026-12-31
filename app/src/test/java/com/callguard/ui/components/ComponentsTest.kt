package com.callguard.ui.components

import android.graphics.Color
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.callguard.ui.call.assertReachable
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** The shared parts show words as their caller wrote them. Only section labels and initials are capitals. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class ComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun rowsHeadingsAndPillsKeepTheirLetterCase() {
        compose.setContent {
            CallGuardTheme {
                Column {
                    DotHeading("Recents")
                    MonoRow(title = "Asha Rao", subtitle = "Mobile")
                    CgPill("Call back")
                    RedPill("+ Add contact", filled = false, dashed = true, onClick = {})
                    SourceChip("Contact", "High")
                }
            }
        }

        listOf("Recents", "Asha Rao", "Mobile", "Call back", "+ Add contact", "Contact · High").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun outcomeTagsShowWordsForStoredOutcomes() {
        compose.setContent {
            CallGuardTheme {
                Column {
                    listOf("ALLOWED", "SILENCED", "BLOCKED").forEach { OutcomeTag(it) }
                }
            }
        }

        listOf("Allowed", "Silenced", "Blocked").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun sectionLabelsStayCapitals() {
        compose.setContent {
            CallGuardTheme {
                SectionLetter("Yesterday")
            }
        }

        compose.onNodeWithText("YESTERDAY").assertIsDisplayed()
    }

    @Test
    fun sheetActionsAreNotCapitals() {
        compose.setContent {
            CallGuardTheme {
                ActionSheet(
                    name = "Asha Rao",
                    number = "+91 98765 01234",
                    actions = listOf(SheetAction("Call", Icons.Filled.Call) {}),
                    onDelete = {},
                )
            }
        }

        listOf("Asha Rao", "Call", "Edit", "Share", "Delete").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun theConfirmDialogSaysCancelInSentenceCase() {
        compose.setContent {
            CallGuardTheme {
                CgConfirmDialog("Delete Contact?", "Asha Rao", "Delete", onConfirm = {}, onDismiss = {})
            }
        }

        listOf("Delete Contact?", "Cancel", "Delete").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun theSheetCoversTheWindowAndATapOnItsPanelDoesNotCloseIt() {
        var open by mutableStateOf(true)
        var dismissed = 0
        compose.setContent {
            CallGuardTheme {
                // A screen smaller than the window, as one above the tab bar is.
                Box(Modifier.size(200.dp)) {
                    SheetOverlay(open = open, onDismiss = { dismissed++ }) { Text("Panel") }
                }
            }
        }

        compose.onNode(isDialog()).assertWidthIsAtLeast(411.dp).assertHeightIsAtLeast(891.dp)
        compose.onNodeWithText("Panel").performClick()
        compose.runOnIdle { assertEquals(0, dismissed) }
        compose.onNode(isDialog()).performTouchInput { click(Offset(1f, 1f)) }
        compose.runOnIdle { assertEquals(1, dismissed) }
        compose.runOnIdle {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        compose.runOnIdle { assertEquals(2, dismissed) }

        open = false
        compose.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    @Suppress("DEPRECATION")
    fun theSheetWindowPaintsNothingOnTheSystemBars() {
        compose.setContent {
            CallGuardTheme {
                Box { SheetOverlay(open = true, onDismiss = {}) { Text("Panel") } }
            }
        }

        compose.runOnIdle {
            val window = checkNotNull(ShadowDialog.getLatestDialog().window)
            assertEquals(
                listOf(Color.TRANSPARENT, Color.TRANSPARENT, false, false),
                listOf(
                    window.statusBarColor,
                    window.navigationBarColor,
                    window.isStatusBarContrastEnforced,
                    window.isNavigationBarContrastEnforced,
                ),
            )
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            assertTrue(bars.isAppearanceLightStatusBars)
        }
    }

    @Test
    @Config(qualifiers = "w740dp-h360dp-xhdpi")
    fun sheetActionsOnAShortScreenScrollIntoView() {
        compose.setContent {
            CallGuardTheme {
                Box {
                    SheetOverlay(open = true, onDismiss = {}) {
                        ActionSheet(
                            name = "Asha Rao",
                            number = "+91 98765 01234",
                            actions =
                                listOf(
                                    SheetAction("Call", Icons.Filled.Call) {},
                                    SheetAction("Text", Icons.Filled.Call) {},
                                    SheetAction("Mark spam", Icons.Filled.Call) {},
                                    SheetAction("Block", Icons.Filled.Call, danger = true) {},
                                ),
                            onDelete = {},
                        )
                    }
                }
            }
        }

        compose.assertReachable(hasText("Share"))
        compose.assertReachable(hasText("Delete"))
    }
}
