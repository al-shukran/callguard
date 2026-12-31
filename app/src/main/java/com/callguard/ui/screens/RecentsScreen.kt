package com.callguard.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Report
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.callguard.CallGuardApp
import com.callguard.calllog.CallKind
import com.callguard.calllog.RecentCall
import com.callguard.calllog.hasReadCallLog
import com.callguard.calllog.mergeRecentCalls
import com.callguard.calllog.readSystemCalls
import com.callguard.core.PhoneNumber
import com.callguard.core.PhoneNumbers
import com.callguard.identity.SourceKind
import com.callguard.identity.confidence
import com.callguard.ui.call.SHORT_TAB_HEIGHT
import com.callguard.ui.components.ActionSheet
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgCard
import com.callguard.ui.components.CgChip
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgTag
import com.callguard.ui.components.EmptyState
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.OutcomeTag
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.ScreenTitle
import com.callguard.ui.components.SectionLetter
import com.callguard.ui.components.SheetAction
import com.callguard.ui.components.SheetOverlay
import com.callguard.ui.components.SourceChip
import com.callguard.ui.components.TagKind
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.dayLabel
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.rememberPlaceCall
import com.callguard.ui.screenLabel
import com.callguard.ui.shareText
import com.callguard.ui.startSafely
import com.callguard.ui.theme.CgTheme
import com.callguard.ui.timeLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

private enum class RecentFilter(
    val label: String,
) {
    ALL("All"),
    SILENCED("Silenced"),
    BLOCKED("Blocked"),
    SPAM("Spam"),
    ;

    fun keeps(
        call: RecentCall,
        spam: Boolean,
    ): Boolean =
        when (this) {
            ALL -> true
            SILENCED -> call.guard?.outcome == "SILENCED"
            BLOCKED -> call.kind == CallKind.BLOCKED || call.guard?.outcome == "BLOCKED"
            SPAM -> spam
        }
}

/**
 * Call history, newest first, grouped by day. It merges the phone's call log with CallGuard's own records, so a
 * silenced or blocked call keeps its tag and source. Missed calls have a red name. Tapping a row calls back;
 * long-pressing opens the action sheet.
 */
@Composable
fun RecentsScreen(
    onOpenThread: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val graph = CallGuardApp.graph(context)
    val guardCalls by graph.repos.calls
        .observe()
        .collectAsStateWithLifecycle()
    val placeCall = rememberPlaceCall()
    var filter by remember { mutableStateOf(RecentFilter.ALL) }
    var sheetCall by remember { mutableStateOf<RecentCall?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var spamRevision by remember { mutableIntStateOf(0) }
    var hasLog by remember { mutableStateOf(hasReadCallLog(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasLog = hasReadCallLog(context) }
    val logPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            hasLog = granted
        }

    val recents by produceState(emptyList<RecentCall>(), guardCalls, hasLog) {
        value = withContext(Dispatchers.IO) { mergeRecentCalls(readSystemCalls(context), guardCalls) }
    }
    // Spam is decided by the policy, which reads the database, so it is computed off the main thread.
    val spamByNumber by produceState(emptyMap<String, Boolean>(), recents, spamRevision) {
        value =
            withContext(Dispatchers.IO) {
                recents.map { it.number }.distinct().associateWith { graph.spamPolicy.assess(PhoneNumber(it)).isSpam }
            }
    }

    val startOfDay =
        LocalDate
            .now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    val today = recents.filter { it.timestamp >= startOfDay }
    val todayBlocked = today.count { it.kind == CallKind.BLOCKED || it.guard?.outcome == "BLOCKED" }
    val visible = recents.filter { filter.keeps(it, spamByNumber[it.number] == true) }
    val groups = visible.groupBy { dayLabel(it.timestamp) }
    val askForLog = { logPermission.launch(Manifest.permission.READ_CALL_LOG) }

    val header: @Composable () -> Unit = {
        RecentsHeader(
            subtitle = "${today.size} calls today · $todayBlocked blocked",
            filter = filter,
            onFilter = { filter = it },
            logOff = !hasLog && recents.isNotEmpty(),
            onAllowLog = askForLog,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // On a short screen the header leaves no room for the rows, so it scrolls with them.
        val headerScrolls = maxHeight < SHORT_TAB_HEIGHT
        Column(modifier = Modifier.fillMaxSize()) {
            if (!headerScrolls) header()

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (headerScrolls) item(key = "top") { header() }
                groups.forEach { (day, rows) ->
                    item(key = "header-$day") { SectionLetter(day) }
                    items(rows) { call ->
                        val spam = spamByNumber[call.number] == true
                        RecentRow(
                            call = call,
                            spam = spam,
                            onClick = { placeCall(call.number) },
                            onLongClick = {
                                sheetCall = call
                                sheetOpen = true
                            },
                        )
                    }
                }
                if (recents.isEmpty()) {
                    item(key = "empty") {
                        if (hasLog) {
                            EmptyState("No calls yet")
                        } else {
                            EmptyState("Phone call history is off", action = { CgButton("Allow call log", askForLog) })
                        }
                    }
                } else if (groups.isEmpty()) {
                    item(key = "filtered") { EmptyState("Nothing in this filter") }
                }
            }
        }

        SheetOverlay(open = sheetOpen, onDismiss = { sheetOpen = false }) {
            sheetCall?.let { call ->
                val n = PhoneNumbers.normalize(call.number)
                val onDelete: (() -> Unit)? =
                    call.guard?.let { entry ->
                        {
                            graph.repos.calls.delete(entry.id)
                            sheetOpen = false
                        }
                    }
                ActionSheet(
                    name = call.name,
                    number = displayNumber(call.number),
                    actions =
                        listOf(
                            SheetAction("Call", Icons.Filled.Call) {
                                sheetOpen = false
                                placeCall(call.number)
                            },
                            SheetAction("Text", Icons.AutoMirrored.Filled.Message) {
                                sheetOpen = false
                                onOpenThread(n?.e164 ?: call.number)
                            },
                            SheetAction("Mark spam", Icons.Filled.Report) {
                                sheetOpen = false
                                n?.let {
                                    graph.spamPolicy.mark(it, true)
                                    spamRevision++
                                }
                            },
                            SheetAction("Block", Icons.Filled.Block, danger = true) {
                                sheetOpen = false
                                n?.let(graph.settingsStore::block)
                            },
                            SheetAction("Allow", Icons.Filled.Check) {
                                sheetOpen = false
                                n?.let(graph.settingsStore::allow)
                            },
                        ),
                    onDelete = onDelete,
                    onShare = {
                        sheetOpen = false
                        context.shareText(listOfNotNull(call.name, displayNumber(call.number)).joinToString(" "))
                    },
                    onEdit = {
                        sheetOpen = false
                        context.editNumber(call.number)
                    },
                )
            }
        }
    }
}

/** The title, the filter chips and, when [logOff], the card that asks for the call log. */
@Composable
private fun RecentsHeader(
    subtitle: String,
    filter: RecentFilter,
    onFilter: (RecentFilter) -> Unit,
    logOff: Boolean,
    onAllowLog: () -> Unit,
) {
    Column {
        ScreenTitle("Recents", subtitle = subtitle)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .selectableGroup()
                    .padding(horizontal = CgGutter, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecentFilter.entries.forEach { option ->
                CgChip(option.label, selected = option == filter, onClick = { onFilter(option) })
            }
        }
        if (logOff) LogOffCard(onAllowLog)
    }
}

/** Shown above the rows while the phone's call log cannot be read. */
@Composable
private fun LogOffCard(onAllow: () -> Unit) {
    CgCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Phone call history is off", style = CgTheme.type.small, color = CgTheme.colors.ink2)
            CgButton("Allow call log", onAllow, Modifier.fillMaxWidth(), kind = ButtonKind.OUTLINE)
        }
    }
}

@Composable
private fun RecentRow(
    call: RecentCall,
    spam: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val missed = call.kind == CallKind.MISSED || call.guard?.outcome == "MISSED"
    MonoRow(
        title = call.name ?: "Unknown number",
        titleColor = if (missed) CgTheme.colors.danger else CgTheme.colors.ink,
        subtitle = "${displayNumber(call.number)} · ${timeLabel(call.timestamp)}${durationSuffix(call.durationSec)}",
        subtitleStyle = CgTheme.type.time,
        leading = { PillAvatar(initialsOf(call.name)) },
        trailing = { RowTags(call, spam) },
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

/** The outcome tag, then the source tag. At a large font they sit side by side under the text, and wrap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RowTags(
    call: RecentCall,
    spam: Boolean,
) {
    val tags: @Composable () -> Unit = {
        CallTag(call, spam)
        val guard = call.guard
        if (guard != null && guard.source != SourceKind.NONE) {
            SourceChip(guard.source.screenLabel(), guard.source.confidence.screenLabel())
        }
    }
    if (isLargeFont()) {
        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { tags() }
    } else {
        tags()
    }
}

/** The tag for a row: spam, then CallGuard's outcome, then the phone's call type. */
@Composable
private fun CallTag(
    call: RecentCall,
    spam: Boolean,
) {
    val outcome = call.guard?.outcome
    when {
        spam -> CgTag("Spam", kind = TagKind.DANGER)
        outcome == "MISSED" -> CgTag("Missed", kind = TagKind.DANGER)
        outcome == "OUTGOING" -> CgTag("Outgoing")
        outcome != null -> OutcomeTag(outcome)
        call.kind == CallKind.BLOCKED -> CgTag("Blocked", kind = TagKind.STRONG_DANGER)
        call.kind == CallKind.MISSED -> CgTag("Missed", kind = TagKind.DANGER)
        call.kind == CallKind.REJECTED -> CgTag("Rejected", kind = TagKind.QUIET)
        call.kind == CallKind.OUTGOING -> CgTag("Outgoing")
        else -> CgTag("Incoming")
    }
}

private fun durationSuffix(seconds: Long): String {
    if (seconds <= 0) return ""
    return " · ${seconds / 60}:${String.format(Locale.ENGLISH, "%02d", seconds % 60)}"
}

/** Opens the contact editor for [number], or a new contact with it. */
private fun Context.editNumber(number: String) {
    startSafely(
        Intent(Intent.ACTION_INSERT_OR_EDIT)
            .setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE)
            .putExtra(ContactsContract.Intents.Insert.PHONE, number),
    )
}
