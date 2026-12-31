package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.Routes
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.components.MonoRow
import com.callguard.ui.listTimeLabel
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

private const val FIRST_E164 = "+919876509001"
private const val SECOND_E164 = "+919876509002"
private const val FIRST = "+91 98765 09001"
private const val SECOND = "+91 98765 09002"
private const val WAIT_MS = 5_000L

private const val SHORT = "w740dp-h360dp-xhdpi"
private const val LAST_ID = 14L
private val BAR = listOf("Mark read", "Block", "Delete", "More")
private val MORE = listOf("Allow sender", "Move to inbox", "Mark as spam", "Not spam")

/** One text in [FakeSmsProvider]. */
class FakeText(
    val id: Long,
    val address: String,
    val body: String,
    val date: Long,
    var read: Boolean = false,
)

/** Stands in for the system SMS provider. It knows the reads, updates and deletes that the Messages list makes. */
class FakeSmsProvider : ContentProvider() {
    val texts = mutableListOf<FakeText>()

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor {
        val columns = requireNotNull(projection)
        val cursor = MatrixCursor(columns)
        texts.toList().forEach { text ->
            val values =
                mapOf<String, Any>(
                    Telephony.Sms._ID to text.id,
                    Telephony.Sms.THREAD_ID to text.id,
                    Telephony.Sms.ADDRESS to text.address,
                    Telephony.Sms.BODY to text.body,
                    Telephony.Sms.DATE to text.date,
                    Telephony.Sms.TYPE to Telephony.Sms.MESSAGE_TYPE_INBOX,
                    Telephony.Sms.READ to if (text.read) 1 else 0,
                )
            cursor.addRow(columns.map { values[it] })
        }
        return cursor
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        val ids = idsIn(selection)
        texts.filter { it.id in ids }.forEach { it.read = true }
        return ids.size
    }

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<String>?,
    ): Int {
        val ids = idsIn(selection)
        texts.removeAll { it.id in ids }
        return ids.size
    }

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun getType(uri: Uri): String? = null

    private fun idsIn(selection: String?): Set<Long> =
        selection
            .orEmpty()
            .substringAfter('(')
            .substringBefore(')')
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()
}

/**
 * Select mode of the real Messages screen, over a fake SMS provider. The SDK is pinned to 35 for the reason in
 * HomeScreenTest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MessagesSelectModeTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val graph get() = CallGuardApp.graph(app)
    private val sent = System.currentTimeMillis() - 1_000
    private lateinit var sms: FakeSmsProvider

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS)
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_SMS)
        sms = Robolectric.buildContentProvider(FakeSmsProvider::class.java).create("sms").get()
        sms.texts += FakeText(1, FIRST_E164, "Are we still on for Saturday?", sent)
        sms.texts += FakeText(2, SECOND_E164, "Cab is at the gate", sent - 1)
    }

    @Test
    fun theBarHasFourActionsAndTheSpamOnesComeAfterMore() {
        showSelecting()
        compose.onNodeWithText(FIRST).performClick()

        assertEquals(BAR, barActions())
        MORE.forEach { compose.onNodeWithText(it).assertDoesNotExist() }

        compose.onNodeWithText("More").performClick()

        listOf("Allow sender", "Mark as spam", "Not spam").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        compose.onNodeWithText("Move to inbox").assertDoesNotExist()
    }

    @Test
    fun theTopBarTakesThePlaceOfTitleAndSearchAndTheSearchStays() {
        show()
        compose.onNode(hasSetTextAction()).performTextInput("Saturday")
        compose.onNodeWithText("Select").performClick()

        compose.onNodeWithContentDescription("Done").assertIsDisplayed()
        compose.onNodeWithText("0 selected").assertIsDisplayed()
        compose.onNodeWithText("Messages").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithText("From contacts", substring = true).assertDoesNotExist()
        compose.onNodeWithText(SECOND).assertDoesNotExist()

        compose.onNodeWithText("Select all").performClick()
        compose.onNodeWithText("1 selected").assertIsDisplayed()
        compose.onNodeWithContentDescription("Done").performClick()

        compose.onNodeWithText("Messages").assertIsDisplayed()
        compose.onNodeWithText("Saturday").assertIsDisplayed()
        compose.onNodeWithText("1 selected").assertDoesNotExist()
    }

    @Test
    fun aListLongEnoughToScrollShowsTheTitleAgainAfterDone() {
        (3L..20L).forEach { sms.texts += FakeText(it, "+91987650${9100 + it}", "See you there", sent - it) }
        showSelecting()

        compose.onNodeWithContentDescription("Done").performClick()

        compose.onNodeWithText("Messages").assertIsDisplayed()
    }

    @Test
    fun systemBackEndsSelectMode() {
        showSelecting()
        compose.onNodeWithText("0 selected").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("0 selected").assertDoesNotExist()
        compose.onNodeWithText("Messages").assertIsDisplayed()
    }

    @Test
    fun everyRowShowsACircleBeforeItsAvatar() {
        showSelecting()

        val marks = compose.onAllNodesWithTag("selection-mark", useUnmergedTree = true)
        marks.assertCountEquals(2)
        val avatar = compose.onAllNodesWithText("??", useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertTrue(marks[0].fetchSemanticsNode().boundsInRoot.right < avatar.left)
    }

    @Test
    fun withNothingPickedAllFourAreDisabled() {
        showSelecting()

        BAR.forEach { compose.onNodeWithText(it).assertIsNotEnabled().performClick() }

        MORE.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("Texts leave this phone", substring = true).assertDoesNotExist()
        assertTrue(
            graph.settingsStore.settings.value.blockList
                .isEmpty(),
        )
    }

    @Test
    fun deleteAsksFirst() {
        showSelecting()
        compose.onNodeWithText(FIRST).performClick()
        compose.onNodeWithText("Delete").performClick()

        compose.onNodeWithText("Delete 1 conversation? Texts leave this phone.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(2, sms.texts.size)

        compose.onNodeWithText(SECOND).performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete 2 conversations? Texts leave this phone.").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        compose.waitUntil(WAIT_MS) { sms.texts.isEmpty() }
        compose.onNodeWithText("2 selected").assertDoesNotExist()
    }

    @Test
    fun markReadAndBlockActOnThePickedRowOnly() {
        showSelecting()
        compose.onNodeWithText(FIRST).performClick()
        compose.onNodeWithText("Mark read").performClick()
        compose.waitUntil(WAIT_MS) { sms.texts.first { it.address == FIRST_E164 }.read }
        assertTrue(!sms.texts.first { it.address == SECOND_E164 }.read)

        compose.onNodeWithText("Select").performClick()
        compose.onNodeWithText(FIRST).performClick()
        compose.onNodeWithText("Block").performClick()

        compose.waitUntil(WAIT_MS) { graph.settingsStore.settings.value.blockList == setOf(FIRST_E164) }
    }

    @Test
    fun theMoreItemsDoWhatTheOldButtonsDid() {
        showSelecting()
        pickFirstAndChoose("Allow sender")
        compose.waitUntil(WAIT_MS) { FIRST_E164 in graph.settingsStore.settings.value.allowList }

        compose.onNodeWithText("Select").performClick()
        pickFirstAndChoose("Mark as spam")
        compose.waitUntil(WAIT_MS) { spamMark() == true }

        compose.onNodeWithText("Select").performClick()
        pickFirstAndChoose("Not spam")
        compose.waitUntil(WAIT_MS) { spamMark() == false }
    }

    @Test
    fun onTheSpamTabTheFirstMoreItemMovesToTheInbox() {
        graph.settingsStore.block(PhoneNumber(FIRST_E164))
        show(shown = SECOND)
        compose.onNodeWithText("Spam").performClick()
        compose.onNodeWithText("Select").performClick()
        compose.onNodeWithText(FIRST).performClick()
        compose.onNodeWithText("More").performClick()

        compose.onNodeWithText("Allow sender").assertDoesNotExist()
        compose.onNodeWithText("Move to inbox").performClick()

        compose.waitUntil(WAIT_MS) { FIRST_E164 in graph.settingsStore.settings.value.allowList }
    }

    @Test
    fun theRowEndColumnStartsAtTheTopOfTheRow() {
        show()

        val title = compose.onNodeWithText(FIRST, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val label = listTimeLabel(sent, System.currentTimeMillis())
        val time = compose.onAllNodesWithText(label, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertEquals(title.top, time.top, 2f)
    }

    @Test
    fun otherRowsKeepTheEndColumnCentred() {
        compose.setContent {
            CallGuardTheme {
                MonoRow(title = "Asha Rao", trailing = { listOf("a", "b", "c", "d").forEach { Text(it) } })
            }
        }

        val title = compose.onNodeWithText("Asha Rao", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val end = compose.onNodeWithText("a", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue(title.top > end.top)
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenTheLastRowOfTheInboxCanBeReached() = assertLastRowReachable()

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenAtTwiceTheTextSizeTheLastRowOfTheInboxCanBeReached() {
        RuntimeEnvironment.setFontScale(2f)
        assertLastRowReachable()
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenTheLastRowOfSpamCanBeReached() = assertLastRowReachable(spam = true)

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenAtTwiceTheTextSizeTheLastRowOfSpamCanBeReached() {
        RuntimeEnvironment.setFontScale(2f)
        assertLastRowReachable(spam = true)
    }

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenTheLastRowCanBeReachedInSelectMode() = assertLastRowReachable(selecting = true)

    @Test
    @Config(qualifiers = SHORT)
    fun onAShortScreenAtTwiceTheTextSizeTheLastRowCanBeReachedInSelectMode() {
        RuntimeEnvironment.setFontScale(2f)
        assertLastRowReachable(selecting = true)
    }

    /** Messages in the app, over the tab bar, with more rows than show. The last row is the oldest text. */
    private fun assertLastRowReachable(
        spam: Boolean = false,
        selecting: Boolean = false,
    ) {
        (3L..LAST_ID).forEach { sms.texts += FakeText(it, "+91987650${9100 + it}", "See you there", sent - it) }
        if (spam) sms.texts.forEach { graph.settingsStore.block(PhoneNumber(it.address)) }
        compose.setContent { CallGuardTheme { AppNav(OpenRequest(Routes.MESSAGES)) } }
        compose.waitUntil(WAIT_MS) {
            val model = graph.messagesModel.value
            (if (spam) model?.quiet else model?.inbox)?.size == LAST_ID.toInt()
        }
        if (spam) {
            compose.assertReachableInList(hasText("Spam", substring = true) and isSelectable())
            compose.onNode(hasText("Spam", substring = true) and isSelectable()).performClick()
        }
        if (selecting) {
            compose.assertReachableInList(hasText("Select"))
            // The floating button can lie over the link, so this is not a tap.
            compose.onNodeWithText("Select").performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithText("0 selected").assertIsDisplayed()
        }

        compose.assertReachableInList(hasText("+91 98765 09${100 + LAST_ID}"))
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun atTwiceTheTextSizeEveryControlShowsAndIsLargeEnough() {
        show(fontScale = 2f)
        compose.onNodeWithText("Select").performClick()
        compose.onNodeWithText(FIRST).performClick()

        compose.onNodeWithContentDescription("Done").assertTouchTarget()
        compose.onNodeWithText("Select all").assertTouchTarget()
        BAR.forEach { compose.onNodeWithText(it).assertTouchTarget() }

        compose.onNodeWithText("Delete").performClick()

        compose.onNodeWithText("Delete 1 conversation? Texts leave this phone.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertTouchTarget()
        compose.onNodeWithText("Delete").assertTouchTarget()
    }

    private fun show(
        fontScale: Float = 1f,
        shown: String = FIRST,
    ) {
        compose.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                CallGuardTheme { MessagesScreen() }
            }
        }
        compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(shown).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showSelecting() {
        show()
        compose.onNodeWithText("Select").performClick()
    }

    private fun pickFirstAndChoose(item: String) {
        compose.onNodeWithText(FIRST).performClick()
        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText(item).performClick()
    }

    /** The words of each thing in the selection bar that takes a tap. */
    private fun barActions(): List<String> =
        compose
            .onAllNodes(hasAnyAncestor(hasTestTag("selection-bar")) and hasClickAction())
            .fetchSemanticsNodes()
            .map { node -> node.config[SemanticsProperties.Text].joinToString { it.text } }

    private fun spamMark(): Boolean? =
        graph.repos.reputation
            .get(PhoneNumber(FIRST_E164))
            ?.isSpam

    private fun SemanticsNodeInteraction.assertTouchTarget() {
        assertIsDisplayed()
        assertWidthIsAtLeast(48.dp)
        assertHeightIsAtLeast(48.dp)
    }
}
