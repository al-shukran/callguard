package com.callguard.ui

/** A link in a message: its range in the text, and the address it opens. */
data class LinkSpan(
    val start: Int,
    val end: Int,
    val url: String,
)

private const val LINK_DISPLAY_MAX = 32
private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
private val LINK = Regex("""\b(?:https?://|www\.)\S*[^\s.,;:!?)"']""", RegexOption.IGNORE_CASE)

/**
 * Finds http(s):// and www. links in [text]. A www. link opens as https. Trailing . , ; : ! ? ) and quotes are
 * not part of the link.
 */
fun findLinks(text: String): List<LinkSpan> =
    LINK
        .findAll(text)
        .map { match ->
            val found = match.value
            val url = if (found.startsWith("www.", ignoreCase = true)) "https://$found" else found
            LinkSpan(match.range.first, match.range.last + 1, url)
        }.toList()

/**
 * The link as shown in a bubble. A link of up to [max] characters is unchanged. A longer one loses its https:// and,
 * when it is still too long, keeps its start and ends with "…". The link still opens the full address.
 */
fun shortenLink(
    text: String,
    max: Int = LINK_DISPLAY_MAX,
): String {
    if (text.length <= max) return text
    val bare = text.replace(SCHEME, "")
    return if (bare.length <= max) bare else bare.take(max - 1) + "…"
}
