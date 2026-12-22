package com.callguard.ui

/** A link in a message: its range in the text, and the address it opens. */
data class LinkSpan(
    val start: Int,
    val end: Int,
    val url: String,
)

private const val LINK_DISPLAY_MAX = 32
private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
private val PREFIX = Regex("^(?:https?://|www\\.)", RegexOption.IGNORE_CASE)
private const val BIDI_EXPLICIT = "\u202A-\u202E\u2066-\u2069"
private const val BIDI_MARKS = "\u061C\u200E\u200F"

/** Bidi controls that override, embed or isolate the text after them: U+202A to U+202E and U+2066 to U+2069. */
private val EXPLICIT_BIDI = Regex("[$BIDI_EXPLICIT]")

/** Every bidi control: the explicit ones and the marks U+061C, U+200E and U+200F. */
private val ANY_BIDI = Regex("[$BIDI_EXPLICIT$BIDI_MARKS]")

/** A link ends at white space and at any bidi control, so the address a link opens never holds one. */
private val CANDIDATE = Regex("""\b(?:https?://|www\.)[^\s$BIDI_EXPLICIT$BIDI_MARKS]*""", RegexOption.IGNORE_CASE)
private const val AUTHORITY_END = "/?#\\"
private const val TRAILING_PUNCTUATION = ".,;:!?\"'"
private val CLOSERS = mapOf(')' to '(', ']' to '[', '>' to '<')

/**
 * [text] without the bidi controls that override, embed or isolate the text after them. Such a control in a received
 * text can make a link draw in another order than the address it opens. The marks U+061C, U+200E and U+200F stay, so
 * Arabic, Hebrew and Urdu texts still draw correctly.
 */
fun withoutBidiOverrides(text: String): String = text.replace(EXPLICIT_BIDI, "")

/**
 * Finds http(s):// and www. links in [text]. A www. link opens as https. Trailing . , ; : ! ? and quotes are not part
 * of the link. A trailing ) ] or > is not part of the link unless its opening character is also in the link, so
 * balanced parentheses such as in Foo_(bar) stay in it.
 */
fun findLinks(text: String): List<LinkSpan> =
    CANDIDATE
        .findAll(text)
        .mapNotNull { match ->
            val end = trimmedEnd(match.value)
            val found = match.value.take(end)
            val prefix = PREFIX.find(found) ?: return@mapNotNull null
            if (found.length == prefix.value.length) return@mapNotNull null
            val url = if (found.startsWith("www.", ignoreCase = true)) "https://$found" else found
            LinkSpan(match.range.first, match.range.first + end, url)
        }.toList()

/** The length of [text] without the characters that end a sentence or wrap a link, such as "." or an unmatched ")". */
private fun trimmedEnd(text: String): Int {
    var end = text.length
    while (end > 0 && isTrailingNoise(text.take(end))) end--
    return end
}

private fun isTrailingNoise(text: String): Boolean {
    val last = text.last()
    return when (last) {
        in TRAILING_PUNCTUATION -> true
        in CLOSERS -> text.count { it == last } > text.count { it == CLOSERS.getValue(last) }
        else -> false
    }
}

/**
 * The link as shown in a bubble. Bidi controls are removed, and a user part before "@" in the address is not shown,
 * because the link opens the host after it. A link of up to [max] characters is otherwise unchanged. A longer one
 * loses its https://. When it is still too long, its host is shown whole and its path is cut and ends with "…", so the
 * shown text always names the real domain. The link still opens the full address.
 */
fun shortenLink(
    text: String,
    max: Int = LINK_DISPLAY_MAX,
): String {
    val shown = withoutUserPart(text.replace(ANY_BIDI, ""))
    val bare = shown.replace(SCHEME, "")
    return when {
        shown.length <= max -> shown
        bare.length <= max -> bare
        else -> cutPath(bare, max)
    }
}

/**
 * [link] without the user part of its address: in https://name@host/path a browser opens host, so name@ is dropped.
 * The address part ends at the first / ? # or \, as it does in a browser.
 */
private fun withoutUserPart(link: String): String {
    val scheme = SCHEME.find(link)?.value.orEmpty()
    val rest = link.substring(scheme.length)
    val authorityEnd = rest.indexOfFirst { it in AUTHORITY_END }.let { if (it < 0) rest.length else it }
    val at = rest.lastIndexOf('@', authorityEnd - 1)
    return if (at < 0) link else scheme + rest.substring(at + 1)
}

/** [bare] cut to [max] characters by its path. The host is never cut; a host longer than [max] is shown whole. */
private fun cutPath(
    bare: String,
    max: Int,
): String {
    val hostEnd = bare.indexOfFirst { it in AUTHORITY_END }.let { if (it < 0) bare.length else it }
    val host = bare.take(hostEnd)
    val room = max - host.length - 1
    return when {
        hostEnd == bare.length -> host
        room <= 0 -> "$host…"
        else -> host + bare.substring(hostEnd, hostEnd + room) + "…"
    }
}
