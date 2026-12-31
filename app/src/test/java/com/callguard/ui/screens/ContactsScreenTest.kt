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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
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
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, FakePhonebook(contacts.toList()))
        compose.setContent { CallGuardTheme { ContactsScreen() } }
        // The list loads off the main thread.
        val loaded = contacts.firstOrNull()?.name ?: "No contacts yet"
        compose.waitUntil(LOAD_TIMEOUT_MS) { compose.onAllNodes(hasText(loaded)).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val LOAD_TIMEOUT_MS = 5_000L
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
