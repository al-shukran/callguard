package com.callguard.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.callguard.core.PhoneNumber
import com.callguard.messaging.ContactSuggestion
import com.callguard.messaging.directAddress
import com.callguard.messaging.searchContacts
import com.callguard.ui.call.fieldGivesWay
import com.callguard.ui.call.keyboardLeavesLittleRoom
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.CgLabel
import com.callguard.ui.components.EmptyState
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.SearchField
import com.callguard.ui.components.TopBar
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The height of the To field and the space under it. */
private val FIELD_BLOCK = 64.dp

/**
 * A new message. Type a name or number in the To field: contacts that match appear below, and a typed number can be
 * sent to directly. Choosing one opens its conversation in place of this screen.
 */
@Composable
fun ComposeScreen(
    onBack: () -> Unit,
    onOpenThread: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var contactsGranted by remember { mutableStateOf(hasContactsPermission(context)) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            contactsGranted = granted
        }

    val typed = query.trim()
    val direct: PhoneNumber? = remember(typed) { directAddress(typed) }
    val suggestions by produceState(emptyList<ContactSuggestion>(), typed, contactsGranted) {
        value = withContext(Dispatchers.IO) { searchContacts(context, typed) }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun openFirst() {
        (direct ?: suggestions.firstOrNull()?.number)?.let { onOpenThread(it.e164) }
    }

    val littleRoom = keyboardLeavesLittleRoom()

    Column(
        Modifier
            .fillMaxSize()
            .background(CgTheme.colors.paper)
            .statusBarsPadding()
            .then(if (littleRoom) Modifier.fieldGivesWay(FIELD_BLOCK) else Modifier),
    ) {
        // With little room the header gives way to the field, and the field to the contacts.
        if (!littleRoom) {
            TopBar(
                title = "New Message",
                navigation = { CgIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
            )
            CgLabel("To", Modifier.padding(start = CgGutter, top = 8.dp, bottom = 6.dp))
        }
        SearchField(
            value = query,
            onValueChange = { query = it },
            hint = "Name or number",
            modifier = Modifier.padding(horizontal = CgGutter).focusRequester(focus),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { openFirst() }),
        )
        Spacer(Modifier.height(12.dp))

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            direct?.let { number ->
                item(key = "direct-${number.e164}") {
                    MonoRow(
                        title = "Send to ${displayNumber(number.e164)}",
                        subtitle = "New number",
                        leading = { PillAvatar(initials = "#", dashed = true) },
                        onClick = { onOpenThread(number.e164) },
                    )
                }
            }
            items(suggestions, key = { it.number.e164 }) { suggestion ->
                MonoRow(
                    title = suggestion.name,
                    subtitle = displayNumber(suggestion.number.e164),
                    subtitleStyle = CgTheme.type.number,
                    leading = { PillAvatar(initials = initialsOf(suggestion.name)) },
                    onClick = { onOpenThread(suggestion.number.e164) },
                )
            }
            if (!contactsGranted) {
                item(key = "grant-contacts") {
                    EmptyState("Allow contacts to search names") {
                        CgButton(
                            text = "Grant contacts",
                            onClick = { permission.launch(Manifest.permission.READ_CONTACTS) },
                        )
                    }
                }
            }
            if (typed.isEmpty()) {
                item(key = "hint") { EmptyState("Start typing a name or number") }
            } else if (direct == null && suggestions.isEmpty()) {
                item(key = "no-match") { EmptyState("No contact matches") }
            }
        }
    }
}

private fun hasContactsPermission(context: Context): Boolean = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
