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
private val CANDIDATE = Regex("""\b(?:https?://|www\.)\S*""", RegexOption.IGNORE_CASE)
private const val TRAILING_PUNCTUATION = ".,;:!?\"'"
private val CLOSERS = mapOf(')' to '(', ']' to '[', '>' to '<')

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
 * The link as shown in a bubble. A link of up to [max] characters is unchanged. A longer one loses its https://.
 * When it is still too long, its host is shown whole and its path is cut and ends with "…", so the shown text always
 * names the real domain. The link still opens the full address.
 */
fun shortenLink(
    text: String,
    max: Int = LINK_DISPLAY_MAX,
): String {
    val bare = text.replace(SCHEME, "")
    return when {
        text.length <= max -> text
        bare.length <= max -> bare
        else -> cutPath(bare, max)
    }
}

/** [bare] cut to [max] characters by its path. The host is never cut; a host longer than [max] is shown whole. */
private fun cutPath(
    bare: String,
    max: Int,
): String {
    val hostEnd = bare.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) bare.length else it }
    val host = bare.take(hostEnd)
    val room = max - host.length - 1
    return when {
        hostEnd == bare.length -> host
        room <= 0 -> "$host…"
        else -> host + bare.substring(hostEnd, hostEnd + room) + "…"
    }
}
