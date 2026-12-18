package com.callguard.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class FormatTest {
    private val utc = ZoneId.of("UTC")

    // 2026-11-06 is a Friday.
    private val now = Instant.parse("2026-11-06T12:00:00Z").toEpochMilli()

    @Test
    fun todayShowsTheClockTime() {
        val millis = Instant.parse("2026-11-06T10:05:00Z").toEpochMilli()
        assertEquals("10:05", listTimeLabel(millis, now, utc))
    }

    @Test
    fun yesterdayIsNamed() {
        val millis = Instant.parse("2026-11-05T23:00:00Z").toEpochMilli()
        assertEquals("YESTERDAY", listTimeLabel(millis, now, utc))
    }

    @Test
    fun withinTheLastWeekShowsTheWeekday() {
        val millis = Instant.parse("2026-11-03T09:00:00Z").toEpochMilli()
        assertEquals("TUE", listTimeLabel(millis, now, utc))
    }

    @Test
    fun olderTextsShowTheDate() {
        val millis = Instant.parse("2026-10-20T09:00:00Z").toEpochMilli()
        assertEquals("20 OCT", listTimeLabel(millis, now, utc))
    }

    @Test
    fun initialsOfUsesTheFirstLetterOfEachOfTwoWords() {
        assertEquals("RK", initialsOf("Ravi Kumar"))
    }

    @Test
    fun initialsOfUsesOnlyTheFirstTwoWords() {
        assertEquals("RK", initialsOf("Ravi Kumar Sharma"))
    }

    @Test
    fun initialsOfIsQuestionMarksWithoutAName() {
        assertEquals("??", initialsOf(null))
        assertEquals("??", initialsOf("   "))
    }

    @Test
    fun initialsOfKeepsAnEmojiThatStartsTheName() {
        // U+1F600 GRINNING FACE, a surrogate pair in UTF-16.
        assertEquals("\uD83D\uDE00R", initialsOf("\uD83D\uDE00 Ravi"))
    }

    @Test
    fun initialsOfKeepsAZwjFamilyEmoji() {
        // Man, woman and girl joined by zero-width joiners.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"
        assertEquals("${family}R", initialsOf("$family Ravi"))
    }

    @Test
    fun initialsOfKeepsAFlag() {
        // Regional indicator symbols I and N.
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3R", initialsOf("\uD83C\uDDEE\uD83C\uDDF3 Ravi"))
    }

    @Test
    fun initialsOfKeepsASkinToneModifier() {
        // Thumbs up with a medium-dark skin tone.
        assertEquals("\uD83D\uDC4D\uD83C\uDFFDR", initialsOf("\uD83D\uDC4D\uD83C\uDFFD Ravi"))
    }
}
