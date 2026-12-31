package com.callguard.ui.call

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals

/** The first node that matches is shown whole, after scrolling to it as a user can. */
internal fun SemanticsNodeInteractionsProvider.assertReachable(
    matcher: SemanticsMatcher,
    useUnmergedTree: Boolean = false,
) {
    // A scroll inside the screen's scroll, such as the suggestions, is brought into view first.
    val inner = hasScrollAction() and hasAnyAncestor(hasScrollAction()) and hasAnyDescendant(matcher)
    val inners = onAllNodes(inner, useUnmergedTree = true)
    repeat(inners.fetchSemanticsNodes().size) { inners[it].performScrollTo() }
    val node = onAllNodes(matcher, useUnmergedTree).onFirst()
    node.performScrollTo()
    val shown = node.fetchSemanticsNode()
    assertEquals(
        "${matcher.description} is cut off",
        shown.size.height.toFloat(),
        shown.boundsInRoot.height,
        1f,
    )
}

/** As [assertReachable], for a node of a lazy list, which is composed only near the part that shows. */
internal fun SemanticsNodeInteractionsProvider.assertReachableInList(matcher: SemanticsMatcher) {
    val list = onNode(hasScrollToNodeAction())
    // A list with no room would be scrolled for ever.
    list.assertHeightIsAtLeast(48.dp)
    list.performScrollToNode(matcher)
    assertReachable(matcher)
}
