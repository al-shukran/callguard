package com.callguard.ui

/** A link in a message: its range in the text, and the address it opens. */
data class LinkSpan(
    val start: Int,
    val end: Int,
    val url: String,
)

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
