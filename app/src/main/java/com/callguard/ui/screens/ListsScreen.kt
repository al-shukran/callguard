package com.callguard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.core.PhoneNumbers
import com.callguard.ui.call.SHORT_TAB_HEIGHT
import com.callguard.ui.call.headerScrollsWithRows
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgDialog
import com.callguard.ui.components.CgFab
import com.callguard.ui.components.CgFabListPadding
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.DotHeading
import com.callguard.ui.components.EmptyState
import com.callguard.ui.components.FontScaleCap
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.SearchField
import com.callguard.ui.components.SectionLetter
import com.callguard.ui.components.SegmentedControl
import com.callguard.ui.components.TITLE_FONT_CAP
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class LstKind(
    val label: String,
    val caption: String,
) {
    ALLOW("Allow", "Always ring & text through"),
    BLOCK("Block", "Never ring, never text"),
}

/** The allow and block lists. Opened from the Guard screen; [onBack] returns to it. */
@Composable
fun ListsScreen(onBack: () -> Unit = {}) {
    val graph = CallGuardApp.graph(LocalContext.current)
    val settings by graph.settingsStore.settings.collectAsStateWithLifecycle()
    val names = remember { mutableStateMapOf<String, String?>() }
    var kind by remember { mutableStateOf(LstKind.ALLOW) }
    var query by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    val allowList = settings.allowList
    val blockList = settings.blockList
    val listed = if (kind == LstKind.ALLOW) allowList else blockList

    // Each number is resolved once on IO; the result stays in [names] for as long as the screen is composed.
    LaunchedEffect(allowList + blockList) {
        for (n in allowList + blockList) {
            if (n !in names) names[n] = withContext(Dispatchers.IO) { graph.resolve(n)?.name }
        }
    }

    val visible =
        listed.sorted().filter { n ->
            query.isBlank() ||
                names[n].orEmpty().contains(query, ignoreCase = true) ||
                displayNumber(n).contains(query, ignoreCase = true) ||
                n.contains(query, ignoreCase = true)
        }

    val header: @Composable (Boolean) -> Unit = { compact ->
        LstHeader(
            compact = compact,
            kind = kind,
            allowCount = allowList.size,
            blockCount = blockList.size,
            query = query,
            total = visible.size,
            note = note,
            onBack = onBack,
            onKind = {
                kind = it
                note = null
            },
            onQuery = { query = it },
        )
    }
    val large = isLargeFont()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // At a large font or on a short screen the header leaves no room for the rows, so it scrolls with them.
        val short = maxHeight < SHORT_TAB_HEIGHT
        val headerScrolls = headerScrollsWithRows(short) || large
        Column(Modifier.fillMaxSize()) {
            // A header that stays gives way to the keyboard by leaving out its title and counts.
            if (!headerScrolls) header(short)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = CgFabListPadding),
            ) {
                // An Int key: the rows are keyed by their String, so no sender ID can take it.
                if (headerScrolls) item(key = 0) { header(false) }
                if (visible.isEmpty()) {
                    item { EmptyState("Nothing here") }
                }
                items(items = visible, key = { it }) { number ->
                    LstRowItem(
                        number = number,
                        name = names[number],
                        onRemove = { graph.settingsStore.unlist(PhoneNumber(number)) },
                    )
                }
            }
        }
        CgFab(
            icon = Icons.Filled.Add,
            contentDescription = "Add number",
            onClick = { showAdd = true },
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }

    if (showAdd) {
        LstAddDialog(
            allowList = allowList,
            blockList = blockList,
            initialKind = kind,
            onDismiss = { showAdd = false },
            onConfirm = { number, target ->
                val from = if (target == LstKind.ALLOW) LstKind.BLOCK else LstKind.ALLOW
                val fromList = if (from == LstKind.ALLOW) allowList else blockList
                val moved = number.e164 in fromList
                if (target == LstKind.ALLOW) graph.settingsStore.allow(number) else graph.settingsStore.block(number)
                val label = displayNumber(number.e164)
                val to = target.label
                note = if (moved) "Moved $label from ${from.label} to $to" else "Added $label to $to"
                kind = target
                showAdd = false
            },
        )
    }
}

@Composable
private fun LstHeader(
    compact: Boolean,
    kind: LstKind,
    allowCount: Int,
    blockCount: Int,
    query: String,
    total: Int,
    note: String?,
    onBack: () -> Unit,
    onKind: (LstKind) -> Unit,
    onQuery: (String) -> Unit,
) {
    val gutter = Modifier.padding(horizontal = CgGutter)
    Column(Modifier.fillMaxWidth()) {
        CgIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp),
        )
        if (!compact) {
            FontScaleCap(TITLE_FONT_CAP) { DotHeading("Lists", gutter) }
            Spacer(Modifier.height(12.dp))
        }
        SegmentedControl(
            options = listOf("${LstKind.ALLOW.label} · $allowCount", "${LstKind.BLOCK.label} · $blockCount"),
            selected = kind.ordinal,
            onSelect = { onKind(LstKind.entries[it]) },
            modifier = gutter,
        )
        if (compact) Spacer(Modifier.height(8.dp)) else SectionLetter(kind.caption)
        SearchField(value = query, onValueChange = onQuery, hint = "Search name or number", modifier = gutter)
        Spacer(Modifier.height(8.dp))
        if (!compact) Text("Total $total", gutter, style = CgTheme.type.label, color = CgTheme.colors.ink2)
        if (note != null) {
            Spacer(Modifier.height(12.dp))
            Text(note, gutter, style = CgTheme.type.small, color = CgTheme.colors.ink2)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LstRowItem(
    number: String,
    name: String?,
    onRemove: () -> Unit,
) {
    val isSenderId = number.any { it.isLetter() }
    val initials =
        when {
            name != null -> initialsOf(name)
            isSenderId -> number.take(2)
            else -> "#"
        }
    MonoRow(
        title = name ?: displayNumber(number),
        subtitle =
            when {
                isSenderId -> "Sender ID"
                name != null -> displayNumber(number)
                else -> "Not in contacts"
            },
        leading = { PillAvatar(initials) },
        end = {
            // The icon sits on the gutter and the row stays 64 dp high: the touch target reaches past both.
            val overhang = Modifier.offset(x = 12.dp).height(40.dp).wrapContentHeight(unbounded = true)
            CgIconButton(Icons.Filled.Close, "Remove", onRemove, overhang)
        },
    )
}

@Composable
private fun LstAddDialog(
    allowList: Set<String>,
    blockList: Set<String>,
    initialKind: LstKind,
    onDismiss: () -> Unit,
    onConfirm: (PhoneNumber, LstKind) -> Unit,
) {
    var number by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(initialKind) }
    var error by remember { mutableStateOf<String?>(null) }

    CgDialog(
        title = "Add Number",
        onDismiss = onDismiss,
        buttons = {
            CgButton("Cancel", onDismiss, kind = ButtonKind.TEXT)
            CgButton(
                text = "Add",
                onClick = {
                    val parsed = PhoneNumbers.normalize(number)
                    val same = if (target == LstKind.ALLOW) allowList else blockList
                    error =
                        when {
                            parsed == null -> "Enter a phone number or sender ID"
                            parsed.e164 in same -> "Already in ${target.label}"
                            else -> null
                        }
                    if (parsed != null && error == null) onConfirm(parsed, target)
                },
                small = true,
            )
        },
    ) {
        Spacer(Modifier.height(4.dp))
        SegmentedControl(
            options = LstKind.entries.map { it.label },
            selected = target.ordinal,
            onSelect = { target = LstKind.entries[it] },
        )
        Spacer(Modifier.height(16.dp))
        LstDialogField(
            label = "Number or Sender ID",
            value = number,
            keyboard = KeyboardType.Phone,
            onValue = {
                number = it
                error = null
            },
        )
        Spacer(Modifier.height(6.dp))
        // The line keeps its place without an error, so the buttons do not move.
        Text(error ?: " ", style = CgTheme.type.small, color = CgTheme.colors.danger)
    }
}

@Composable
private fun LstDialogField(
    label: String,
    value: String,
    keyboard: KeyboardType,
    onValue: (String) -> Unit,
) {
    val colors = CgTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column {
        Text(label, style = CgTheme.type.label, color = colors.ink2)
        Spacer(Modifier.height(8.dp))
        BasicTextField(
            value = value,
            // At a large font the field wraps, so that a number shows in full. It still holds one line of text.
            onValueChange = { onValue(it.replace("\n", "")) },
            singleLine = !isLargeFont(),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
            textStyle = CgTheme.type.number.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.spark),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(shape)
                        .background(colors.paper)
                        .border(1.dp, colors.edge, shape)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    field()
                }
            },
        )
    }
}
