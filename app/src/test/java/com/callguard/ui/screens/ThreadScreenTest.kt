package com.callguard.ui.screens

import android.Manifest
import android.content.ClipboardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.messaging.SmsType
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

private const val NUMBER = "+919876501234"
private const val RECEIVED = "Are we still on for Saturday?"
private const val FAILED = "Running late, start without me"

/** The thread on the JVM, over a fake SMS provider. The SDK is pinned to 35 for the reason in HomeScreenTest. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class ThreadScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<CallGuardApp>()
    private lateinit var sms: FakeSms

    @Before
    fun openThread() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS)
        sms = Robolectric.buildContentProvider(FakeSms::class.java).create("sms").get()
        compose.setContent {
            CallGuardTheme {
                ThreadScreen(number = NUMBER, onBack = {})
            }
        }
        compose.waitUntil { compose.onAllNodesWithText(FAILED).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun longPressShowsTheSelectionBarAndNoMenu() {
        longPress(RECEIVED)

        compose.onNodeWithText("1 selected").assertIsDisplayed()
        listOf("Done", "Copy", "Delete").forEach { compose.onNodeWithContentDescription(it).assertIsDisplayed() }
        compose.onNodeWithContentDescription("Resend").assertDoesNotExist()
        // A menu item is a text; the bar has icons only.
        listOf("Copy", "Resend", "Delete").forEach {
            compose.onNodeWithText(it, ignoreCase = true).assertDoesNotExist()
        }
    }

    @Test
    fun moreMenuStillOpens() {
        compose.onNodeWithContentDescription("More").performClick()

        compose.onNodeWithText("Allow Sender").assertIsDisplayed()
        compose.onNodeWithText("Block Sender").assertIsDisplayed()
    }

    @Test
    fun anotherLongPressMovesTheSelection() {
        longPress(RECEIVED)
        longPress(FAILED)

        compose.onNodeWithText("1 selected").assertIsDisplayed()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
        compose.onNode(isSelected()).assert(hasAnyDescendant(hasText(FAILED)))
        compose.onNodeWithContentDescription("Resend").assertIsDisplayed()

        compose.onNodeWithContentDescription("Copy").performClick()

        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip
        assertEquals(FAILED, clip?.getItemAt(0)?.text.toString())
        compose.onNodeWithText("1 selected").assertDoesNotExist()
    }

    @Test
    fun deleteRemovesTheSelectedText() {
        longPress(FAILED)

        compose.onNodeWithContentDescription("Delete").performClick()

        compose.waitUntil { sms.deleted.isNotEmpty() }
        assertEquals(listOf("2"), sms.deleted)
    }

    @Test
    fun closeAndSystemBackEndTheSelection() {
        longPress(RECEIVED)
        compose.onNodeWithContentDescription("Done").performClick()
        compose.onNodeWithText("1 selected").assertDoesNotExist()

        longPress(RECEIVED)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("1 selected").assertDoesNotExist()
        compose.onNodeWithContentDescription("More").assertIsDisplayed()
    }

    @Test
    fun counterShowsOnlyWhenThereIsText() {
        compose.onNodeWithText("left · 1 part", substring = true).assertDoesNotExist()

        compose.onNode(hasSetTextAction()).performTextInput("Hi")

        compose.onNodeWithText("left · 1 part", substring = true).assertIsDisplayed()
    }

    private fun longPress(text: String) = compose.onNodeWithText(text).performTouchInput { longClick() }

    /** One received and one failed text. Records the ids that are deleted. */
    class FakeSms : ContentProvider() {
        val deleted = mutableListOf<String>()

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            val cursor =
                MatrixCursor(
                    arrayOf(
                        Telephony.Sms._ID,
                        Telephony.Sms.THREAD_ID,
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE,
                        Telephony.Sms.TYPE,
                        Telephony.Sms.READ,
                    ),
                )
            val now = System.currentTimeMillis()
            cursor.addRow(arrayOf<Any>(1L, 1L, NUMBER, RECEIVED, now - 1, SmsType.INBOX, 1))
            cursor.addRow(arrayOf<Any>(2L, 1L, NUMBER, FAILED, now, SmsType.FAILED, 1))
            return cursor
        }

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int {
            deleted += selectionArgs.orEmpty()
            return 1
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }
}
