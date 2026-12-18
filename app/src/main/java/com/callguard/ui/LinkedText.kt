package com.callguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callguard.ui.theme.MonoFont

private val ROW_TEXT = TextStyle(fontFamily = MonoFont, fontSize = 12.sp, lineHeight = 16.sp)

/**
 * The text with every link from [findLinks] clickable, underlined and drawn in [linkColor]. A long link shows
 * shortened (see [shortenLink]). A link opens its full address when tapped, in the browser.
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
            withLink(LinkAnnotation.Url(link.url, style)) { append(shortenLink(text.substring(link.start, link.end))) }
            at = link.end
        }
        append(text.substring(at))
    }

/** The address of the first link in [text], or null. */
fun firstLinkUrl(text: String): String? = findLinks(text).firstOrNull()?.url

/**
 * Slim row under a message with a link: an accent bar, a link icon and the address in [muted]. Tapping it opens
 * the full [url] in the browser.
 */
@Composable
fun LinkRow(
    url: String,
    accent: Color,
    muted: Color,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Row(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable { uriHandler.openUri(url) }
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(2.dp).fillMaxHeight().background(accent))
        Icon(
            Icons.Filled.Link,
            contentDescription = null,
            tint = muted,
            modifier = Modifier.padding(start = 6.dp).size(14.dp),
        )
        Text(
            text = shortenLink(url.replace(Regex("^https?://", RegexOption.IGNORE_CASE), "")),
            style = ROW_TEXT,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}
