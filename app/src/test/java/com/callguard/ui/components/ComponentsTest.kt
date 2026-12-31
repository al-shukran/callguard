package com.callguard.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
