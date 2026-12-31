package com.callguard.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.callguard.AppGraph
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.messaging.Conversation
import com.callguard.messaging.IncomingText
import com.callguard.messaging.ListFilter
import com.callguard.messaging.SmsProvider
import com.callguard.messaging.groupConversations
import com.callguard.messaging.isDefaultSmsApp
import com.callguard.messaging.isSpamVerdict
import com.callguard.messaging.kindsShown
import com.callguard.messaging.latestIncoming
import com.callguard.messaging.latestLogEntries
import com.callguard.messaging.matchesQuery
import com.callguard.messaging.senderKey
import com.callguard.messaging.splitConversations
import com.callguard.messaging.verdictCaption
import com.callguard.prefs.SenderRing
import com.callguard.spam.SpamSource
import com.callguard.spam.classify.SmsVerdict
import com.callguard.ui.components.ActionRow
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgCard
import com.callguard.ui.components.CgDivider
import com.callguard.ui.components.CgFab
import com.callguard.ui.components.CgFabListPadding
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.EmptyState
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.OutcomeTag
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.ScreenTitle
import com.callguard.ui.components.SearchField
import com.callguard.ui.components.SheetAction
import com.callguard.ui.components.SheetHeader
import com.callguard.ui.components.SheetOverlay
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.listTimeLabel
import com.callguard.ui.rememberPlaceCall
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAB_INBOX = 0
private const val TAB_QUIET = 1

/** The line under the selected tab spans this share of the tab's width. */
private const val TAB_LINE_WIDTH = 0.5f

/** A burst of list changes waits this long, then the list reloads once. */
private const val RELOAD_DELAY_MS = 150L

/** The caption under the tabs, by tab. */
private const val INBOX_CAPTION = "From contacts & trusted senders · Red count is unread"
private const val QUIET_CAPTION = "Spam, held-back & blocked senders · No alerts"

/**
 * One conversation row: the conversation, its contact name, and whether the sender is blocked. [incoming] is the text
 * that [verdict] scores. It is the newest received text, or the newest logged text of a quiet sender with no thread.
 */
internal data class ListRow(
    val conversation: Conversation,
    val name: String?,
    val blocked: Boolean,
    val incoming: IncomingText?,
    val verdict: SmsVerdict?,
)

internal data class MessagesModel(
    val inbox: List<ListRow>,
    val quiet: List<ListRow>,
)

/**
 * The messages list: conversations from the SMS provider, one row per sender, plus the quiet inbox of held-back and
 * blocked senders. Long-press a row for its actions. The filter chips narrow the tab by kind. Select
 * picks many rows for one bulk action. The floating button starts a new message. The last list loaded is kept in the
 * graph, so a return here shows it at once while it refreshes.
 */
@Composable
fun MessagesScreen(
    onOpenThread: (String) -> Unit = {},
    onCompose: () -> Unit = {},
) {
    val context = LocalContext.current
    val graph = CallGuardApp.graph(context)
    val scope = rememberCoroutineScope()
    val logs by graph.repos.messages
        .observe()
        .collectAsStateWithLifecycle()
    val settings by graph.settingsStore.settings.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(TAB_INBOX) }
    var query by rememberSaveable { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }
    var sheetRow by remember { mutableStateOf<ListRow?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var filter by rememberSaveable(stateSaver = listFilterSaver) { mutableStateOf(ListFilter()) }
    val selection = remember { Selection() }

    val placeCall = rememberPlaceCall()
    val smsRole = remember { context.getSystemService(RoleManager::class.java) }
    val smsRoleAvailable = remember { smsRole.isRoleAvailable(RoleManager.ROLE_SMS) }
    var isDefault by remember { mutableStateOf(isDefaultSmsApp(context)) }
    var readGranted by remember { mutableStateOf(hasSmsPermission(context, Manifest.permission.READ_SMS)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isDefault = isDefaultSmsApp(context)
        readGranted = hasSmsPermission(context, Manifest.permission.READ_SMS)
    }
    val roleLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            isDefault = isDefaultSmsApp(context)
        }
    val readLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            readGranted = granted
            revision++
        }

    // Texts arriving or leaving change the provider; the list reloads when that happens.
    DisposableEffect(Unit) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    revision++
                }
            }
        context.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    // The last list loaded, kept in the graph. It is null only until the first load lands.
    val cached by graph.messagesModel.collectAsStateWithLifecycle()
    val model = cached ?: MessagesModel(emptyList(), emptyList())
    // A change restarts this effect, so a burst of changes waits out the delay and loads once. The cached list stays on
    // screen until the next load replaces it.
    LaunchedEffect(revision, settings, logs, readGranted) {
        delay(RELOAD_DELAY_MS)
        graph.messagesModel.value = withContext(Dispatchers.IO) { loadModel(context, graph) }
    }
    val rows = if (tab == TAB_INBOX) model.inbox else model.quiet
    val visible = filteredRows(rows, query, filter)
    val unread = model.inbox.sumOf { it.conversation.unread }
    val now = System.currentTimeMillis()

    fun act(block: () -> Unit) {
        scope.launch {
            withContext(Dispatchers.IO) { block() }
            revision++
        }
    }

    fun closeSheet() {
        sheetOpen = false
        confirmDelete = false
    }

    // One bulk action runs on the picked rows in one background pass. Selection mode ends with it.
    fun bulk(action: (ListRow) -> Unit) {
        val targets = selection.take(visible)
        act { targets.forEach(action) }
    }

    BackHandler(enabled = selection.active) { selection.stop() }

    Box(modifier = Modifier.fillMaxSize()) {
        // While picking, the top bar and the action bar sit outside the list, so they stay in view.
        Column(Modifier.fillMaxSize()) {
            SelectTopBar(selection, visible)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = listBottomPadding(selection.active)),
            ) {
                item(key = "header") {
                    MsgTop(selection.active, unread = unread, query = query, onQueryChange = { query = it })
                }
                if (smsRoleAvailable && !isDefault) {
                    item(key = "default-banner") {
                        SmsBanner(
                            message = "Non-contact texts can be held back only when CallGuard is the default SMS app",
                            button = "Set as default SMS app to block texts",
                            onRequest = { roleLauncher.launch(smsRole.createRequestRoleIntent(RoleManager.ROLE_SMS)) },
                        )
                    }
                }
                if (!readGranted) {
                    item(key = "read-banner") {
                        SmsBanner(
                            message = "Grant Read SMS to see your text conversations",
                            button = "Grant Read SMS",
                            onRequest = { readLauncher.launch(Manifest.permission.READ_SMS) },
                        )
                    }
                }
                item(key = "tabs") {
                    MsgTabs(
                        selected = tab,
                        inboxUnread = unread,
                        quietCount = model.quiet.size,
                        selecting = selection.active,
                        onSelect = {
                            tab = it
                            closeSheet()
                            selection.stop()
                            // Each tab has its own kinds, so a filter from the other tab does not carry over.
                            filter = ListFilter()
                        },
                        onStartSelect = { selection.start() },
                    )
                }
                val kinds = kindsShown(rows.map { it.verdict }, filter.kinds)
                if (kinds.isNotEmpty()) {
                    item(key = "filters") {
                        FilterBar(kinds = kinds, filter = filter, onChange = { filter = it })
                    }
                }
                val emptyText =
                    emptyListLabel(
                        loaded = cached != null,
                        visibleRows = visible.size,
                        query = query,
                        quiet = tab == TAB_QUIET,
                        filtered = hiddenByFilter(rows, filter),
                    )
                if (emptyText != null) {
                    item(key = "empty") { EmptyState(emptyText) }
                }
                items(visible, key = { it.conversation.number.e164 }) { row ->
                    val key = row.conversation.number.e164
                    ConversationRowItem(
                        row = row,
                        quiet = tab == TAB_QUIET,
                        now = now,
                        selecting = selection.active,
                        selected = key in selection.picked,
                        onOpen = { onOpenThread(key) },
                        onLongPress = {
                            sheetRow = row
                            confirmDelete = false
                            sheetOpen = true
                        },
                        onToggle = { selection.toggle(key) },
                        onMoveToInbox = { act { graph.settingsStore.allow(row.conversation.number) } },
                    )
                }
            }

            // Bulk actions for the picked rows. They take the place of the floating button while picking.
            if (selection.active) {
                SelectionBar(
                    modifier = Modifier,
                    quiet = tab == TAB_QUIET,
                    chosen = selection.chosen(visible).size,
                    confirming = selection.confirmingDelete,
                    onRead = { bulk { markRowRead(context, it) } },
                    onBlock = { bulk { graph.settingsStore.block(it.conversation.number) } },
                    onAllow = { bulk { graph.settingsStore.allow(it.conversation.number) } },
                    onSpam = { bulk { markRowSpam(graph, it, spam = true) } },
                    onNotSpam = { bulk { markRowSpam(graph, it, spam = false) } },
                    onAskDelete = { selection.confirmingDelete = true },
                    onConfirmDelete = { bulk { deleteRow(context, graph, it) } },
                    onCancelDelete = { selection.confirmingDelete = false },
                )
            }
        }

        // The conversation sheet over its scrim. Its content stays while it animates out.
        SheetOverlay(open = sheetOpen, onDismiss = ::closeSheet) {
            sheetRow?.let { row ->
                val number = row.conversation.number
                ConversationSheet(
                    row = row,
                    quiet = tab == TAB_QUIET,
                    confirming = confirmDelete,
                    ring = settings.senderRing[senderKey(number.e164)],
                    onCall = {
                        placeCall(number.e164)
                        closeSheet()
                    },
                    onMarkRead = {
                        act { markRowRead(context, row) }
                        closeSheet()
                    },
                    onBlock = {
                        act { graph.settingsStore.block(number) }
                        closeSheet()
                    },
                    onAllow = {
                        act { graph.settingsStore.allow(number) }
                        closeSheet()
                    },
                    onRing = {
                        act { graph.settingsStore.toggleSenderRing(senderKey(number.e164), SenderRing.RING) }
                        closeSheet()
                    },
                    onMute = {
                        act { graph.settingsStore.toggleSenderRing(senderKey(number.e164), SenderRing.MUTE) }
                        closeSheet()
                    },
                    onAskDelete = { confirmDelete = true },
                    onConfirmDelete = {
                        act { deleteRow(context, graph, row) }
                        closeSheet()
                    },
                    onCancelDelete = { confirmDelete = false },
                )
            }
        }

        // Hidden under the conversation sheet, which would otherwise be drawn beneath it, and while picking rows.
        if (fabShown(sheetOpen, selection.active)) {
            CgFab(Icons.Filled.Add, "New message", onCompose, Modifier.align(Alignment.BottomEnd))
        }
    }
}

/** The rows that match the search and pass the filter, in their order. */
private fun filteredRows(
    rows: List<ListRow>,
    query: String,
    filter: ListFilter,
): List<ListRow> =
    rows.filter {
        matchesQuery(query, it.name, it.conversation.number.e164, it.conversation.snippet) &&
            filter.matches(it.verdict)
    }

/** True when the filter is on and the tab has rows, so the filter may be what hides them all. */
private fun hiddenByFilter(
    rows: List<ListRow>,
    filter: ListFilter,
): Boolean = filter.active && rows.isNotEmpty()

/** The room the list keeps at its end for the floating button. While picking, the bar sits under the list instead. */
private fun listBottomPadding(selecting: Boolean): Dp = if (selecting) 0.dp else CgFabListPadding

/** The user's own spam mark for a number: true for spam, false for not spam, or null when the user never marked it. */
private fun userSpamMark(
    graph: AppGraph,
    e164: String,
): Boolean? {
    val mark = graph.repos.reputation.get(PhoneNumber(e164)) ?: return null
    return if (mark.source == SpamSource.USER) mark.isSpam else null
}

/** The floating button shows unless a sheet covers it or rows are being picked. */
private fun fabShown(
    sheetOpen: Boolean,
    selecting: Boolean,
): Boolean = !sheetOpen && !selecting

/**
 * Reads the provider and the message log, scores each sender's newest received text, then splits and names the
 * conversations. Runs off the main thread.
 */
private fun loadModel(
    context: Context,
    graph: AppGraph,
): MessagesModel {
    val settings = graph.settingsStore.settings.value
    val texts = SmsProvider.conversationRows(context)
    val logs = graph.repos.messages.recent(Int.MAX_VALUE)
    val received = latestIncoming(texts)
    val logNewest = latestLogEntries(logs)
    // The newest received text per sender. A quiet sender with no provider thread has only its logged texts.
    val incoming = HashMap<String, IncomingText?>()
    val verdicts = HashMap<String, SmsVerdict?>()

    fun incomingFor(key: String): IncomingText? =
        incoming.getOrPut(key) {
            received[key] ?: logNewest[key]?.let { IncomingText(sender = it.number, body = it.body) }
        }

    fun verdictFor(key: String): SmsVerdict? {
        val text = incomingFor(key) ?: return null
        return verdicts.getOrPut(key) { graph.smsClassifier.classify(text.sender, text.body) }
    }

    val split =
        splitConversations(
            conversations = groupConversations(texts),
            logs = logs,
            allowList = settings.allowList,
            blockList = settings.blockList,
            // The user's own spam mark for a number, if there is one. It decides which list the sender is in.
            userMark = { e164 -> userSpamMark(graph, e164) },
            // Like the filter policy, the spam score never moves a contact.
            spamScored = { e164 ->
                verdictFor(e164)?.let(::isSpamVerdict) == true && !graph.isInContacts(PhoneNumber(e164))
            },
        )

    fun row(c: Conversation): ListRow {
        val key = c.number.e164
        return ListRow(
            conversation = c,
            name = graph.resolutionPolicy.resolve(c.number).name,
            blocked = key in settings.blockList,
            incoming = incomingFor(key),
            verdict = verdictFor(key),
        )
    }
    return MessagesModel(inbox = split.inbox.map { row(it) }, quiet = split.quiet.map { row(it) })
}

/**
 * The text for an empty list, or null when there is nothing to say: rows are showing, or the first load has not
 * finished. A search or a filter with no hits says so. A blank search counts as no search.
 */
internal fun emptyListLabel(
    loaded: Boolean,
    visibleRows: Int,
    query: String,
    quiet: Boolean,
    filtered: Boolean = false,
): String? =
    when {
        !loaded || visibleRows > 0 -> null
        query.isNotBlank() || filtered -> "No matches"
        quiet -> "No spam"
        else -> "No texts yet"
    }

/** The title and the search field. While picking, the top bar takes their place. */
@Composable
private fun MsgTop(
    selecting: Boolean,
    unread: Int,
    query: String,
    onQueryChange: (String) -> Unit,
) {
    if (selecting) {
        // A list item with no height loses its place, and the title would come back scrolled out of view.
        Spacer(Modifier.height(1.dp))
    } else {
        MsgHeader(unread = unread)
        MsgSearch(query = query, onQueryChange = onQueryChange)
    }
}

@Composable
private fun MsgHeader(unread: Int) {
    ScreenTitle(
        title = "Messages",
        subtitle = if (unread > 0) "Screened by CallGuard · $unread unread" else "Screened by CallGuard",
    )
}

@Composable
private fun MsgSearch(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val clear: @Composable () -> Unit = {
        CgIconButton(Icons.Filled.Close, "Clear search", { onQueryChange("") }, tint = CgTheme.colors.ink2)
    }
    SearchField(
        value = query,
        onValueChange = onQueryChange,
        hint = "Search",
        modifier = Modifier.padding(start = CgGutter, end = CgGutter, top = 16.dp),
        trailing = clear.takeIf { query.isNotEmpty() },
    )
}

/** A card that says what is missing, with the button that asks the system for the permission or role. */
@Composable
private fun SmsBanner(
    message: String,
    button: String,
    onRequest: () -> Unit,
) {
    CgCard(Modifier.padding(top = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = message, style = CgTheme.type.small, color = CgTheme.colors.ink2)
            CgButton(button, onRequest, Modifier.fillMaxWidth(), kind = ButtonKind.OUTLINE)
        }
    }
}

@Composable
private fun MsgTabs(
    selected: Int,
    inboxUnread: Int,
    quietCount: Int,
    selecting: Boolean,
    onSelect: (Int) -> Unit,
    onStartSelect: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = CgGutter).selectableGroup()) {
            MsgTab(
                label = "Inbox",
                count = inboxUnread,
                selected = selected == TAB_INBOX,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(TAB_INBOX) },
            )
            MsgTab(
                label = "Spam",
                count = quietCount,
                selected = selected == TAB_QUIET,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(TAB_QUIET) },
            )
        }
        CgDivider(Modifier.padding(horizontal = CgGutter))
        if (selecting) {
            // The top bar holds the count, so only the space above the kind chips is left.
            Spacer(Modifier.height(8.dp))
        } else {
            TabCaption(if (selected == TAB_INBOX) INBOX_CAPTION else QUIET_CAPTION, onStartSelect)
        }
    }
}

/** One tab: its name and count. The selected one has a line under its middle half. */
@Composable
private fun MsgTab(
    label: String,
    count: Int,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = CgTheme.colors
    Box(modifier.heightIn(min = 48.dp).selectable(selected = selected, role = Role.Tab, onClick = onClick)) {
        Row(
            modifier = Modifier.align(Alignment.Center).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = CgTheme.type.rowTitle, color = if (selected) colors.ink else colors.ink2)
            if (count > 0) CountBadge(count)
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(TAB_LINE_WIDTH)
                    .height(3.dp)
                    .background(colors.spark),
            )
        }
    }
}

/** Red count: unread texts on the inbox tab and its rows, conversations on the quiet tab. */
@Composable
private fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(CgTheme.colors.danger)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = count.toString(), style = CgTheme.type.tag, color = CgTheme.colors.onDanger)
    }
}

/** One conversation. At a large font the end of the row moves under the text and flows in one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConversationRowItem(
    row: ListRow,
    quiet: Boolean,
    now: Long,
    selecting: Boolean,
    selected: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggle: () -> Unit,
    onMoveToInbox: () -> Unit,
) {
    val c = row.conversation
    val large = isLargeFont()
    val weight = if (c.unread > 0) FontWeight.Bold else FontWeight.SemiBold
    val quietLine: @Composable RowScope.() -> Unit = {
        OutcomeTag(if (row.blocked) "BLOCKED" else "QUIET")
        // The inline move is left out while picking, so a tap on the row always picks it.
        if (!selecting) {
            CgButton("Move to inbox", onMoveToInbox, kind = ButtonKind.OUTLINE, small = true)
        }
    }
    MonoRow(
        title = row.name ?: displayNumber(c.number.e164),
        titleStyle = CgTheme.type.rowTitle.copy(fontWeight = weight),
        subtitle = c.snippet,
        subtitleMaxLines = 1,
        leading = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (selecting) SelectionMark(selected)
                PillAvatar(initials = initialsOf(row.name), dashed = row.name == null)
            }
        },
        trailing = {
            if (large) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RowTrail(row, quiet, now, Modifier.align(Alignment.CenterVertically))
                }
            } else {
                RowTrail(row, quiet, now)
            }
        },
        // In selection mode a tap picks the row, and a long press does nothing.
        onClick = if (selecting) onToggle else onOpen,
        onLongClick = if (selecting) null else onLongPress,
        below = quietLine.takeIf { quiet },
        topAligned = true,
    )
}

/** The end of a row: the time, the kind (with the spam score on the quiet tab), then the unread count on the inbox. */
@Composable
private fun RowTrail(
    row: ListRow,
    quiet: Boolean,
    now: Long,
    modifier: Modifier = Modifier,
) {
    val c = row.conversation
    val colors = CgTheme.colors
    Text(text = listTimeLabel(c.timestamp, now), modifier = modifier, style = CgTheme.type.time, color = colors.ink2)
    row.verdict?.let { verdict ->
        Text(
            text = verdictCaption(verdict, withScore = quiet),
            modifier = modifier,
            style = CgTheme.type.label,
            color = if (quiet && isSpamVerdict(verdict)) colors.danger else colors.ink2,
            maxLines = 1,
        )
    }
    if (!quiet && c.unread > 0) CountBadge(c.unread, modifier)
}

/** Actions for one conversation. Delete asks for confirmation inside the sheet before it removes anything. */
@Composable
private fun ConversationSheet(
    row: ListRow,
    quiet: Boolean,
    confirming: Boolean,
    ring: SenderRing?,
    onCall: () -> Unit,
    onMarkRead: () -> Unit,
    onBlock: () -> Unit,
    onAllow: () -> Unit,
    onRing: () -> Unit,
    onMute: () -> Unit,
    onAskDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
) {
    val number = displayNumber(row.conversation.number.e164)
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = CgGutter, end = CgGutter, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SheetHeader(
            title = row.name ?: number,
            modifier = Modifier.padding(bottom = 4.dp),
            number = number.takeIf { row.name != null },
        )
        if (confirming) {
            Text(
                text = "Delete this conversation? Texts leave this phone.",
                style = CgTheme.type.small,
                color = CgTheme.colors.danger,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CgButton("Cancel", onCancelDelete, Modifier.weight(1f), kind = ButtonKind.OUTLINE)
                CgButton("Delete", onConfirmDelete, Modifier.weight(1f), tone = ButtonTone.DANGER)
            }
        } else {
            ActionRow(
                listOf(
                    SheetAction("Mark read", Icons.Filled.DoneAll, onClick = onMarkRead),
                    SheetAction("Block", Icons.Filled.Block, danger = true, onClick = onBlock),
                ),
            )
            ActionRow(
                listOf(
                    SheetAction(if (quiet) "Move to inbox" else "Allow", Icons.Filled.Check, onClick = onAllow),
                    SheetAction(ringLabel(ring), Icons.Filled.Notifications, onClick = onRing),
                    SheetAction(muteLabel(ring), Icons.Filled.NotificationsOff, onClick = onMute),
                ),
            )
            ActionRow(
                listOf(
                    SheetAction("Call", Icons.Filled.Call, onClick = onCall),
                    SheetAction("Delete conversation", Icons.Filled.Delete, danger = true, onClick = onAskDelete),
                ),
            )
        }
    }
}

/** The ring action's label. It reads as clearing the ring when this sender already rings. */
private fun ringLabel(ring: SenderRing?): String = if (ring == SenderRing.RING) "Stop always ringing" else "Always ring"

/** The mute action's label. It reads as clearing the mute when this sender is muted. */
private fun muteLabel(ring: SenderRing?): String = if (ring == SenderRing.MUTE) "Unmute" else "Mute sender"

private fun hasSmsPermission(
    context: Context,
    permission: String,
): Boolean = context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
