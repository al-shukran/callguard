package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.Routes
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.theme.CallGuardTheme
import com.callguard.ui.threadRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowDialog
import kotlin.math.roundToInt

private const val NUMBER = "+919876501234"
private const val ROWS = 12
private const val WAIT_MS = 5_000L
private val STATUS_BAR = 24.dp

/** As on an emulator in landscape, where about 115 dp of the window shows above the keyboard. */
private val KEYBOARD = 245.dp
private val PORTRAIT_KEYBOARD = 320.dp

/**
 * The screens with a field, in the app, with the keyboard inset dispatched as the system does it. The window does not
 * resize for the keyboard. The SDK is pinned to 35, as in [HomeScreenTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w740dp-h360dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KeyboardInsetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val field get() = compose.onNode(hasSetTextAction())

    @Test
    fun inAConversationTheFieldAndSendStayAboveTheKeyboard() = assertComposerAboveKeyboard()

    @Test
    fun inAConversationAtTwiceTheTextSizeTheFieldAndSendStayAboveTheKeyboard() {
        RuntimeEnvironment.setFontScale(2f)
        assertComposerAboveKeyboard()
    }

    @Test
    fun onListsTheSearchStaysAboveTheKeyboardAndTheFirstRowCanBeReached() {
        allowNumbers()
        show("lists")

        assertSearchAndFirstRow(hasText("+91 98765 00101"))
        // The tab bar stays where it is, behind the keyboard.
        val tab = compose.onNodeWithText("Guard").fetchSemanticsNode()
        assertTrue(tab.positionInRoot.y >= keyboardTop(KEYBOARD))
    }

    @Test
    fun onContactsTheSearchStaysAboveTheKeyboardAndTheFirstRowCanBeReached() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, Phonebook())
        show(Routes.CONTACTS)
        compose.waitUntil(WAIT_MS) {
            compose.onAllNodes(hasText("New contact") or hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
        }

        assertSearchAndFirstRow(hasText("Person 01"))
    }

    @Test
    fun onMessagesTheSearchStaysAboveTheKeyboardAndTheFirstRowCanBeReached() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS)
        shadowOf(app.getSystemService(RoleManager::class.java)).addHeldRole(RoleManager.ROLE_SMS)
        val sms = Robolectric.buildContentProvider(FakeSmsProvider::class.java).create("sms").get()
        val now = System.currentTimeMillis()
        (1..ROWS).forEach { sms.texts += FakeText(it.toLong(), "+9198765091%02d".format(it), "See you", now - it) }
        show(Routes.MESSAGES)
        compose.waitUntil(WAIT_MS) {
            CallGuardApp
                .graph(app)
                .messagesModel.value
                ?.inbox
                ?.size == ROWS
        }

        assertSearchAndFirstRow(hasText("+91 98765 09101"))
    }

    @Test
    fun onNewMessageTheFieldStaysAboveTheKeyboardAndTheFirstContactCanBeReached() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, Phonebook())
        show(Routes.COMPOSE)
        keyboard(KEYBOARD)

        field.assertIsFocused().assertHeightIsAtLeast(48.dp).assertAboveKeyboard()
        field.performTextInput("Person")
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText("Person 01")).fetchSemanticsNodes().isNotEmpty() }
        assertFirstRow(hasText("Person 01"))
        field.assertIsFocused()

        // Back at the top, a drag on the contacts moves the field out of the way before the contacts move.
        field.performScrollTo()
        val top = field.fetchSemanticsNode().positionInRoot.y
        // Only the top of the list shows over the keyboard, so the drag starts there.
        val list = compose.onNode(hasScrollToNodeAction())
        list.performTouchInput { swipeUp(startY = 20.dp.toPx(), endY = -100.dp.toPx()) }
        compose.waitForIdle()
        assertTrue(field.fetchSemanticsNode().positionInRoot.y < top)

        keyboard(0.dp)
        compose.onNodeWithText("New Message").assertIsDisplayed()
    }

    @Test
    fun inAddNumberTheFieldCancelAndAddCanEachBeBroughtAboveTheKeyboard() {
        show("lists")
        compose.onNodeWithContentDescription("Add number").performClick()
        compose.waitForIdle()
        val dialog = checkNotNull(ShadowDialog.getLatestDialog().window).decorView
        keyboard(0.dp, dialog)
        val number = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        number.performClick()

        keyboard(KEYBOARD, dialog)

        number.assertIsFocused().assertHeightIsAtLeast(48.dp).assertAboveKeyboard()
        listOf("Cancel", "Add").forEach { compose.onNodeWithText(it).performScrollTo().assertAboveKeyboard() }
    }

    /** A header that stays over its list gives way too, and the field keeps its focus while the keyboard opens. */
    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun onASmallPortraitScreenTheListsSearchKeepsItsFocusAndTheFirstRowCanBeReached() {
        allowNumbers()
        show("lists")

        assertSearchAndFirstRow(hasText("+91 98765 00101"), PORTRAIT_KEYBOARD)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun onASmallPortraitScreenTheContactsSearchKeepsItsFocusAndTheFirstRowCanBeReached() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, Phonebook())
        show(Routes.CONTACTS)

        assertSearchAndFirstRow(hasText("Person 01"), PORTRAIT_KEYBOARD)
    }

    private fun assertComposerAboveKeyboard() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS)
        Robolectric.buildContentProvider(ThreadScreenTest.FakeSms::class.java).create("sms")
        show(threadRoute(NUMBER))
        field.performClick()
        keyboard(KEYBOARD)

        assertFieldAndSend()
        // The counter, and then more lines than there is room for, take nothing from the field.
        field.performTextInput("Hi")
        assertFieldAndSend()
        field.performTextInput("\none\ntwo\nthree\nfour")
        assertFieldAndSend()

        keyboard(0.dp)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    private fun assertFieldAndSend() {
        field.assertIsFocused().assertHeightIsAtLeast(48.dp).assertAboveKeyboard()
        compose.onNodeWithContentDescription("Send").assertAboveKeyboard()
    }

    /** Taps the search, opens the keyboard over it, then scrolls to the first row without closing the keyboard. */
    private fun assertSearchAndFirstRow(
        firstRow: SemanticsMatcher,
        keyboard: Dp = KEYBOARD,
    ) {
        compose.waitForIdle()
        if (compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()) {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasSetTextAction())
        }
        field.performClick()
        keyboard(keyboard)

        field.assertIsFocused().assertHeightIsAtLeast(48.dp).assertAboveKeyboard(keyboard)
        assertFirstRow(firstRow, keyboard)
        field.assertIsFocused()
    }

    private fun assertFirstRow(
        row: SemanticsMatcher,
        keyboard: Dp = KEYBOARD,
    ) {
        compose.assertReachableInList(row)
        compose.onNode(row).assertAboveKeyboard(keyboard)
    }

    private fun show(route: String) {
        compose.setContent { CallGuardTheme { AppNav(OpenRequest(route)) } }
        keyboard(0.dp)
    }

    private fun allowNumbers() {
        val store = CallGuardApp.graph(ApplicationProvider.getApplicationContext<Context>()).settingsStore
        (101 until 101 + ROWS).forEach { store.allow(PhoneNumber("+919876500$it")) }
    }

    /** Gives [view] the insets of a status bar and of a keyboard [height] high, or none for a closed keyboard. */
    private fun keyboard(
        height: Dp,
        view: View = compose.activity.window.decorView,
    ) {
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, px(STATUS_BAR), 0, 0))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px(height)))
                .setVisible(WindowInsetsCompat.Type.ime(), height > 0.dp)
                .build()
        compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view, insets) }
        compose.waitForIdle()
    }

    private fun px(size: Dp): Int = (size.value * app.resources.displayMetrics.density).roundToInt()

    private fun keyboardTop(keyboard: Dp): Int = compose.activity.window.decorView.height - px(keyboard)

    /** The node shows whole, between the status bar and the keyboard. */
    private fun SemanticsNodeInteraction.assertAboveKeyboard(keyboard: Dp = KEYBOARD): SemanticsNodeInteraction {
        val node = fetchSemanticsNode()
        val shown = node.boundsInRoot
        assertEquals("is cut off", node.size.height.toFloat(), shown.height, 1f)
        assertTrue("${shown.top} is under the status bar", shown.top >= px(STATUS_BAR) - 1)
        val top = keyboardTop(keyboard)
        assertTrue("${shown.bottom} is behind the keyboard at $top", shown.bottom <= top + 1)
        return this
    }
}

/** Answers the two queries of the phonebook loader, and the contact search. The names and numbers are made up. */
private class Phonebook : ContentProvider() {
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val columns = checkNotNull(projection)
        val cursor = MatrixCursor(columns)
        (1..ROWS).forEach { id ->
            val name = "Person %02d".format(id)
            val number = "+9198765" + "%05d".format(id)
            cursor.addRow(
                when {
                    ContactsContract.CommonDataKinds.Phone.NUMBER !in columns -> {
                        arrayOf<Any?>(id, "key$id", name, null, 0)
                    }

                    columns.first() == ContactsContract.CommonDataKinds.Phone.CONTACT_ID -> {
                        arrayOf<Any?>(id, number)
                    }

                    else -> {
                        arrayOf<Any?>(name, number)
                    }
                },
            )
        }
        return cursor
    }

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
