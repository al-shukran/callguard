package com.callguard.contacts

import org.junit.Assert.assertEquals
import org.junit.Test

class PhonebookTest {
    @Test
    fun sectionIsTheUppercaseFirstLetter() {
        assertEquals('R', sectionOf("ravi"))
        assertEquals('R', sectionOf("  Ravi"))
    }

    @Test
    fun sectionIsHashForAnythingThatIsNotALatinLetter() {
        assertEquals('#', sectionOf(""))
        assertEquals('#', sectionOf("123 Ravi"))
    }

    @Test
    fun emojiFirstNameGivesHashNotASplitSurrogate() {
        // U+1F600 GRINNING FACE, a surrogate pair in UTF-16.
        assertEquals('#', sectionOf("\uD83D\uDE00 Ravi"))
    }
}
