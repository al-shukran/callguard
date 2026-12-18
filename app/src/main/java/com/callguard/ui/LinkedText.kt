package com.callguard.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

private val LINK_STYLE = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))

/** The text with every link from [findLinks] clickable. A link opens only when tapped, in the browser. */
fun linkified(text: String): AnnotatedString =
    buildAnnotatedString {
        var at = 0
        for (link in findLinks(text)) {
            append(text.substring(at, link.start))
            withLink(LinkAnnotation.Url(link.url, LINK_STYLE)) { append(text.substring(link.start, link.end)) }
            at = link.end
        }
        append(text.substring(at))
    }
