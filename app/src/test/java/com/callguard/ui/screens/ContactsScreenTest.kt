package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.Routes
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver

/**
 * Renders the real Contacts screen on the JVM over a fake phonebook.
 *
 * The SDK is pinned to 35, as in [HomeScreenTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp")
class ContactsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun chipsReplaceTheTotalAndTheFavouriteToggle() {
        showContacts(Contact("Asha Rao"), Contact("Priya Sharma", starred = true))

        compose.onNode(hasText("Total", substring = true, ignoreCase = true)).assertDoesNotExist()
        compose.onNode(hasText("Favourite", ignoreCase = true)).assertDoesNotExist()
        compose.onNodeWithText("All").assertIsSelected()
        compose.onNodeWithText("Favourites").assertIsNotSelected()

        // A second tap leaves the chip selected.
        repeat(2) { compose.onNodeWithText("Favourites").performClick() }

        compose.onNodeWithText("Favourites").assertIsSelected()
        compose.onNodeWithText("All").assertIsNotSelected()
        compose.onNodeWithText("Priya Sharma").assertIsDisplayed()
        compose.onNodeWithText("Asha Rao").assertDoesNotExist()
    }

    @Test
    fun rowShowsTheNumberAndThePlusButtonOpensANewContact() {
        showContacts(Contact("Asha Rao"))

        compose.onNodeWithText("+91 98765 00001").assertIsDisplayed()
        compose.onNodeWithContentDescription("New contact").assertHasClickAction().performClick()

        assertEquals(Intent.ACTION_INSERT, shadowOf(app).nextStartedActivity.action)
    }

    @Test
    fun sheetAndDeleteDialogShowTheirWords() {
        showContacts(Contact("Asha Rao"))

        compose.onNodeWithText("Asha Rao").performClick()

        listOf("Call", "Text", "Video call", "Add to fav.", "Edit", "Share", "Delete").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Video call").assertIsNotEnabled()

        compose.onNodeWithText("Delete").performClick()

        compose.onNodeWithText("Delete Contact?").assertIsDisplayed()
        compose.onNodeWithText("Asha Rao is removed from this phone.").assertIsDisplayed()
    }

    @Test
    fun starredContactOffersUnfavourite() {
        showContacts(Contact("Priya Sharma", starred = true))

        compose.onNodeWithText("Priya Sharma").performClick()

        compose.onNodeWithText("Unfavourite").assertIsDisplayed()
    }

    @Test
    fun tapOnTheScrollerJumpsInTheListThatShows() {
        showContacts(*alphabet())
        compose.onNodeWithText("Favourites").performClick()

        compose.onNodeWithTag(LETTER_SCROLLER_TAG).performTouchInput { click(Offset(centerX, letterY('I', height))) }

        compose.onNodeWithText("I Person").assertIsDisplayed()
        compose.onNodeWithText("A Person").assertDoesNotExist()
    }

    @Test
    fun dragOnTheScrollerJumpsInTheListThatShows() {
        showContacts(*alphabet())
        compose.onNodeWithText("Favourites").performClick()

        compose.onNodeWithTag(LETTER_SCROLLER_TAG).performTouchInput {
            swipe(Offset(centerX, letterY('A', height)), Offset(centerX, letterY('I', height)))
        }

        compose.onNodeWithText("I Person").assertIsDisplayed()
        compose.onNodeWithText("A Person").assertDoesNotExist()
    }

    @Test
    fun searchWithNoMatchHidesTheScroller() {
        showContacts(Contact("Asha Rao"))
        compose.onNodeWithTag(LETTER_SCROLLER_TAG).assertIsDisplayed()

        compose.onNodeWithText("Search").performTextInput("zz")

        compose.onNodeWithText("Nothing matches").assertIsDisplayed()
        compose.onNodeWithTag(LETTER_SCROLLER_TAG).assertDoesNotExist()
    }

    @Test
    fun emptyPhonebookSaysSo() {
        showContacts()

        compose.onNodeWithText("No contacts yet").assertIsDisplayed()
        compose.onNodeWithTag(LETTER_SCROLLER_TAG).assertDoesNotExist()
    }

    @Test
    fun withoutAccessTheScreenAsksForIt() {
        compose.setContent { CallGuardTheme { ContactsScreen() } }

        compose.onNodeWithText("Contacts stay on this phone. Allow access to see them here.").assertIsDisplayed()
        compose.onNodeWithText("Allow contacts").assertHasClickAction()
        compose.onNodeWithTag(LETTER_SCROLLER_TAG).assertDoesNotExist()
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
    fun onAShortScreenTheAllowContactsButtonCanBeReached() = assertShortScreenPermissionButton()

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenAtTwiceTheTextSizeTheAllowContactsButtonCanBeReached() {
        RuntimeEnvironment.setFontScale(2f)
        assertShortScreenPermissionButton()
    }

    @Test
    @Config(qualifiers = SHORT)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun onAShortScreenALetterJumpsToItsSectionAndTheMarkFollowsTheScroll() {
        showShortContacts(*alphabet())
        marked('A').assertExists()
        val scroller = compose.onNodeWithTag(LETTER_SCROLLER_TAG)
        // The scroller does not lie over the header.
        val button = compose.onNodeWithContentDescription("New contact").getBoundsInRoot()
        assertTrue(button.right <= scroller.getBoundsInRoot().left)

        scroller.performTouchInput { click(Offset(centerX, letterY('M', height))) }

        compose.onNodeWithText("M Person").assertIsDisplayed()
        val list = compose.onNode(hasScrollToNodeAction())
        val letterTop = compose.onNodeWithText("M").getBoundsInRoot().top - list.getBoundsInRoot().top
        assertTrue("M is $letterTop under the top of the list", letterTop >= 0.dp && letterTop <= SECTION_PADDING)
        marked('M').assertExists()

        // The item of the header, then a letter and a contact for each letter.
        list.performScrollToIndex(1 + 2 * ('T' - 'A'))
        marked('T').assertExists()
        list.performScrollToIndex(0)
        marked('A').assertExists()
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp")
    fun onATallerScreenTheHeaderStaysWhileTheRowsScroll() {
        showContacts(*alphabet())
        val search = compose.onNodeWithText("Search")
        val top = search.getBoundsInRoot().top

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Z Person"))

        search.assertIsDisplayed()
        assertEquals(top, search.getBoundsInRoot().top)
    }

    private fun marked(letter: Char) = compose.onNodeWithTag("$ACTIVE_LETTER_TAG$letter", useUnmergedTree = true)

    private fun assertShortScreenRows() {
        showShortContacts(*alphabet())

        compose.assertReachableInList(hasText("Z Person"))
        compose.onNodeWithContentDescription("New contact").assertDoesNotExist()
        compose.assertReachableInList(hasText("A Person"))
    }

    private fun assertShortScreenPermissionButton() {
        compose.setContent { CallGuardTheme { AppNav(OpenRequest(Routes.CONTACTS)) } }

        compose.assertReachableInList(hasText("Allow contacts"))
    }

    /** Contacts in the app, over the tab bar. The scroller shows once the list has loaded. */
    private fun showShortContacts(vararg contacts: Contact) {
        providePhonebook(contacts.toList())
        compose.setContent { CallGuardTheme { AppNav(OpenRequest(Routes.CONTACTS)) } }
        compose.waitUntil(LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag(LETTER_SCROLLER_TAG)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun providePhonebook(contacts: List<Contact>) {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, FakePhonebook(contacts))
    }

    /** One contact for each letter. Every second one, from A, is a favourite. */
    private fun alphabet(): Array<Contact> {
        val contacts = ('A'..'Z').mapIndexed { i, c -> Contact("$c Person", starred = i % 2 == 0) }
        return contacts.toTypedArray()
    }

    private fun letterY(
        letter: Char,
        height: Int,
    ): Float = height * (letter - 'A' + 0.5f) / ('A'..'Z').count()

    private fun showContacts(vararg contacts: Contact) {
        providePhonebook(contacts.toList())
        compose.setContent { CallGuardTheme { ContactsScreen() } }
        // The list loads off the main thread.
        val loaded = contacts.firstOrNull()?.name ?: "No contacts yet"
        compose.waitUntil(LOAD_TIMEOUT_MS) { compose.onAllNodes(hasText(loaded)).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 5_000L
        const val SHORT = "w740dp-h360dp-xhdpi"

        /** The space above a section letter. */
        val SECTION_PADDING = 21.dp
    }
}

private data class Contact(
    val name: String,
    val starred: Boolean = false,
)

/** Answers the two queries of the phonebook loader. The numbers are made up. */
private class FakePhonebook(
    private val contacts: List<Contact>,
) : ContentProvider() {
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor = MatrixCursor(checkNotNull(projection))
        contacts.forEachIndexed { i, contact ->
            val id = i + 1L
            if (uri == ContactsContract.CommonDataKinds.Phone.CONTENT_URI) {
                cursor.addRow(arrayOf<Any?>(id, "+9198765" + "%05d".format(id)))
            } else {
                cursor.addRow(arrayOf<Any?>(id, "key$id", contact.name, null, if (contact.starred) 1 else 0))
            }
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
