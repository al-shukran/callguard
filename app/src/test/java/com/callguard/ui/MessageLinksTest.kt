package com.callguard.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageLinksTest {
    private fun visible(text: String): List<String> = findLinks(text).map { text.substring(it.start, it.end) }

    @Test
    fun plainHttpsLinkIsFound() {
        val text = "Track it at https://example.com/track/42 today"
        assertEquals(listOf("https://example.com/track/42"), visible(text))
        assertEquals(listOf("https://example.com/track/42"), findLinks(text).map { it.url })
    }

    @Test
    fun wwwLinkGetsAnHttpsAddress() {
        val text = "Visit www.example.com now"
        assertEquals(listOf("www.example.com"), visible(text))
        assertEquals(listOf("https://www.example.com"), findLinks(text).map { it.url })
    }

    @Test
    fun trailingPunctuationIsNotPartOfTheLink() {
        val text = "See https://example.com/a. Or www.example.org, or (https://example.net/b)."
        assertEquals(listOf("https://example.com/a", "www.example.org", "https://example.net/b"), visible(text))
    }

    @Test
    fun textWithoutLinksGivesNoLinks() {
        assertEquals(emptyList<LinkSpan>(), findLinks("Your code is 123456. Call me at noon."))
        assertEquals(emptyList<LinkSpan>(), findLinks("Visit https:// or www. today"))
    }

    @Test
    fun severalLinksAreAllFound() {
        val text = "a https://one.example and www.two.example"
        assertEquals(listOf("https://one.example", "www.two.example"), visible(text))
    }
}
