package com.callguard.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.text.Bidi

class MessageLinksTest {
    private val rlo = 0x202E.toChar()
    private val lro = 0x202D.toChar()

    /** Every bidi control character, which takes no room when drawn. */
    private val bidiControls = (0x202A..0x202E) + (0x2066..0x2069) + listOf(0x200E, 0x200F, 0x061C)

    private fun isBidiControl(c: Char): Boolean = c.code in bidiControls

    /** [text] in the order its characters draw from left to right (Unicode bidi algorithm, as in a bubble). */
    private fun drawn(text: String): String {
        val bidi = Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT)
        val runs: Array<Any> =
            Array(bidi.runCount) {
                val run = text.substring(bidi.getRunStart(it), bidi.getRunLimit(it))
                if (bidi.getRunLevel(it) % 2 == 1) run.reversed() else run
            }
        val levels = ByteArray(bidi.runCount) { bidi.getRunLevel(it).toByte() }
        Bidi.reorderVisually(levels, 0, runs, 0, runs.size)
        return runs.joinToString("").filterNot(::isBidiControl)
    }

    /** What a bubble draws for [text], and the same text in its plain logical order. */
    private fun drawnAndLogical(text: String): Pair<String, String> {
        val shown = linkified(text).text
        return drawn(shown) to shown.filterNot(::isBidiControl)
    }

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
    fun balancedParenthesesStayInTheLink() {
        val text = "Read https://en.wikipedia.org/wiki/Foo_(bar) now"
        assertEquals(listOf("https://en.wikipedia.org/wiki/Foo_(bar)"), visible(text))
        assertEquals(listOf("https://en.wikipedia.org/wiki/Foo_(bar)"), findLinks(text).map { it.url })
    }

    @Test
    fun balancedParenthesesStayWhenPunctuationFollows() {
        val text = "See https://en.wikipedia.org/wiki/Foo_(bar)."
        assertEquals(listOf("https://en.wikipedia.org/wiki/Foo_(bar)"), visible(text))
    }

    @Test
    fun wrappingParenthesisIsNotPartOfTheLink() {
        val text = "(https://en.wikipedia.org/wiki/Foo_(bar))"
        assertEquals(listOf("https://en.wikipedia.org/wiki/Foo_(bar)"), visible(text))
        assertEquals(listOf("https://example.com/a"), visible("(see https://example.com/a)"))
    }

    @Test
    fun wrappingSquareBracketIsNotPartOfTheLink() {
        assertEquals(listOf("https://example.com/a"), visible("[https://example.com/a]"))
        assertEquals(listOf("https://example.com/a"), visible("[see https://example.com/a]."))
    }

    @Test
    fun wrappingAngleBracketIsNotPartOfTheLink() {
        assertEquals(listOf("https://example.com/a"), visible("<https://example.com/a>"))
        assertEquals(listOf("www.example.com"), visible("<www.example.com>"))
    }

    @Test
    fun shownLinkKeepsTheWholeHost() {
        val text = "Update now at https://www.hdfcbank.com.secure-login-verify.example/kyc"
        assertEquals(listOf("www.hdfcbank.com.secure-login-verify.example…"), shown(text))
    }

    @Test
    fun overrideBeforeLinkDoesNotReverseTheDrawnLink() {
        val text = "Your KYC expires today. Verify at ${rlo}https://evil.example/moc.knab//:sptth"

        val (drawn, logical) = drawnAndLogical(text)

        assertEquals(logical, drawn)
        assertEquals("Your KYC expires today. Verify at evil.example/moc.knab//:sptth", drawn)
    }

    @Test
    fun overrideBeforeSecondLinkDoesNotReverseIt() {
        val text = "Pay at https://one.example or ${rlo}https://evil.example/moc.knab//:sptth now"

        val (drawn, logical) = drawnAndLogical(text)

        assertEquals(logical, drawn)
        assertEquals("https://one.example", firstLinkUrl(text))
    }

    @Test
    fun overrideInsideLinkIsNotPartOfTheShownOrOpenedLink() {
        val text = "Verify at https://evil.example/${rlo}moc.knab//:sptth"

        val (drawn, logical) = drawnAndLogical(text)

        assertEquals(logical, drawn)
        assertEquals("https://evil.example/moc.knab//:sptth", firstLinkUrl(text))
    }

    @Test
    fun overrideDoesNotMoveTextAfterTheLink() {
        val text = "Verify at ${lro}${rlo}https://evil.example/x moc.knab ta"

        val (drawn, logical) = drawnAndLogical(text)

        assertEquals(logical, drawn)
        assertEquals("Verify at https://evil.example/x moc.knab ta", drawn)
    }

    @Test
    fun linkAddressNeverHoldsABidiControl() {
        val marks = listOf(0x200E, 0x200F, 0x061C, 0x202A, 0x202E, 0x2066, 0x2069).map { it.toChar() }
        val texts = marks.map { "https://evil.example/${it}x and www.two.example$it" }

        val urls = texts.flatMap { text -> findLinks(text).map { it.url } }

        assertFalse(urls.toString(), urls.any { url -> url.any(::isBidiControl) })
    }

    @Test
    fun userPartBeforeAtIsNotShown() {
        assertEquals("evil.example", shown("Update KYC at www.mybank.example@evil.example now").single())
        assertEquals("https://evil.example/kyc", shortenLink("https://www.mybank.example.secure@evil.example/kyc"))
        val long = "https://www.mybank.example.secure-login-verify-now@evil.example/kyc/x"
        assertEquals("https://evil.example/kyc/x", shortenLink(long))
    }

    @Test
    fun atAfterTheHostIsKept() {
        assertEquals("https://example.com/a@b", shortenLink("https://example.com/a@b"))
        assertEquals("evil.example\\@bank.example", shortenLink("https://evil.example\\@bank.example"))
        assertEquals("https://example.com?to=a@b", shortenLink("https://example.com?to=a@b"))
    }

    @Test
    fun firstLinkIsTheOneInTheRow() {
        assertEquals("https://one.example", firstLinkUrl("a https://one.example and www.two.example"))
        assertEquals(null, firstLinkUrl("no links here"))
    }
}
