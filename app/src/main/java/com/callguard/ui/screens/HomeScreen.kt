package com.callguard.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.callguard.CallGuardApp
import com.callguard.identity.confidence
import com.callguard.identity.hasReadContacts
import com.callguard.ui.TodayStats
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgCard
import com.callguard.ui.components.CgDivider
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgLabel
import com.callguard.ui.components.CgTag
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.PillAvatar
import com.callguard.ui.components.ScreenTitle
import com.callguard.ui.components.SectionLetter
import com.callguard.ui.components.SourceChip
import com.callguard.ui.components.TagKind
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.screenLabel
import com.callguard.ui.theme.CgTheme
import com.callguard.ui.timeLabel
import com.callguard.ui.todayStats

/**
 * The Guard tab: protection status, today's counts and the last identified callers, then every setting in sections
 * below them, all on one scroll. Status is read from the platform on every resume. [onOpenLists] opens the allow and
 * block lists. [onPreviewCall] is the hidden debug entry into the incoming-call screen.
 */
@Composable
fun HomeScreen(
    onPreviewCall: () -> Unit = {},
    onOpenLists: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val graph = CallGuardApp.graph(context)
    val settings by graph.settingsStore.settings.collectAsStateWithLifecycle()
    val calls by graph.repos.calls
        .observe()
        .collectAsStateWithLifecycle()
    var screeningOn by remember { mutableStateOf(isScreeningHeld(context)) }
    var bridgeOn by remember { mutableStateOf(isBridgeEnabled(context)) }
    var contactsOn by remember { mutableStateOf(hasReadContacts(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        screeningOn = isScreeningHeld(context)
        bridgeOn = isBridgeEnabled(context)
        contactsOn = hasReadContacts(context)
    }
    val roleLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            screeningOn = isScreeningHeld(context)
        }
    val contactsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            contactsOn = hasReadContacts(context)
        }
    val stats = todayStats(calls)
    val identified = calls.filter { it.name != null }.take(3)
    // Contacts only does nothing without READ_CONTACTS, so the protection is incomplete until it is granted.
    val needsContacts = settings.contactsOnly && !contactsOn
    val pending = listOf(screeningOn, bridgeOn, !needsContacts).count { !it }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
    ) {
        ScreenTitle(title = "CallGuard", subtitle = "India · Caller ID + spam shield")

        CgCard(modifier = Modifier.padding(top = 12.dp), radius = 28.dp) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) {
                ProtectionHeader(pending)
                StatusLine(
                    label = "Call screening role",
                    on = screeningOn,
                    onSetUp = {
                        roleLauncher.launch(
                            context
                                .getSystemService(RoleManager::class.java)
                                .createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                        )
                    },
                )
                CgDivider()
                StatusLine(
                    label = "WhatsApp bridge",
                    on = bridgeOn,
                    onSetUp = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                )
                if (needsContacts) {
                    CgDivider()
                    ProtectionRow("Contacts access") {
                        SetUpButton("Grant contacts") { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
                    }
                }
            }
        }

        SectionLetter("Today")
        TodayCounts(stats)

        SectionLetter("Last identified")
        if (identified.isEmpty()) {
            Text(
                text = "Nothing identified yet",
                style = CgTheme.type.small,
                color = CgTheme.colors.ink2,
                modifier = Modifier.padding(horizontal = CgGutter),
            )
        } else {
            CgCard {
                identified.forEachIndexed { index, call ->
                    if (index > 0) CgDivider()
                    MonoRow(
                        title = call.name.orEmpty(),
                        subtitle = "${displayNumber(call.number)} · ${timeLabel(call.timestamp)}",
                        subtitleStyle = CgTheme.type.time,
                        // A phone number wraps. It is never cut.
                        subtitleMaxLines = Int.MAX_VALUE,
                        leading = { PillAvatar(initialsOf(call.name)) },
                        trailing = { SourceChip(call.source.screenLabel(), call.source.confidence.screenLabel()) },
                        inCard = true,
                    )
                }
            }
        }

        // Every setting, on the same scroll as the status above.
        SettingsSections(onOpenLists = onOpenLists)

        // Hidden debug entry: opens the incoming-call preview.
        CgButton(
            text = "Preview Call",
            onClick = onPreviewCall,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 16.dp),
            kind = ButtonKind.TEXT,
            tone = ButtonTone.QUIET,
            small = true,
        )
    }
}

/** Call screening is held by this app when the platform says so. */
private fun isScreeningHeld(context: Context): Boolean = context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

/** WhatsApp bridge is on when this app is enabled as a notification listener. */
private fun isBridgeEnabled(context: Context): Boolean = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

/** "Protection" and whether all is on, then the state in large type. At a large font the first line wraps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtectionHeader(pending: Int) {
    FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        CgLabel("Protection")
        Text(
            text = if (pending == 0) "All on" else "Action needed",
            style = CgTheme.type.label,
            color = CgTheme.colors.ink2,
        )
    }
    Text(
        text = if (pending == 0) "Protected" else "$pending to set up",
        style = CgTheme.type.titleL,
        color = CgTheme.colors.ink,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

/** A protection row that is on, or that opens its system setting on a tap. */
@Composable
private fun StatusLine(
    label: String,
    on: Boolean,
    onSetUp: () -> Unit,
) {
    ProtectionRow(label, Modifier.clickable(enabled = !on, onClick = onSetUp)) {
        if (on) CgTag("On", kind = TagKind.SAFE) else SetUpButton("Set up", onSetUp)
    }
}

/** What is protected, then its tag or button. At a large font the tag or button moves under the text. */
@Composable
private fun ProtectionRow(
    label: String,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit,
) {
    val row = modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 8.dp)
    val text: @Composable (Modifier) -> Unit = {
        Text(label, style = CgTheme.type.rowTitle, color = CgTheme.colors.ink, modifier = it)
    }
    if (isLargeFont()) {
        Column(row, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            text(Modifier)
            end()
        }
    } else {
        Row(row, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            text(Modifier.weight(1f))
            end()
        }
    }
}

@Composable
private fun SetUpButton(
    text: String,
    onClick: () -> Unit,
) {
    CgButton(text = text, onClick = onClick, kind = ButtonKind.OUTLINE, small = true)
}

/** Today's three counts, side by side, or stacked at a large font. */
@Composable
private fun TodayCounts(stats: TodayStats) {
    val counts: @Composable (Modifier) -> Unit = { cell ->
        StatCell(stats.identified, "Identified", cell)
        StatCell(stats.silenced, "Silenced", cell)
        StatCell(stats.blocked, "Blocked", cell, color = CgTheme.colors.danger)
    }
    val modifier = Modifier.fillMaxWidth().padding(horizontal = CgGutter)
    if (isLargeFont()) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) { counts(Modifier) }
    } else {
        Row(modifier) { counts(Modifier.weight(1f)) }
    }
}

@Composable
private fun StatCell(
    value: Int,
    label: String,
    modifier: Modifier,
    color: Color = CgTheme.colors.ink,
) {
    Column(modifier = modifier) {
        Text(value.toString(), style = CgTheme.type.stat, color = color)
        Text(label, style = CgTheme.type.label, color = CgTheme.colors.ink2)
    }
}
