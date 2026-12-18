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

    private fun shown(t: String): List<String> = findLinks(t).map { shortenLink(t.substring(it.start, it.end)) }

    @Test
    fun shortLinkIsShownUnchanged() {
        assertEquals(listOf("https://example.com/track/42"), shown("Track it at https://example.com/track/42 today"))
        assertEquals(listOf("www.example.org"), shown("Visit www.example.org."))
    }

    @Test
    fun longLinkLosesItsSchemeAndKeepsTheStart() {
        val full = "https://www.bizzworldnews.in/current/economy-politics/rs-1000-coin-coming/story/257227.html"
        val text = "Please check $full before you pay"
        val short = shown(text).single()
        assertEquals("www.bizzworldnews.in/current/ec…", short)
        assertEquals(32, short.length)
        assertEquals(listOf(full), findLinks(text).map { it.url })
    }

    @Test
    fun linkThatFitsOnceTheSchemeIsDroppedHasNoEllipsis() {
        assertEquals("www.example.com/some/page/123456", shortenLink("https://www.example.com/some/page/123456"))
    }

    @Test
    fun longQueryStringIsCut() {
        assertEquals(
            "shop.example.com/search?q=blue+…",
            shortenLink("https://shop.example.com/search?q=blue+shoes&page=2&sort=price"),
        )
    }

    @Test
    fun trailingPunctuationDoesNotReachTheDisplay() {
        val text = "See https://example.com/a/very/long/path/that/goes/on/and/on/forever. Done"
        assertEquals("example.com/a/very/long/path/th…", shown(text).single())
        assertEquals(false, shown(text).single().endsWith(".…"))
    }

    @Test
    fun firstLinkIsTheOneInTheRow() {
        assertEquals("https://one.example", firstLinkUrl("a https://one.example and www.two.example"))
        assertEquals(null, firstLinkUrl("no links here"))
    }
}
