package com.callguard.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.callguard.CallGuardApp
import com.callguard.core.PhoneNumber
import com.callguard.core.PhoneNumbers
import com.callguard.messaging.DeliveryState
import com.callguard.messaging.MessageNotifier
import com.callguard.messaging.SmsCount
import com.callguard.messaging.SmsProvider
import com.callguard.messaging.ThreadMessage
import com.callguard.messaging.ThreadRow
import com.callguard.messaging.isDefaultSmsApp
import com.callguard.messaging.smsCount
import com.callguard.messaging.threadRows
import com.callguard.ui.LinkRow
import com.callguard.ui.call.keyboardLeavesLittleRoom
import com.callguard.ui.components.CgButton
import com.callguard.ui.components.CgIconButton
import com.callguard.ui.components.CgLabel
import com.callguard.ui.components.CgMenu
import com.callguard.ui.components.CgMenuItem
import com.callguard.ui.components.RoundKey
import com.callguard.ui.components.TopBar
import com.callguard.ui.dayLabel
import com.callguard.ui.firstLinkUrl
import com.callguard.ui.linkified
import com.callguard.ui.rememberPlaceCall
import com.callguard.ui.theme.CgTheme
import com.callguard.ui.timeLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

private val BubbleMaxWidth = 290.dp
private val BubbleCorner = 20.dp
private val BubbleTail = 6.dp

/** How far the middle of the 2 dp selection line is from the bubble, which leaves 2 dp between them. */
private val SelectionOutset = 3.dp
private const val PENDING_ALPHA = 0.72f
private const val SENT_ADDRESS_ALPHA = 0.75f

/** The body style with its full line height, so a one line bubble is 42 dp high. */
private val BubbleText =
    CgTheme.type.body.copy(
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

/**
 * One conversation with [number]: its texts from the SMS provider, oldest first, with a day heading before each day
 * and a delivery mark on each outgoing text. Opening the thread marks its texts read and clears their notification.
 * The list reloads when the provider changes, so a text that arrives while the screen is open appears.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreadScreen(
    number: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val graph = CallGuardApp.graph(context)
    val target = remember(number) { PhoneNumber(number) }
    val scope = rememberCoroutineScope()
    val placeCall = rememberPlaceCall()
    val name by produceState<String?>(initialValue = null, target) {
        value = withContext(Dispatchers.IO) { graph.resolutionPolicy.resolve(target).name }
    }

    var canRead by remember { mutableStateOf(hasSmsPermission(context, Manifest.permission.READ_SMS)) }
    var canSend by remember { mutableStateOf(hasSmsPermission(context, Manifest.permission.SEND_SMS)) }
    var messages by remember { mutableStateOf<List<ThreadMessage>>(emptyList()) }
    var draft by rememberSaveable { mutableStateOf("") }
    var sendFailed by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    // Looked up each time, so the bar follows the text as it is now, and closes when the text is gone.
    val selected = messages.firstOrNull { it.id == selectedId }
    BackHandler(enabled = selected != null) { selectedId = null }

    fun reload() {
        scope.launch {
            messages =
                withContext(Dispatchers.IO) {
                    val loaded = SmsProvider.thread(context, target)
                    if (loaded.any { it.isUnreadIncoming } && isDefaultSmsApp(context)) {
                        SmsProvider.markRead(context, target)
                    }
                    MessageNotifier.cancel(context, target)
                    loaded
                }
        }
    }

    LaunchedEffect(canRead, target) {
        if (canRead) reload()
    }

    DisposableEffect(number) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = reload()
            }
        context.contentResolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            canRead = hasSmsPermission(context, Manifest.permission.READ_SMS)
            canSend = hasSmsPermission(context, Manifest.permission.SEND_SMS)
        }

    fun send() {
        val text = draft.trim()
        if (text.isEmpty()) return
        if (!canSend) {
            permissions.launch(arrayOf(Manifest.permission.SEND_SMS))
            return
        }
        scope.launch {
            val error =
                withContext(Dispatchers.IO) {
                    runCatching { SmsProvider.send(context, target, text) }.exceptionOrNull()
                }
            sendFailed = error != null
            if (error == null) draft = ""
            reload()
        }
    }

    fun resend(message: ThreadMessage) {
        scope.launch {
            val error =
                withContext(Dispatchers.IO) {
                    runCatching {
                        SmsProvider.send(context, target, message.body)
                        SmsProvider.deleteMessage(context, message.id)
                    }.exceptionOrNull()
                }
            sendFailed = error != null
            reload()
        }
    }

    fun delete(message: ThreadMessage) {
        scope.launch {
            withContext(Dispatchers.IO) { SmsProvider.deleteMessage(context, message.id) }
            reload()
        }
    }

    val rows = remember(messages) { threadRows(messages, ZoneId.systemDefault()) }
    val listState = rememberLazyListState()
    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) listState.scrollToItem(rows.lastIndex)
    }
    // The list shrinks when the keyboard opens; keep the newest text in view.
    val imeOpen = WindowInsets.isImeVisible
    LaunchedEffect(imeOpen) {
        // Wait for the keyboard to finish sliding up, so the scroll lands on the final viewport.
        if (imeOpen) {
            delay(400)
            if (rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
        }
    }

    val numberLabel = PhoneNumbers.format(target)
    val littleRoom = keyboardLeavesLittleRoom()
    Column(Modifier.fillMaxSize().background(CgTheme.colors.paper)) {
        if (littleRoom) {
            // The header gives way to the field and Send. The status bar keeps its place.
            Spacer(Modifier.statusBarsPadding())
        } else if (selected == null) {
            ThreadHeader(
                title = name ?: numberLabel,
                subtitle = if (name != null) numberLabel else null,
                onBack = onBack,
                onCall = { placeCall(target.e164) },
                onAllow = {
                    scope.launch {
                        withContext(Dispatchers.IO) { graph.settingsStore.allow(target) }
                        context.toast("Sender allowed")
                    }
                },
                onBlock = {
                    scope.launch {
                        withContext(Dispatchers.IO) { graph.settingsStore.block(target) }
                        context.toast("Sender blocked")
                    }
                },
            )
        } else {
            SelectionBar(
                canResend = selected.state == DeliveryState.FAILED,
                onClose = { selectedId = null },
                onCopy = {
                    selectedId = null
                    context
                        .getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("text message", selected.body))
                },
                onResend = {
                    selectedId = null
                    resend(selected)
                },
                onDelete = {
                    selectedId = null
                    delete(selected)
                },
            )
        }
        // Everything above the compose bar shares what the bar leaves, so the field is never squeezed.
        Column(Modifier.weight(1f).fillMaxWidth()) {
            if (canRead) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(
                        rows,
                        key = {
                            when (it) {
                                is ThreadRow.Day -> "day-${it.millis}"
                                is ThreadRow.Text -> "msg-${it.message.id}"
                            }
                        },
                    ) { row ->
                        when (row) {
                            is ThreadRow.Day -> {
                                CgLabel(
                                    text = dayLabel(row.millis),
                                    modifier = Modifier.fillMaxWidth().wrapContentWidth().padding(vertical = 6.dp),
                                )
                            }

                            is ThreadRow.Text -> {
                                Bubble(
                                    message = row.message,
                                    isSelected = selected?.id == row.message.id,
                                    onLongPress = { selectedId = row.message.id },
                                )
                            }
                        }
                    }
                }
            } else {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Read SMS permission needed",
                        style = CgTheme.type.small,
                        color = CgTheme.colors.ink2,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    CgButton(
                        text = "Grant Read SMS",
                        onClick = { permissions.launch(arrayOf(Manifest.permission.READ_SMS)) },
                    )
                }
            }
            if (sendFailed) {
                Text(
                    text = "Send failed · check SMS permission",
                    style = CgTheme.type.small,
                    color = CgTheme.colors.danger,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
        }
        ComposeBar(
            draft = draft,
            littleRoom = littleRoom,
            onDraftChange = { draft = it },
            onSend = { send() },
        )
    }
}

@Composable
private fun ThreadHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onAllow: () -> Unit,
    onBlock: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    TopBar(
        title = title,
        modifier = Modifier.statusBarsPadding(),
        subtitle = subtitle,
        navigation = { CgIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack) },
    ) {
        CgIconButton(Icons.Filled.Call, "Call", onCall)
        Box {
            CgIconButton(Icons.Filled.MoreVert, "More", { menuOpen = true })
            CgMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                CgMenuItem(
                    text = "Allow Sender",
                    onClick = {
                        menuOpen = false
                        onAllow()
                    },
                )
                CgMenuItem(
                    text = "Block Sender",
                    onClick = {
                        menuOpen = false
                        onBlock()
                    },
                    danger = true,
                )
            }
        }
    }
}

/** Takes the place of the header while a text is selected. */
@Composable
private fun SelectionBar(
    canResend: Boolean,
    onClose: () -> Unit,
    onCopy: () -> Unit,
    onResend: () -> Unit,
    onDelete: () -> Unit,
) {
    TopBar(
        title = "1 selected",
        modifier = Modifier.statusBarsPadding(),
        selecting = true,
        navigation = { CgIconButton(Icons.Filled.Close, "Done", onClose) },
    ) {
        CgIconButton(Icons.Filled.ContentCopy, "Copy", onCopy)
        if (canResend) CgIconButton(Icons.AutoMirrored.Filled.Send, "Resend", onResend)
        CgIconButton(Icons.Filled.Delete, "Delete", onDelete)
    }
}

@Composable
private fun Bubble(
    message: ThreadMessage,
    isSelected: Boolean,
    onLongPress: () -> Unit,
) {
    val state = message.state
    val fromMe = state != DeliveryState.RECEIVED
    val look = bubbleLook(state)
    val shape = bubbleShape(fromMe)
    val spark = CgTheme.colors.spark
    val danger = CgTheme.colors.danger
    val failedBorder = if (state == DeliveryState.FAILED) Modifier.border(1.dp, danger, shape) else Modifier
    // A line around the selected bubble, drawn outside it so that nothing moves.
    val selection =
        if (isSelected) {
            Modifier.semantics { selected = true }.drawBehind {
                val out = SelectionOutset.toPx()
                val grown = Size(size.width + 2 * out, size.height + 2 * out)
                val outline = bubbleShape(fromMe, SelectionOutset).createOutline(grown, layoutDirection, this)
                translate(-out, -out) { drawOutline(outline, spark, style = Stroke(2.dp.toPx())) }
            }
        } else {
            Modifier
        }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
    ) {
        Box(
            Modifier
                .widthIn(max = BubbleMaxWidth)
                .then(selection)
                .clip(shape)
                .background(look.fill)
                .then(failedBorder)
                .pointerInput(message.id) { detectTapGestures(onLongPress = { onLongPress() }) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column {
                Text(
                    text = linkified(message.body, look.link),
                    style = BubbleText,
                    color = look.text,
                )
                firstLinkUrl(message.body)?.let { url ->
                    LinkRow(url, look.link, look.address, Modifier.padding(top = 8.dp))
                }
            }
        }
        StatusLine(message)
    }
}

private fun bubbleShape(
    fromMe: Boolean,
    grow: Dp = 0.dp,
): RoundedCornerShape =
    RoundedCornerShape(
        topStart = BubbleCorner + grow,
        topEnd = BubbleCorner + grow,
        bottomEnd = (if (fromMe) BubbleTail else BubbleCorner) + grow,
        bottomStart = (if (fromMe) BubbleCorner else BubbleTail) + grow,
    )

private class BubbleLook(
    val fill: Color,
    val text: Color,
    val link: Color,
    val address: Color,
)

@Composable
@ReadOnlyComposable
private fun bubbleLook(state: DeliveryState): BubbleLook {
    val colors = CgTheme.colors
    val onPrimary = colors.onPrimary
    val sentAddress = onPrimary.copy(alpha = SENT_ADDRESS_ALPHA)
    return when (state) {
        DeliveryState.RECEIVED -> BubbleLook(colors.raised, colors.ink, colors.safe, colors.ink2)
        DeliveryState.SENT -> BubbleLook(colors.primary, onPrimary, onPrimary, sentAddress)
        DeliveryState.PENDING -> BubbleLook(colors.primary.copy(alpha = PENDING_ALPHA), onPrimary, onPrimary, onPrimary)
        DeliveryState.FAILED -> BubbleLook(colors.dangerWash, colors.danger, colors.danger, colors.danger)
    }
}

/** Time under a bubble, with the delivery mark for outgoing texts. */
@Composable
private fun StatusLine(message: ThreadMessage) {
    val colors = CgTheme.colors
    Row(
        Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = timeLabel(message.timestamp),
            style = CgTheme.type.time,
            color = colors.ink2,
        )
        val (icon, label, tint) =
            when (message.state) {
                DeliveryState.RECEIVED -> return
                DeliveryState.PENDING -> Triple(Icons.Filled.Schedule, "Sending", colors.ink2)
                DeliveryState.SENT -> Triple(Icons.Filled.Done, "Sent", colors.ink2)
                DeliveryState.FAILED -> Triple(Icons.Filled.ErrorOutline, "Failed", colors.danger)
            }
        Spacer(Modifier.width(16.dp))
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = CgTheme.type.time, color = tint)
    }
}

@Composable
private fun ComposeBar(
    draft: String,
    littleRoom: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val colors = CgTheme.colors
    val count = remember(draft) { smsCount(draft) }
    // AppNav keeps this bar above the keyboard, which takes the navigation bar's place.
    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)) {
        if (draft.isNotEmpty() && !littleRoom) {
            Text(
                text = counterLabel(count),
                style = CgTheme.type.time,
                color = if (count.parts > 1) colors.caution else colors.ink2,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
            )
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = if (littleRoom) 4.dp else 8.dp,
                    bottom = if (littleRoom) 4.dp else 12.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                maxLines = 5,
                modifier = Modifier.weight(1f),
                textStyle = CgTheme.type.body.copy(color = colors.ink),
                cursorBrush = SolidColor(colors.spark),
                decorationBox = { inner ->
                    // The whole pill is the field, so a tap anywhere on it starts typing.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.raised)
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.isEmpty()) {
                            Text(text = "Message", style = CgTheme.type.body, color = colors.ink2)
                        }
                        inner()
                    }
                },
            )
            RoundKey(
                onClick = onSend,
                size = 52.dp,
                containerColor = colors.primary,
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}

private fun counterLabel(count: SmsCount): String {
    val parts = if (count.parts == 1) "part" else "parts"
    val script = if (count.unicode) " · Unicode" else ""
    return "${count.remaining} left · ${count.parts} $parts$script"
}

private fun hasSmsPermission(
    context: Context,
    permission: String,
): Boolean = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

private fun Context.toast(text: String) {
    Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}
