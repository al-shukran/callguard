package com.callguard.bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A profile name is learned only from the title WhatsApp writes, never from text the sender wrote (#46). */
class NoteProfileNameTest {
    private fun note(
        title: String? = null,
        text: String? = null,
        subText: String? = null,
        bigText: String? = null,
        conversationTitle: String? = null,
    ) = Note(
        key = "key",
        pkg = "com.whatsapp",
        postTime = 0L,
        category = null,
        title = title,
        text = text,
        subText = subText,
        bigText = bigText,
        conversationTitle = conversationTitle,
        actionTitles = emptyList(),
    )

    @Test
    fun profileNameInTheTitleIsLearned() {
        assertEquals("Ramesh", note(title = "+91 98765 01234 ~Ramesh", text = "Hi").profileName())
    }

    @Test
    fun tildeNameInTheMessageTextIsNotLearned() {
        assertNull(note(title = "+91 98765 01234", text = "~ Bank Support").profileName())
    }

    @Test
    fun tildeNameInOtherSenderFieldsIsNotLearned() {
        val forged = "~ Bank Support"
        val note = note(title = "+91 98765 01234", subText = forged, bigText = forged, conversationTitle = forged)

        assertNull(note.profileName())
    }
}
