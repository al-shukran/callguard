package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CallLog
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.data.CallLogEntry
import com.callguard.data.Direction
import com.callguard.identity.SourceKind
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.Routes
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real Recents tab on the JVM, over CallGuard's own call records and, when a test allows it, a stand-in
 * for the phone's call log. The SDK is pinned to 35, as in [HomeScreenTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class RecentsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val calls get() = CallGuardApp.graph(app).repos.calls

    @Before
    fun dropTheDemoCalls() {
        calls.clear()
    }

    @Test
    fun sheetActionsAreInOrderWithDeleteForACallThatCallGuardLogged() {
        log("Asha Rao", "+919876501011", "ALLOWED")
        openSheetOf("Asha Rao")

        assertEquals(SHEET_ACTIONS + "Delete", actionsInReadingOrder())
    }

    @Test
    fun aCallThatOnlyThePhoneLoggedHasNoDelete() {
        allowCallLog(name = "Ravi Iyer", number = "+919876501012", type = CallLog.Calls.INCOMING_TYPE)
        openSheetOf("Ravi Iyer")

        assertEquals(SHEET_ACTIONS, actionsInReadingOrder())
        compose.onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test
    fun rowsShowTheOutcomeInWordsThenTheSource() {
        log("Asha Rao", "+919876501011", "MISSED", SourceKind.LOCAL_CONTACT)
        log(null, "+919876501013", "OUTGOING")
        setRecents()
        waitFor("Asha Rao")

        val header = listOf("Recents", "2 calls today · 0 blocked", "TODAY")
        val rows = listOf("Unknown number", "Missed", "Outgoing", "Contact · High")
        (header + rows).forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun withoutCallLogAccessAndRowsItOffersToAllowIt() {
        setRecents()

        compose.onNodeWithText("Phone call history is off").assertIsDisplayed()
        compose.onNodeWithText("Allow call log").assertIsDisplayed()
        compose.onNodeWithText("No calls yet").assertDoesNotExist()
    }

    @Test
    fun withAccessAndNoCallsItSaysSo() {
        allowCallLog()
        setRecents()

        compose.onNodeWithText("No calls yet").assertIsDisplayed()
        compose.onNodeWithText("Allow call log").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenTheHeaderScrollsAndTheFirstAndLastRowShowInFull() = assertShortScreenRows()

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenAtTwiceTheTextSizeTheFirstAndLastRowShowInFull() {
        RuntimeEnvironment.setFontScale(2f)
        assertShortScreenRows()
    }

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenTheCallLogButtonOfAnEmptyListCanBeReached() = assertShortScreenEmptyList()

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenAtTwiceTheTextSizeTheCallLogButtonOfAnEmptyListCanBeReached() {
        RuntimeEnvironment.setFontScale(2f)
        assertShortScreenEmptyList()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun onATallerScreenTheHeaderStaysWhileTheRowsScroll() {
        logTwelve()
        setRecents()
        waitFor(HEADER)
        val subtitle = compose.onNodeWithText(HEADER)
        val top = subtitle.getBoundsInRoot().top

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Caller 12"))

        subtitle.assertIsDisplayed()
        assertEquals(top, subtitle.getBoundsInRoot().top)
    }

    /** Twelve calls, "Caller 01" the newest and so the first row. */
    private fun logTwelve() {
        (12 downTo 1).forEach {
            val id = "%02d".format(it)
            log("Caller $id", "+9198765011$id", "ALLOWED")
        }
    }

    private fun showShort() {
        compose.setContent {
            CallGuardTheme {
                AppNav(OpenRequest(Routes.RECENTS))
            }
        }
    }

    private fun assertShortScreenRows() {
        logTwelve()
        showShort()
        waitFor(HEADER)

        compose.assertReachableInList(hasText("Allow call log"))
        compose.assertReachableInList(hasText("Caller 12"))
        compose.onNodeWithText(HEADER).assertDoesNotExist()
        compose.assertReachableInList(hasText("Caller 01"))
    }

    private fun assertShortScreenEmptyList() {
        showShort()

        compose.assertReachableInList(hasText("Allow call log"))
    }

    private fun log(
        name: String?,
        number: String,
        outcome: String,
        source: SourceKind = SourceKind.NONE,
    ) {
        calls.add(
            CallLogEntry(
                number = number,
                name = name,
                source = source,
                direction = Direction.INCOMING,
                outcome = outcome,
                timestamp = System.currentTimeMillis(),
            ),
        )
    }

    /** Grants READ_CALL_LOG and puts a call log behind it, with one call when [number] is set. */
    private fun allowCallLog(
        name: String? = null,
        number: String? = null,
        type: Int = CallLog.Calls.INCOMING_TYPE,
    ) {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CALL_LOG)
        val provider = Robolectric.buildContentProvider(PhoneCallLog::class.java).create(CallLog.AUTHORITY).get()
        if (number != null) provider.row = arrayOf(number, name, type, System.currentTimeMillis(), 0L)
    }

    private fun setRecents() {
        compose.setContent {
            CallGuardTheme {
                RecentsScreen()
            }
        }
    }

    /** The rows are read off the main thread. */
    private fun waitFor(text: String) {
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openSheetOf(name: String) {
        setRecents()
        waitFor(name)
        compose.onNodeWithText(name).performTouchInput { longClick() }
        waitFor("Share")
    }

    /** The sheet's action labels that are on screen, top row first, each row from the start. */
    private fun actionsInReadingOrder(): List<String> {
        compose.waitForIdle()
        return (SHEET_ACTIONS + "Delete")
            .mapNotNull { label ->
                compose
                    .onAllNodes(hasText(label))
                    .fetchSemanticsNodes()
                    .singleOrNull()
                    ?.let { label to it.boundsInRoot }
            }.sortedWith(compareBy({ it.second.top }, { it.second.left }))
            .map { it.first }
    }

    /** The phone's call log, with the columns in the order the app asks for them. */
    class PhoneCallLog : ContentProvider() {
        var row: Array<Any?>? = null

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = MatrixCursor(projection).also { cursor -> row?.let(cursor::addRow) }

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
        const val SHORT = "w740dp-h360dp-xhdpi"
        const val HEADER = "12 calls today · 0 blocked"
        val SHEET_ACTIONS = listOf("Call", "Text", "Mark spam", "Block", "Allow", "Edit", "Share")
    }
}
