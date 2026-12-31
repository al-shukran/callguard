package com.callguard.bridge

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.os.Process
import android.provider.ContactsContract
import android.service.notification.StatusBarNotification
import android.view.inspector.WindowInspector
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.data.CallLogEntry
import com.callguard.data.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSettings

/** Which WhatsApp notifications the listener logs as an app call and shows on the caller card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppBridgeCallTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val calls = CallGuardApp.graph(context).repos.calls
    private val cache = CallGuardApp.graph(context).repos.cache
    private val listener =
        Robolectric.buildService(AppBridgeListener::class.java).create().get().apply {
            signingCerts = mapOf("com.whatsapp" to setOf(installSigned(context, "com.whatsapp", TEST_CERT)))
        }
    private var nextId = 0

    @Before
    fun savedContact() {
        Robolectric.setupContentProvider(BridgeTestContacts::class.java, ContactsContract.AUTHORITY)
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CONTACTS)
    }

    @Test
    fun messageTextSayingIncomingCallIsNotACall() {
        post(SAVED_TITLE, text = "Incoming voice call")
        post(SAVED_TITLE, text = "see below", bigText = "Incoming video call")
        post(SAVED_TITLE, text = "hello", subText = "Incoming video call")

        assertNull(callFor(SAVED))
        assertNull(cardTitle())
    }

    @Test
    fun groupSubjectIsNeverTheCaller() {
        val subject = "+91 98765 01111"
        post("$subject: Asha", text = "Incoming voice call", conversationTitle = subject, isGroup = true)
        post("$subject: Asha", text = "Incoming video call", conversationTitle = subject)
        post(subject, text = "Incoming voice call", isGroup = true, category = Notification.CATEGORY_CALL)

        assertNull(callFor(SAVED))
        assertNull(cardTitle())
    }

    @Test
    fun callCategoryShowsTheCard() {
        post(SAVED_TITLE, text = "Incoming video call", category = Notification.CATEGORY_CALL)

        assertEquals(Direction.APP, awaitCall(SAVED).direction)
        assertEquals("Ada", cardTitle())
        assertEquals(true, cardText()?.contains("WhatsApp VIDEO CALL", ignoreCase = true))
    }

    @Test
    fun answerAndDeclineActionsShowTheCard() {
        post(SAVED_TITLE, text = "Incoming voice call", actions = CALL_ACTIONS)

        assertEquals(Direction.APP, awaitCall(SAVED).direction)
        assertEquals("Ada", cardTitle())
        assertEquals(true, cardText()?.contains("WhatsApp CALL", ignoreCase = true))
    }

    @Test
    fun profileNameInTheTitleDoesNotPickTheVideoCaption() {
        val title = "+91 98765 01111 ~Incoming video call"
        post(title, text = "Incoming voice call", category = Notification.CATEGORY_CALL)

        awaitCall(SAVED)
        assertEquals(true, cardText()?.contains("WhatsApp CALL", ignoreCase = true))
    }

    @Test
    fun groupCallNamesNobody() {
        // A group call notification carries no group flag; its title is the group subject.
        val call = Notification.CATEGORY_CALL
        post(SAVED_TITLE, text = "Incoming group voice call", category = call, actions = GROUP_CALL_ACTIONS)
        post(SAVED_TITLE, text = "Incoming group video call", actions = GROUP_CALL_ACTIONS)

        assertNull(callFor(SAVED))
        assertNull(cardTitle())
        assertNull(cache.get(PhoneNumber(SAVED)))
    }

    @Test
    fun numberInTheProfileNameIsNotTheCaller() {
        val title = "~+91 98765 01111"
        post(title, text = "Incoming voice call", category = Notification.CATEGORY_CALL, actions = CALL_ACTIONS)

        assertNull(callFor(SAVED))
        assertNull(cardTitle())
    }

    @Test
    fun callStyleShowsTheCardWithoutEnglishActions() {
        val actions = listOf("Ablehnen", "Annehmen")
        post(SAVED_TITLE, text = "Eingehender Anruf", category = null, actions = actions, template = CALL_STYLE)

        assertEquals(Direction.APP, awaitCall(SAVED).direction)
        assertEquals("Ada", cardTitle())
    }

    @Test
    fun theCardNamesAVideoCallInSentenceCase() {
        ShadowSettings.setCanDrawOverlays(true)

        post(SAVED_TITLE, text = "Incoming video call", category = Notification.CATEGORY_CALL)

        awaitCall(SAVED)
        assertTrue("WhatsApp video call" in overlayLines())
    }

    @Test
    fun theCardNamesAVoiceCallInSentenceCase() {
        ShadowSettings.setCanDrawOverlays(true)

        post(SAVED_TITLE, text = "Incoming voice call", category = Notification.CATEGORY_CALL)

        awaitCall(SAVED)
        assertTrue("WhatsApp call" in overlayLines())
    }

    /** The texts of the card on screen. */
    private fun overlayLines(): List<String> =
        WindowInspector
            .getGlobalWindowViews()
            .flatMap { it.tree() }
            .filterIsInstance<TextView>()
            .map { it.text.toString() }

    /** The call row for [e164] once every earlier notification is handled, or null when none was written. */
    private fun callFor(e164: String): CallLogEntry? {
        // The listener handles notifications in order, so the marker's row means the earlier ones are done.
        post(MARKER_TITLE, text = "Incoming voice call", category = Notification.CATEGORY_CALL)
        awaitCall(MARKER)
        return calls.recent(50).firstOrNull { it.number == e164 }
    }

    private fun awaitCall(e164: String): CallLogEntry {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            calls.recent(50).firstOrNull { it.number == e164 }?.let {
                Thread.sleep(50) // the card is posted to the main thread right after the row
                shadowOf(Looper.getMainLooper()).idle()
                return it
            }
            check(System.currentTimeMillis() < deadline) { "no call row for $e164" }
            Thread.sleep(10)
        }
    }

    /** Robolectric cannot draw an overlay, so the card arrives as its caller_id notification. */
    private fun card(): Notification? =
        shadowOf(context.getSystemService(NotificationManager::class.java))
            .allNotifications
            .lastOrNull { it.channelId == "caller_id" }

    private fun cardTitle() = card()?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()

    private fun cardText() = card()?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    @Suppress("LongParameterList")
    private fun post(
        title: String,
        text: String,
        bigText: String? = null,
        subText: String? = null,
        conversationTitle: String? = null,
        isGroup: Boolean = false,
        category: String? = Notification.CATEGORY_MESSAGE,
        actions: List<String> = MESSAGE_ACTIONS,
        template: String? = null,
    ) {
        val n = Notification()
        n.extras.putCharSequence(Notification.EXTRA_TITLE, title)
        n.extras.putCharSequence(Notification.EXTRA_TEXT, text)
        bigText?.let { n.extras.putCharSequence(Notification.EXTRA_BIG_TEXT, it) }
        subText?.let { n.extras.putCharSequence(Notification.EXTRA_SUB_TEXT, it) }
        conversationTitle?.let { n.extras.putCharSequence(Notification.EXTRA_CONVERSATION_TITLE, it) }
        n.extras.putBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, isGroup)
        n.category = category
        template?.let { n.extras.putString(Notification.EXTRA_TEMPLATE, it) }
        n.actions = actions.map { Notification.Action.Builder(null, it, null).build() }.toTypedArray()
        nextId += 1
        val app = "com.whatsapp"

        @Suppress("DEPRECATION")
        val posted = StatusBarNotification(app, app, nextId, null, 0, 0, 0, n, Process.myUserHandle(), 1L)
        listener.onNotificationPosted(posted)
    }

    private companion object {
        const val SAVED = "+919876501111"
        const val SAVED_TITLE = "+91 98765 01111 ~Ravi"
        const val MARKER = "+919876500001"
        const val MARKER_TITLE = "+91 98765 00001"
        val MESSAGE_ACTIONS = listOf("Reply", "Mark as read")
        val CALL_ACTIONS = listOf("Decline", "Answer")
        val GROUP_CALL_ACTIONS = listOf("Decline", "Join")
        const val CALL_STYLE = "android.app.Notification\$CallStyle"
    }
}

/** A phonebook with one synthetic contact, "Ada" at +919876501111. */
class BridgeTestContacts : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        args: Array<out String>?,
        sort: String?,
    ): Cursor {
        val c = MatrixCursor(arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.DISPLAY_NAME))
        if (uri.lastPathSegment == "+919876501111") c.addRow(arrayOf<Any>(9L, "Ada"))
        return c
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        args: Array<out String>?,
    ) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        args: Array<out String>?,
    ) = 0
}
