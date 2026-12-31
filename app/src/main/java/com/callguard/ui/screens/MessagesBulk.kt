package com.callguard.ui.screens

import android.content.Context
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.callguard.AppGraph
import com.callguard.messaging.ListFilter
import com.callguard.messaging.MessageNotifier
import com.callguard.messaging.SmsProvider
import com.callguard.messaging.isDefaultSmsApp
import com.callguard.messaging.kindLabel
import com.callguard.spam.classify.SmsKind
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgChip
import com.callguard.ui.components.CgDivider
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.CgMenu
import com.callguard.ui.components.CgMenuItem
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.SMALL_FONT_CAP
import com.callguard.ui.components.TITLE_FONT_CAP
import com.callguard.ui.components.TopBar
import com.callguard.ui.components.pressScale
import com.callguard.ui.theme.CgTheme

/** spec.md, "Components": how faint a disabled control is. */
private const val DISABLED_ALPHA = 0.38f

/** The side padding of a link button. */
private val LINK_SIDE = 4.dp

/** The gap between the More menu and the bar it opens above. */
private val MENU_GAP = 4.dp

/**
 * Selection mode of the Messages list. While it is on, the picked rows take one bulk action. A row is picked by its
 * number, so a pick survives a reload of the list.
 */
internal class Selection {
    /** True while selection mode is on. */
    var active by mutableStateOf(false)
        private set

    /** The picked numbers, in e164 form. A pick on a row that is out of view stays until selection ends. */
    var picked by mutableStateOf<Set<String>>(emptySet())
        private set

    /** True after DELETE is pressed, until the user confirms or cancels. */
    var confirmingDelete by mutableStateOf(false)

    fun start() {
        active = true
        picked = emptySet()
        confirmingDelete = false
    }

    fun stop() {
        active = false
        picked = emptySet()
        confirmingDelete = false
    }

    fun toggle(key: String) {
        picked = if (key in picked) picked - key else picked + key
    }

    /** Picks every visible row. When every visible row is picked already, it clears them instead. */
    fun toggleAll(visible: List<ListRow>) {
        val keys = visible.mapTo(mutableSetOf()) { it.conversation.number.e164 }
        picked = if (allPicked(visible)) picked - keys else picked + keys
    }

    /** The visible rows that are picked. */
    fun chosen(visible: List<ListRow>): List<ListRow> = visible.filter { it.conversation.number.e164 in picked }

    /** True when there is a visible row and every visible row is picked. */
    fun allPicked(visible: List<ListRow>): Boolean = visible.isNotEmpty() && chosen(visible).size == visible.size

    /** Ends selection and returns the picked visible rows. It returns none when selection is off. */
    fun take(visible: List<ListRow>): List<ListRow> {
        if (!active) return emptyList()
        val rows = chosen(visible)
        stop()
        return rows
    }
}

/** Keeps the filter across a rotation as names: one name per picked kind. */
internal val listFilterSaver: Saver<ListFilter, Any> =
    listSaver<ListFilter, String>(
        save = { it.kinds.map { kind -> kind.name } },
        restore = { saved -> ListFilter(kinds = saved.mapTo(mutableSetOf()) { SmsKind.valueOf(it) }) },
    )

/**
 * The kind chips under the caption: one chip per kind in [kinds], which are the kinds the open tab holds. Any number
 * of kinds may be picked, and none means every kind.
 */
@Composable
internal fun FilterBar(
    kinds: List<SmsKind>,
    filter: ListFilter,
    onChange: (ListFilter) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = CgGutter, end = CgGutter, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        kinds.forEach { kind ->
            CgChip(
                text = kindLabel(kind),
                selected = kind in filter.kinds,
                onClick = { onChange(filter.toggleKind(kind)) },
                role = Role.Checkbox,
            )
        }
    }
}

/** The caption line under the tabs. It says what the tab holds, and Select sits at its right end. */
@Composable
internal fun TabCaption(
    caption: String,
    onStartSelect: () -> Unit,
) {
    Row(
        // The link button pads its words, so the end gutter is that much smaller.
        Modifier.fillMaxWidth().padding(start = CgGutter, end = CgGutter - LINK_SIDE),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = caption,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            color = CgTheme.colors.ink2,
            style = CgTheme.type.small,
        )
        CaptionAction("Select", onStartSelect)
    }
}

/**
 * The bar that takes the place of the title and the search while picking: Done, the chosen count and Select all. It
 * draws nothing outside selection mode.
 */
@Composable
internal fun SelectTopBar(
    selection: Selection,
    visible: List<ListRow>,
) {
    if (!selection.active) return
    TopBar(
        title = "${selection.chosen(visible).size} selected",
        selecting = true,
        navigation = { CgIconButton(Icons.Filled.Close, "Done", { selection.stop() }, tint = CgTheme.colors.ink) },
        actions = {
            // The words end at the gutter: the bar pads 8 dp and the link button 4 dp.
            FontScaleCap(TITLE_FONT_CAP) {
                CaptionAction(
                    "Select all",
                    { selection.toggleAll(visible) },
                    Modifier.padding(end = CgGutter - 8.dp - LINK_SIDE),
                )
            }
        },
    )
}

@Composable
private fun CaptionAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CgButton(label, onClick, modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp), kind = ButtonKind.LINK)
}

/** The round mark before a row's avatar in selection mode: a check when picked, a ring when not. */
@Composable
internal fun SelectionMark(selected: Boolean) {
    val colors = CgTheme.colors
    Box(Modifier.width(40.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier
                .testTag("selection-mark")
                .size(28.dp)
                .clip(CircleShape)
                .background(if (selected) colors.primary else Color.Transparent)
                .border(1.dp, if (selected) colors.primary else colors.edge, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/**
 * The bar above the tab bar in selection mode. It acts on the chosen rows: Mark read, Block, Delete, and More, which
 * opens Allow sender (Move to inbox on the quiet tab), Mark as spam and Not spam. Delete asks first, in the bar.
 * Every action is disabled while no row is chosen.
 */
@Composable
internal fun SelectionBar(
    modifier: Modifier,
    quiet: Boolean,
    chosen: Int,
    confirming: Boolean,
    onRead: () -> Unit,
    onBlock: () -> Unit,
    onAllow: () -> Unit,
    onSpam: () -> Unit,
    onNotSpam: () -> Unit,
    onAskDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
) {
    val enabled = chosen > 0
    var menuOpen by remember { mutableStateOf(false) }
    Column(modifier.testTag("selection-bar").fillMaxWidth().background(CgTheme.colors.island)) {
        CgDivider()
        if (confirming) {
            ConfirmBulkDelete(chosen, onConfirmDelete, onCancelDelete)
        } else {
            Box {
                Row(Modifier.fillMaxWidth().padding(8.dp)) {
                    BarAction("Mark read", Icons.Filled.DoneAll, enabled, onRead)
                    BarAction("Block", Icons.Filled.Block, enabled, onBlock)
                    BarAction("Delete", Icons.Filled.Delete, enabled, onAskDelete, danger = true)
                    BarAction("More", Icons.Filled.MoreVert, enabled, { menuOpen = true })
                }
                // A point just above the end of the bar, so the menu opens upwards from the bar and not over it.
                Box(Modifier.align(Alignment.TopEnd).offset(y = -MENU_GAP).padding(end = 8.dp)) {
                    CgMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                        CgMenuItem(if (quiet) "Move to inbox" else "Allow sender", onAllow)
                        CgMenuItem("Mark as spam", onSpam)
                        CgMenuItem("Not spam", onNotSpam)
                    }
                }
            }
        }
    }
}

/** One action of the selection bar: its icon over its label. Disabled, it dims and ignores taps. */
@Composable
private fun RowScope.BarAction(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    val color = if (danger) CgTheme.colors.danger else CgTheme.colors.ink
    val source = remember { MutableInteractionSource() }
    Column(
        modifier =
            Modifier
                .weight(1f)
                .pressScale(source)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clickable(
                    interactionSource = source,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).heightIn(min = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = color)
        FontScaleCap(SMALL_FONT_CAP) {
            Text(label, style = CgTheme.type.label, color = color, textAlign = TextAlign.Center)
        }
    }
}

/** The question the bar asks before it deletes, with Cancel and Delete. */
@Composable
private fun ConfirmBulkDelete(
    chosen: Int,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val noun = if (chosen == 1) "conversation" else "conversations"
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = CgGutter, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Delete $chosen $noun? Texts leave this phone.",
            style = CgTheme.type.small,
            color = CgTheme.colors.danger,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CgButton("Cancel", onCancel, Modifier.weight(1f), kind = ButtonKind.OUTLINE)
            CgButton("Delete", onConfirm, Modifier.weight(1f), tone = ButtonTone.DANGER, enabled = chosen > 0)
        }
    }
}

/** Marks one conversation read and clears its notification. Runs off the main thread. */
internal fun markRowRead(
    context: Context,
    row: ListRow,
) {
    val number = row.conversation.number
    if (isDefaultSmsApp(context)) SmsProvider.markRead(context, number)
    MessageNotifier.cancel(context, number)
}

/**
 * Records the user's spam or not-spam mark for one conversation, then teaches the classifier its latest received text.
 * Runs off the main thread.
 */
internal fun markRowSpam(
    graph: AppGraph,
    row: ListRow,
    spam: Boolean,
) {
    graph.spamPolicy.mark(row.conversation.number, spam)
    row.incoming?.let { graph.learnSms(it.sender, it.body, spam) }
}

/**
 * Deletes one conversation: its texts in the provider, its log entries, and its notification. Runs off the main
 * thread.
 */
internal fun deleteRow(
    context: Context,
    graph: AppGraph,
    row: ListRow,
) {
    val number = row.conversation.number
    SmsProvider.deleteConversation(context, number)
    graph.repos.messages.deleteFor(number.e164)
    MessageNotifier.cancel(context, number)
}
