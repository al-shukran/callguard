package com.callguard.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.callguard.AppGraph
import com.callguard.BuildConfig
import com.callguard.CallGuardApp
import com.callguard.call.Dialer
import com.callguard.identity.hasReadContacts
import com.callguard.messaging.isDefaultSmsApp
import com.callguard.prefs.Settings
import com.callguard.prefs.UnknownCallerAction
import com.callguard.spam.classify.SmsKind
import com.callguard.ui.components.ButtonKind
import com.callguard.ui.components.ButtonTone
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgCard
import com.callguard.ui.components.CgConfirmDialog
import com.callguard.ui.components.CgDivider
import com.callguard.ui.components.CgGutter
import com.callguard.ui.components.CgTag
import com.callguard.ui.components.CgToggle
import com.callguard.ui.components.MonoRow
import com.callguard.ui.components.SectionLetter
import com.callguard.ui.components.SegmentedControl
import com.callguard.ui.components.SettingRow
import com.callguard.ui.components.TagKind
import com.callguard.ui.components.isLargeFont
import com.callguard.ui.theme.CgTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import android.provider.Settings as AndroidSettings

private enum class CfgReset { CLEAR, RESET }

private const val WHATSAPP = "com.whatsapp"
private const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"

/** Permission state shown by the Permissions rows. Read again on every resume and after each request. */
private data class Perms(
    val dialer: Boolean,
    val smsApp: Boolean,
    val role: Boolean,
    val contacts: Boolean,
    val sms: Boolean,
    val notifications: Boolean,
    val overlay: Boolean,
    val listener: Boolean,
) {
    companion object {
        fun read(context: Context): Perms {
            fun granted(permission: String) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
            return Perms(
                dialer = Dialer.isDefaultDialer(context),
                smsApp = isDefaultSmsApp(context),
                role = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING),
                contacts = hasReadContacts(context),
                sms = granted(Manifest.permission.RECEIVE_SMS) && granted(Manifest.permission.READ_SMS),
                notifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS),
                overlay = AndroidSettings.canDrawOverlays(context),
                listener = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context),
            )
        }
    }
}

/**
 * Every setting, rendered inline on the Guard screen below the protection status. The parent column scrolls, so this
 * has no scroll state, back button or title. [onOpenLists] opens the allow and block lists.
 */
@Composable
fun SettingsSections(
    onOpenLists: () -> Unit = {},
) {
    val context = LocalContext.current
    val graph = CallGuardApp.graph(context)
    val store = graph.settingsStore
    val s by store.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var perms by remember { mutableStateOf(Perms.read(context)) }
    var confirm by remember { mutableStateOf<CfgReset?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { perms = Perms.read(context) }
    val permLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            perms = Perms.read(context)
        }
    val roleLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            perms = Perms.read(context)
        }
    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) scope.launch { writeExport(context, graph, s, uri) }
        }
    val grantContacts: @Composable () -> Unit = {
        CgButton(
            text = "Grant contacts",
            onClick = { permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS)) },
            kind = ButtonKind.OUTLINE,
            small = true,
        )
    }

    CfgSection("Lists") {
        SettingRow(
            title = "Allow / Block Lists",
            subtitle = "Numbers that always ring, or never",
            onClick = onOpenLists,
            end = { Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = CgTheme.colors.ink) },
        )
    }

    CfgSection("Protection") {
        SettingRow(
            title = "Contacts Only",
            subtitle = "Non-contacts: calls & texts blocked",
            below = grantContacts.takeIf { s.contactsOnly && !perms.contacts },
            end = toggle(s.contactsOnly) { v -> store.update { it.copy(contactsOnly = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Silence Mode",
            subtitle = "Unknown calls ring without sound",
            end = toggle(s.silenceMode) { v -> store.update { it.copy(silenceMode = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Ignore Mode",
            subtitle = "No ring or alert for unknown numbers",
            end = toggle(s.ignoreMode) { v -> store.update { it.copy(ignoreMode = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Unknown Callers",
            subtitle = "What happens to calls not in contacts",
            below = {
                SegmentedControl(
                    options = listOf("Silence", "Block"),
                    selected = unknownCallerActions.indexOf(s.unknownCallerAction),
                    onSelect = { i -> store.update { it.copy(unknownCallerAction = unknownCallerActions[i]) } },
                )
            },
        )
        CgDivider()
        SettingRow(
            title = "Block Spam",
            subtitle = "Block numbers scored 70 or more",
            end = toggle(s.blockSpam) { v -> store.update { it.copy(blockSpam = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Show Card for Unknown",
            subtitle = "Caller card over other apps",
            end = toggle(s.showCardForUnknown) { v -> store.update { it.copy(showCardForUnknown = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Repeat Callers Ring",
            subtitle = "A second call within 5 minutes rings",
            end = toggle(s.repeatCallersRing) { v -> store.update { it.copy(repeatCallersRing = v) } },
        )
        CgDivider()
        SettingRow(
            title = "Delivery Window",
            subtitle = "Calls ring for 2 hours after a delivery text",
            end = toggle(s.deliveryWindowRing) { v -> store.update { it.copy(deliveryWindowRing = v) } },
        )
    }

    val textsIntro = "Texts from contacts always ring. These switches decide texts from everyone else."
    CfgSection("Texts That Ring", intro = textsIntro) {
        ringKindRows.forEachIndexed { index, row ->
            val on = row.kind in s.ringKinds
            val setOn = { v: Boolean ->
                store.update { it.copy(ringKinds = if (v) it.ringKinds + row.kind else it.ringKinds - row.kind) }
            }
            if (index > 0) CgDivider()
            SettingRow(
                title = row.title,
                subtitle = row.subtitle,
                onClick = { setOn(!on) },
                end = toggle(on, setOn),
            )
        }
    }

    CfgSection("Identity Sources · Order") {
        CfgSourceRow(index = 1, title = "CNAP", detail = "Carrier caller name · Ready") { CfgDragHandle() }
        CgDivider()
        CfgSourceRow(
            index = 2,
            title = "Contacts",
            detail = if (perms.contacts) "On device · Ready" else "On device · Needs permission",
        ) { CfgDragHandle() }
        CgDivider()
        CfgSourceRow(
            index = 3,
            title = "Google Contacts",
            detail = "Sync with Google account",
            end = toggle(s.googleContacts) { v -> store.update { it.copy(googleContacts = v) } },
        )
        CgDivider()
        CfgSourceRow(
            index = 4,
            title = "Operator Service",
            detail = "Carrier lookup · No signal",
            tag = { CgTag("Unavailable", kind = TagKind.QUIET) },
        )
        CgDivider()
        CfgSourceRow(index = 5, title = "App Profile", detail = "Learned from bridged apps · Ready") { CfgDragHandle() }
        CgDivider()
        CfgSourceRow(index = 6, title = "Cache", detail = "Stored on this phone · Ready") { CfgDragHandle() }
        CgDivider()
        CfgSourceRow(index = 7, title = "Bundled DB v${graph.bundled.version}", detail = "Offline · Ready") {
            CfgDragHandle()
        }
        CgDivider()
        CfgSourceRow(
            index = 8,
            title = "Online Lookup",
            detail = "Off by default · Uses data",
            end = toggle(s.onlineLookup) { v -> store.update { it.copy(onlineLookup = v) } },
        )
    }

    CfgSection("App Bridge") {
        SettingRow(
            title = "WhatsApp",
            subtitle = "Caller card for WhatsApp calls",
            end =
                toggle(s.bridgeApps[WHATSAPP] == true) { v ->
                    store.update { it.copy(bridgeApps = it.bridgeApps + (WHATSAPP to v)) }
                },
        )
        CgDivider()
        SettingRow(
            title = "WhatsApp Business",
            subtitle = "Caller card for business account calls",
            end =
                toggle(s.bridgeApps[WHATSAPP_BUSINESS] == true) { v ->
                    store.update { it.copy(bridgeApps = it.bridgeApps + (WHATSAPP_BUSINESS to v)) }
                },
        )
    }

    CfgSection("Permissions") {
        CfgPermissionRow(
            title = "Default Phone App",
            subtitle = "Places calls & shows the in-call screen",
            good = perms.dialer,
            state = if (perms.dialer) "Held" else "Not held",
            onClick = {
                if (!perms.dialer) Dialer.requestRoleIntent(context)?.let { roleLauncher.launch(it) }
            },
        )
        CgDivider()
        CfgPermissionRow(
            title = "Default SMS App",
            subtitle = "Stores texts & sends replies",
            good = perms.smsApp,
            state = if (perms.smsApp) "Held" else "Not held",
            onClick = {
                if (!perms.smsApp) {
                    roleLauncher.launch(
                        context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_SMS),
                    )
                }
            },
        )
        CgDivider()
        CfgPermissionRow(
            title = "Call Screening Role",
            subtitle = "Default call screener app",
            good = perms.role,
            state = if (perms.role) "Held" else "Not held",
            onClick = {
                if (!perms.role) {
                    roleLauncher.launch(
                        context
                            .getSystemService(RoleManager::class.java)
                            .createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                    )
                }
            },
        )
        CgDivider()
        CfgGrantRow(
            title = "Contacts",
            subtitle = "Names for known callers",
            granted = perms.contacts,
            onClick = { if (!perms.contacts) permLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS)) },
        )
        CgDivider()
        CfgGrantRow(
            title = "SMS",
            subtitle = "Sender IDs for the quiet inbox",
            granted = perms.sms,
            onClick = {
                if (!perms.sms) permLauncher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS))
            },
        )
        CgDivider()
        CfgGrantRow(
            title = "Notifications",
            subtitle = "Alerts for screened calls & texts",
            granted = perms.notifications,
            onClick = {
                if (!perms.notifications) permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            },
        )
        CgDivider()
        CfgGrantRow(
            title = "Overlay",
            subtitle = "Caller card over other apps",
            granted = perms.overlay,
            onClick = {
                context.startActivity(
                    Intent(AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")),
                )
            },
        )
        CgDivider()
        CfgGrantRow(
            title = "Notification Access",
            subtitle = "Needed to read WhatsApp call alerts",
            granted = perms.listener,
            onClick = { context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        )
    }

    SectionLetter("Data")
    Column(Modifier.fillMaxWidth().padding(horizontal = CgGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CfgDataButton(
            label = "Export All Data, Including Texts",
            onClick = { exportLauncher.launch("callguard-export-${System.currentTimeMillis()}.json") },
        )
        CfgDataButton(label = "Clear Cache & Logs", onClick = { confirm = CfgReset.CLEAR })
        CfgDataButton(label = "Reset All", tone = ButtonTone.DANGER, onClick = { confirm = CfgReset.RESET })
    }

    Text(
        text = "CallGuard ${BuildConfig.VERSION_NAME} · DB v${graph.bundled.version} · India",
        style = CgTheme.type.time,
        color = CgTheme.colors.ink2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(start = CgGutter, end = CgGutter, top = 20.dp),
    )

    confirm?.let { action ->
        val clear = action == CfgReset.CLEAR
        CgConfirmDialog(
            title = if (clear) "Clear Cache & Logs?" else "Reset All?",
            body =
                if (clear) {
                    "Call and message logs and learned names go. Your lists, spam marks and settings stay."
                } else {
                    "Lists and settings go back to defaults. Logs and learned names are cleared. Your spam marks stay."
                },
            confirmLabel = if (clear) "Clear" else "Reset",
            onConfirm = {
                confirm = null
                scope.launch {
                    withContext(Dispatchers.IO) {
                        graph.repos.clearAll()
                        if (action == CfgReset.RESET) store.reset()
                    }
                }
            },
            onDismiss = { confirm = null },
        )
    }
}

/** Writes settings and every stored record as one JSON file to [uri], the location the user picked. */
private suspend fun writeExport(
    context: Context,
    graph: AppGraph,
    settings: Settings,
    uri: Uri,
) {
    withContext(Dispatchers.IO) {
        val json =
            JSONObject()
                .put("settings", settings.toJson())
                .put("data", JSONObject(graph.repos.exportJson()))
        context.contentResolver
            .openOutputStream(uri)
            ?.bufferedWriter()
            ?.use { it.write(json.toString(2)) }
    }
}

private fun Settings.toJson(): JSONObject =
    JSONObject()
        .put("contactsOnly", contactsOnly)
        .put("silenceMode", silenceMode)
        .put("ignoreMode", ignoreMode)
        .put("unknownCallerAction", unknownCallerAction.name)
        .put("blockSpam", blockSpam)
        .put("showCardForUnknown", showCardForUnknown)
        .put("onlineLookup", onlineLookup)
        .put("googleContacts", googleContacts)
        .put("bridgeApps", JSONObject(bridgeApps))
        .put("allowList", JSONArray(allowList.toList()))
        .put("blockList", JSONArray(blockList.toList()))

/**
 * The Texts That Ring rows, in the order they show. Each row maps one classifier kind to one switch. SCAM has no row: a
 * scam text always scores as spam, so it goes to the quiet inbox whatever a switch says.
 */
private val ringKindRows =
    listOf(
        RingKindRow(SmsKind.OTP, "OTP", "Login codes & one-time passwords"),
        RingKindRow(SmsKind.FINANCE, "Banks & Investments", "Bank, card, UPI & broker alerts"),
        RingKindRow(SmsKind.GOVERNMENT, "Government", "Tax, passport & official notices"),
        RingKindRow(SmsKind.TRANSACTIONAL, "Service & Bills", "Recharges, bills & account notices"),
        RingKindRow(SmsKind.DELIVERY, "Delivery", "Orders, couriers & tracking"),
        RingKindRow(SmsKind.PERSONAL, "Personal", "People who are not in contacts"),
        RingKindRow(SmsKind.PROMOTIONAL, "Promotions", "Offers, deals & ads"),
    )

private data class RingKindRow(
    val kind: SmsKind,
    val title: String,
    val subtitle: String,
)

/** The segments of Unknown Callers, in the order they show. */
private val unknownCallerActions = listOf(UnknownCallerAction.SILENCE, UnknownCallerAction.BLOCK)

/** A section label, an optional [intro] line, then the rows in one card. */
@Composable
private fun CfgSection(
    title: String,
    intro: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    SectionLetter(title)
    if (intro != null) {
        Text(
            text = intro,
            style = CgTheme.type.small,
            color = CgTheme.colors.ink2,
            modifier = Modifier.padding(start = CgGutter, end = CgGutter, bottom = 8.dp),
        )
    }
    CgCard(content = content)
}

/** The switch at the end of a row. */
private fun toggle(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
): @Composable () -> Unit = { CgToggle(checked = checked, onCheckedChange = onChange) }

/** A numbered identity source. At a large font [tag] moves under the text, and the control at the [end] stays. */
@Composable
private fun CfgSourceRow(
    index: Int,
    title: String,
    detail: String,
    tag: (@Composable ColumnScope.() -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    MonoRow(
        title = title,
        // Makes the 64 dp row the 72 dp of a setting.
        modifier = Modifier.padding(vertical = 4.dp),
        subtitle = detail,
        subtitleMaxLines = Int.MAX_VALUE,
        leading = {
            Text(
                text = index.toString().padStart(2, '0'),
                style = CgTheme.type.time,
                color = CgTheme.colors.ink2,
                modifier = Modifier.widthIn(min = 22.dp),
            )
        },
        trailing = tag,
        end = end,
        inCard = true,
    )
}

@Composable
private fun CfgDragHandle() {
    Column(
        Modifier.size(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) { i ->
            Box(Modifier.width(16.dp).height(2.dp).background(CgTheme.colors.ink2))
            if (i < 2) Spacer(Modifier.height(3.dp))
        }
    }
}

/** A role or permission and its [state] tag. At a large font the tag moves under the text. */
@Composable
private fun CfgPermissionRow(
    title: String,
    subtitle: String,
    good: Boolean,
    state: String,
    onClick: () -> Unit,
) {
    val tag: @Composable () -> Unit = { CgTag(state, kind = if (good) TagKind.SAFE else TagKind.DANGER) }
    val large = isLargeFont()
    SettingRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        below = tag.takeIf { large },
        end = tag.takeUnless { large },
    )
}

@Composable
private fun CfgGrantRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    CfgPermissionRow(title, subtitle, granted, if (granted) "Granted" else "Not granted", onClick)
}

@Composable
private fun CfgDataButton(
    label: String,
    onClick: () -> Unit,
    tone: ButtonTone = ButtonTone.NORMAL,
) {
    val wide = Modifier.fillMaxWidth()
    CgButton(text = label, onClick = onClick, modifier = wide, kind = ButtonKind.OUTLINE, tone = tone)
}
