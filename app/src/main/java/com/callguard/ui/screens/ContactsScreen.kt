package com.callguard.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.callguard.contacts.PhoneContact
import com.callguard.contacts.deleteContact
import com.callguard.contacts.hasWriteContacts
import com.callguard.contacts.loadPhonebook
import com.callguard.contacts.sectionOf
import com.callguard.contacts.setStarred
import com.callguard.identity.hasReadContacts
import com.callguard.ui.call.SHORT_TAB_HEIGHT
import com.callguard.ui.call.headerScrollsWithRows
import com.callguard.ui.call.keyboardLeavesLittleRoom
import com.callguard.ui.components.ActionSheet
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgChip
import com.callguard.ui.components.CgConfirmDialog
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.EmptyState
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.RoundKey
import com.callguard.ui.components.ScreenTitle
import com.callguard.ui.components.SearchField
import com.callguard.ui.components.SectionLetter
import com.callguard.ui.components.SheetAction
import com.callguard.ui.components.SheetOverlay
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.rememberContactPhoto
import com.callguard.ui.rememberPlaceCall
import com.callguard.ui.shareText
import com.callguard.ui.startSafely
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val LETTER_SCROLLER_TAG = "letterScroller"

/** The tag of the scroller's marked dot is this and its letter. */
internal const val ACTIVE_LETTER_TAG = "activeLetter"

/** A row of the contacts list: a letter header or a contact. */
private sealed interface ListItem {
    data class Header(
        val letter: Char,
    ) : ListItem

    data class Entry(
        val contact: PhoneContact,
    ) : ListItem
}

private val LETTERS: List<Char> = ('A'..'Z').toList()

private val SCROLLER_WIDTH = 28.dp

/**
 * Phone contacts, grouped by letter. A dotted A–Z scroller on the right jumps to a letter (tap or drag), and marks the
 * active letter. The Favourites chip limits the list to starred contacts. Tapping a row opens the contact sheet.
 * Calls go through the system dialer; "Text" opens the conversation through [onOpenThread].
 */
@Composable
fun ContactsScreen(
    onOpenThread: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var canRead by remember { mutableStateOf(hasReadContacts(context)) }
    var revision by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<PhoneContact?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<PhoneContact?>(null) }
    var pendingWrite by remember { mutableStateOf<(() -> Unit)?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canRead = hasReadContacts(context) }

    val contacts by produceState(emptyList<PhoneContact>(), canRead, revision) {
        value = if (canRead) withContext(Dispatchers.IO) { loadPhonebook(context) } else emptyList()
    }
    val readPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            canRead = granted
        }
    // Favourites and deletes write to the phonebook. Ask for WRITE_CONTACTS the first time, then run the action.
    val writePermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val action = pendingWrite
            pendingWrite = null
            if (granted) action?.invoke()
        }

    fun withWrite(action: () -> Unit) {
        if (hasWriteContacts(context)) {
            action()
        } else {
            pendingWrite = action
            writePermission.launch(Manifest.permission.WRITE_CONTACTS)
        }
    }

    val visible =
        remember(contacts, query, favouritesOnly) {
            contacts.filter { (!favouritesOnly || it.starred) && matchesQuery(query, it) }
        }
    val rows = remember(visible) { listItems(visible) }
    val headerIndex =
        remember(rows) {
            rows.mapIndexedNotNull { index, item -> (item as? ListItem.Header)?.let { it.letter to index } }.toMap()
        }
    val listState = rememberLazyListState()
    val placeCall = rememberPlaceCall()

    val header: @Composable () -> Unit = {
        ScreenTitle("Contacts", action = { NewContactButton() })
        Spacer(Modifier.height(4.dp))
        SearchField(
            value = query,
            onValueChange = { query = it },
            hint = "Search",
            modifier = Modifier.padding(horizontal = CgGutter),
        )
        if (canRead) {
            Spacer(Modifier.height(8.dp))
            ContactChips(favouritesOnly = favouritesOnly, onSelect = { favouritesOnly = it })
        }
        Spacer(Modifier.height(8.dp))
    }
    // What the screen says in place of the rows, when there are none to show.
    val blank: (@Composable () -> Unit)? =
        when {
            !canRead -> {
                {
                    EmptyState("Contacts stay on this phone. Allow access to see them here.") {
                        val permission = Manifest.permission.READ_CONTACTS
                        CgButton("Allow contacts", onClick = { readPermission.launch(permission) })
                    }
                }
            }

            visible.isEmpty() -> {
                { EmptyState(if (contacts.isEmpty()) "No contacts yet" else "Nothing matches") }
            }

            else -> {
                null
            }
        }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // On a short screen the header leaves no room for the rows, so it scrolls with them, as the first item.
        val headerScrolls = headerScrollsWithRows(maxHeight < SHORT_TAB_HEIGHT)
        val littleRoom = keyboardLeavesLittleRoom()
        val headerItems = if (headerScrolls) 1 else 0
        val activeLetter by remember(rows, headerItems) {
            derivedStateOf { sectionAt(rows, (listState.firstVisibleItemIndex - headerItems).coerceAtLeast(0)) }
        }

        fun jumpTo(letter: Char) {
            val target = jumpTarget(letter, headerIndex) ?: return
            scope.launch { listState.scrollToItem(target + headerItems) }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            if (!headerScrolls) header()

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (blank != null && !headerScrolls) {
                    blank()
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 120.dp),
                    ) {
                        if (headerScrolls) {
                            // The end stays clear of the letter scroller, which lies over the list.
                            item(key = 0) { Column(Modifier.padding(end = SCROLLER_WIDTH - CgGutter)) { header() } }
                        }
                        if (blank != null) {
                            item(key = 1) { blank() }
                        } else {
                            items(
                                items = rows,
                                key = { item ->
                                    when (item) {
                                        is ListItem.Header -> "h-${item.letter}"
                                        is ListItem.Entry -> "c-${item.contact.id}"
                                    }
                                },
                            ) { item ->
                                when (item) {
                                    is ListItem.Header -> {
                                        SectionLetter(item.letter.toString())
                                    }

                                    is ListItem.Entry -> {
                                        ContactRow(
                                            contact = item.contact,
                                            onClick = {
                                                selected = item.contact
                                                sheetOpen = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (canRead && visible.isNotEmpty() && !littleRoom) {
                    LetterScroller(
                        active = activeLetter,
                        onLetter = { jumpTo(it) },
                        modifier =
                            Modifier
                                .align(Alignment.CenterEnd)
                                .padding(vertical = 16.dp),
                    )
                }
            }
        }

        SheetOverlay(open = sheetOpen, onDismiss = { sheetOpen = false }) {
            selected?.let { c ->
                ActionSheet(
                    name = c.name,
                    number = displayNumber(c.number),
                    actions =
                        listOf(
                            SheetAction("Call", Icons.Filled.Call) {
                                sheetOpen = false
                                placeCall(c.number)
                            },
                            SheetAction("Text", Icons.AutoMirrored.Filled.Message) {
                                sheetOpen = false
                                onOpenThread(c.number)
                            },
                            SheetAction("Video call", Icons.Filled.Videocam, enabled = false) {},
                            SheetAction(
                                label = if (c.starred) "Unfavourite" else "Add to fav.",
                                icon = if (c.starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            ) {
                                sheetOpen = false
                                withWrite {
                                    if (setStarred(context, c.id, !c.starred)) revision++
                                }
                            },
                        ),
                    onDelete = {
                        sheetOpen = false
                        confirmDelete = c
                    },
                    onShare = {
                        sheetOpen = false
                        context.shareText(listOfNotNull(c.name, displayNumber(c.number)).joinToString(" "))
                    },
                    onEdit = {
                        sheetOpen = false
                        context.editContact(c)
                    },
                )
            }
        }
    }

    confirmDelete?.let { c ->
        CgConfirmDialog(
            title = "Delete Contact?",
            body = "${c.name} is removed from this phone.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = null
                withWrite {
                    if (deleteContact(context, c.id)) revision++
                }
            },
            onDismiss = { confirmDelete = null },
        )
    }
}

@Composable
private fun ContactRow(
    contact: PhoneContact,
    onClick: () -> Unit,
) {
    val photo = rememberContactPhoto(contact.photoUri)
    MonoRow(
        title = contact.name,
        subtitle = displayNumber(contact.number),
        subtitleStyle = CgTheme.type.number,
        leading = { PillAvatar(initialsOf(contact.name), photo = photo) },
        onClick = onClick,
    )
}

/** The round + button of the title. It opens the system's new contact screen. */
@Composable
private fun NewContactButton() {
    val context = LocalContext.current
    RoundKey(
        onClick = { context.startSafely(Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)) },
        size = 48.dp,
        containerColor = CgTheme.colors.raised,
    ) {
        Icon(Icons.Filled.Add, contentDescription = "New contact")
    }
}

/** All or Favourites. One is always selected. */
@Composable
private fun ContactChips(
    favouritesOnly: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CgGutter)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CgChip("All", selected = !favouritesOnly, onClick = { onSelect(false) })
        CgChip("Favourites", selected = favouritesOnly, onClick = { onSelect(true) })
    }
}

/** Dotted A–Z scroller. Tap or drag anywhere on it; the dot of the active letter is larger and in the spark colour. */
@Composable
private fun LetterScroller(
    active: Char?,
    onLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .testTag(LETTER_SCROLLER_TAG)
                .fillMaxHeight()
                .width(SCROLLER_WIDTH)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { offset -> onLetter(letterAt(offset.y, size.height)) })
                }.pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { offset -> onLetter(letterAt(offset.y, size.height)) },
                        onVerticalDrag = { change, _ ->
                            onLetter(letterAt(change.position.y, size.height))
                            change.consume()
                        },
                    )
                },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LETTERS.forEach { letter ->
            val on = letter == active
            Box(
                modifier =
                    Modifier
                        .then(if (on) Modifier.testTag("$ACTIVE_LETTER_TAG$letter") else Modifier)
                        .size(if (on) 6.dp else 4.dp)
                        .clip(CircleShape)
                        .background(if (on) CgTheme.colors.spark else CgTheme.colors.ink3),
            )
        }
    }
}

/** The contact sheet's edit action: the contact's editor, or a new contact with the number when it has no lookup key. */
private fun Context.editContact(c: PhoneContact) {
    val intent =
        c.lookupKey?.let { key ->
            Intent(Intent.ACTION_EDIT)
                .setDataAndType(ContactsContract.Contacts.getLookupUri(c.id, key), ContactsContract.Contacts.CONTENT_ITEM_TYPE)
        } ?: Intent(Intent.ACTION_INSERT_OR_EDIT)
            .setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE)
            .putExtra(ContactsContract.Intents.Insert.PHONE, c.number)
    startSafely(intent)
}

/** Matches the name, or the number when the query is digits. */
private fun matchesQuery(
    query: String,
    c: PhoneContact,
): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (c.name.contains(q, ignoreCase = true)) return true
    val digits = q.filter(Char::isDigit)
    return digits.isNotEmpty() && q.all { it.isDigit() || it == '+' || it == ' ' || it == '-' } &&
        c.number.filter(Char::isDigit).contains(digits)
}

/** Rows with a header at the start of each letter. [contacts] is already sorted by name. */
private fun listItems(contacts: List<PhoneContact>): List<ListItem> {
    val out = ArrayList<ListItem>(contacts.size + LETTERS.size)
    var current: Char? = null
    for (c in contacts) {
        val letter = sectionOf(c.name)
        if (letter != current) {
            out += ListItem.Header(letter)
            current = letter
        }
        out += ListItem.Entry(c)
    }
    return out
}

/** The letter of the section that holds the row at [firstVisible], or null before the first header. */
private fun sectionAt(
    rows: List<ListItem>,
    firstVisible: Int,
): Char? {
    for (i in minOf(firstVisible, rows.lastIndex) downTo 0) {
        (rows[i] as? ListItem.Header)?.let { return it.letter }
    }
    return null
}

/** Where a jump to [letter] lands: its header, or the next letter that has one, or the previous one. */
private fun jumpTarget(
    letter: Char,
    headers: Map<Char, Int>,
): Int? {
    for (c in letter..'Z') headers[c]?.let { return it }
    for (c in letter downTo 'A') headers[c]?.let { return it }
    return null
}

/** The scroller letter under vertical position [y] of a scroller [height] pixels tall. */
private fun letterAt(
    y: Float,
    height: Int,
): Char {
    if (height <= 0) return 'A'
    val index = (y / height * LETTERS.size).toInt().coerceIn(0, LETTERS.lastIndex)
    return LETTERS[index]
}
