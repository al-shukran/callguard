package com.callguard.ui.screens

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.callguard.ui.AppNav
import com.callguard.ui.OpenRequest
import com.callguard.ui.Routes
import com.callguard.ui.call.assertReachableInList
import com.callguard.ui.theme.CallGuardTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowContentResolver

private const val CONTACTS = 12
private const val WAIT_MS = 5_000L

/** Renders New Message on the JVM in a short window. The SDK is pinned to 35, as in [HomeScreenTest]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w740dp-h360dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun onAShortScreenTheLastContactCanBeReached() = assertLastContactReachable()

    @Test
    fun onAShortScreenAtTwiceTheTextSizeTheLastContactCanBeReached() {
        RuntimeEnvironment.setFontScale(2f)
        assertLastContactReachable()
    }

    private fun assertLastContactReachable() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.READ_CONTACTS)
        ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, MatchingContacts())
        compose.setContent { CallGuardTheme { AppNav(OpenRequest(Routes.COMPOSE)) } }
        compose.onNode(hasSetTextAction()).performTextInput("Person")
        compose.waitUntil(WAIT_MS) { compose.onAllNodes(hasText("Person 1")).fetchSemanticsNodes().isNotEmpty() }

        compose.assertReachableInList(hasText("Person $CONTACTS"))
    }
}

/** Answers the contact search with made-up contacts. */
private class MatchingContacts : ContentProvider() {
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor {
        val cursor = MatrixCursor(checkNotNull(projection))
        (1..CONTACTS).forEach { cursor.addRow(arrayOf<Any?>("Person $it", "+9198765" + "%05d".format(it))) }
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
