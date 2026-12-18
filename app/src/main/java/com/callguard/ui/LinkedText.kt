package com.callguard.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink

/**
 * The text with every link from [findLinks] clickable, underlined and drawn in [linkColor]. A link opens only when
 * tapped, in the browser.
 */
fun linkified(
    text: String,
    linkColor: Color = Color.Unspecified,
): AnnotatedString =
    buildAnnotatedString {
        val style = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        var at = 0
        for (link in findLinks(text)) {
            append(text.substring(at, link.start))
            withLink(LinkAnnotation.Url(link.url, style)) { append(text.substring(link.start, link.end)) }
            at = link.end
        }
        append(text.substring(at))
    }
