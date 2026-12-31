package com.callguard.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import com.callguard.R
import com.callguard.screening.UNKNOWN_CALLER
import com.callguard.screening.notificationNumber
import com.callguard.spam.classify.Rules
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import com.callguard.ui.theme.CgPalette
import com.callguard.ui.theme.DayPalette
import com.callguard.ui.theme.NightPalette
import java.util.Date
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Caller card and OTP card drawn over another app with TYPE_APPLICATION_OVERLAY, as sections 2 to 4 of
 * design/approved/2026-12-31-cards-notifications-icon/spec.md. Plain Views, one card of each kind at a time, shown and
 * dismissed on the main thread. OverlayCardPreview in ui/screens/IncomingCallScreen.kt is the Compose copy of the
 * caller card. Without "display over other apps" the caller card becomes a heads-up notification on the caller_id
 * channel instead.
 */
object OverlayCard {
    private const val DISMISS_MILLIS = 6_000L
    private const val FADE_MILLIS = 160L
    private const val COPIED_MILLIS = 1_500L
    private const val CHANNEL_ID = "caller_id"
    private const val NOTIFICATION_ID = 4217
    private const val COPY_LABEL = "Copy OTP"
    private const val COPIED_LABEL = "Copied"

    // Sizes of the design, in dp.
    private const val GUTTER_DP = 16f
    private const val CALL_TOP_DP = 200f // below the Phone app's incoming-call pop-up
    private const val OTP_TOP_DP = 8f
    private const val CARD_RADIUS_DP = 24f
    private const val CARD_PAD_DP = 16f
    private const val BORDER_DP = 1f
    private const val AVATAR_DP = 40f
    private const val AVATAR_GAP_DP = 12f
    private const val AVATAR_STROKE_DP = 1.5f
    private const val AVATAR_DASH_DP = 4f
    private const val AVATAR_DASH_GAP_DP = 3f
    private const val NAME_GAP_DP = 2f
    private const val LINE_GAP_DP = 4f
    private const val TAG_GAP_DP = 8f
    private const val TAG_HEIGHT_DP = 28f
    private const val TAG_PAD_DP = 12f
    private const val TAG_RADIUS_DP = 6f
    private const val HEADER_TOP_DP = 4f
    private const val MARK_DP = 16f
    private const val MARK_GAP_DP = 8f
    private const val TIME_GAP_DP = 6f
    private const val CLOSE_DP = 48f
    private const val CLOSE_OUTSET_DP = 12f // the close button reaches this far into the card's end padding
    private const val CODE_GAP_DP = 12f
    private const val BODY_GAP_DP = 8f
    private const val ACTION_GAP_DP = 16f
    private const val ACTION_DP = 56f
    private const val ACTION_ICON_DP = 20f
    private const val ACTION_ICON_GAP_DP = 8f
    private const val ROUND_DP = 999f
    private const val RIPPLE_ALPHA = 0.2f

    private const val LARGE_FONT = 1.5f
    private const val CODE_LONG = 6
    private const val NAME_LINES = 2
    private const val NAME_LINES_LARGE = 3
    private const val SNIPPET_LINES = 2
    private const val SNIPPET_LINES_LARGE = 3
    private const val BODY_LINES = 3
    private const val BODY_LINES_LARGE = 6
    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    // The spam wash: how much of dangerWash lies over the card fill at each stop, from the top.
    private val WASH_STRENGTH = floatArrayOf(1f, 0.45f, 0.12f, 0f, 0f)
    private val WASH_STOPS = floatArrayOf(0f, 0.22f, 0.42f, 0.62f, 1f)

    /** A text style of the design. Size and line are in sp. [cap] is the largest font scale the style follows. */
    private data class CardStyle(
        val size: Float,
        val line: Float,
        val weight: Int,
        val width: Int? = null,
        val tracking: Float = 0f,
        val cap: Float = 2f,
    ) {
        /** Archivo has a width axis. JetBrains Mono, the styles without a width, has none. */
        val font: Int get() = if (width == null) R.font.jetbrains_mono_variable else R.font.archivo_variable
        val axes: String get() = "'wght' $weight" + (width?.let { ", 'wdth' $it" } ?: "")
    }

    private val NAME = CardStyle(20f, 25f, weight = 700, width = 114, tracking = -0.02f, cap = 1.5f)
    private val ROW_TITLE = CardStyle(15f, 20f, weight = 600, width = 114)
    private val BUTTON = CardStyle(15.5f, 20f, weight = 600, width = 114)
    private val BRAND = CardStyle(13f, 18f, weight = 700, width = 114)
    private val LABEL = CardStyle(13f, 18f, weight = 600, width = 92)
    private val SMALL = CardStyle(13f, 18f, weight = 400, width = 92)
    private val BODY = CardStyle(15f, 22f, weight = 400, width = 92)
    private val INITIALS = CardStyle(13f, 16f, weight = 600, width = 92, cap = 1.3f)
    private val NUMBER = CardStyle(15f, 20f, weight = 500, tracking = -0.01f)
    private val CODE = CardStyle(36f, 44f, weight = 600, tracking = 0.04f, cap = 1.3f)
    private val SMALLER_CODE = CODE.copy(size = 28f, line = 36f)

    private class Shown(
        val context: Context,
        val root: View,
        /** E.164 number of the OTP text this card shows. Null for a call card. */
        val otpNumber: String?,
    )

    private val main = Handler(Looper.getMainLooper())
    private val autoDismiss = Runnable { dismiss(animate = true) }
    private var shown: Shown? = null
    private var otpShown: Shown? = null

    /** True once the user has allowed CallGuard to draw over other apps. */
    fun canShow(context: Context): Boolean = android.provider.Settings.canDrawOverlays(context)

    /**
     * Shows the card for six seconds, or until it is tapped. A null [name] is a caller with no name. Safe to call from
     * any thread.
     */
    fun show(
        context: Context,
        name: String?,
        number: String,
        subtitle: String,
        spam: Boolean = false,
    ) {
        val app = context.applicationContext
        val title = name ?: UNKNOWN_CALLER
        onMain {
            if (!canShow(app)) {
                notifyFallback(app, title, number, subtitle, spam)
                return@onMain
            }
            replaceSlots(CardSlot.CALL)
            val card = buildCard(app, name, number, subtitle, spam)
            val params = layoutParams(app, CALL_TOP_DP)
            if (!present(app, card, params, otpNumber = null, onTap = { dismiss(animate = true) })) {
                notifyFallback(app, title, number, subtitle, spam)
                return@onMain
            }
            main.postDelayed(autoDismiss, DISMISS_MILLIS)
        }
    }

    /**
     * Persistent card for an OTP text: sender, code or text, and COPY and CLOSE. It has no timeout and does not
     * close on a touch outside. It stays until CLOSE is tapped or [closeOtp] is called for [number]. Tapping the
     * card calls [onOpen] and leaves it on screen. A new OTP card replaces the previous OTP card. A call card never
     * removes it. Safe to call from any thread.
     */
    fun showOtp(
        context: Context,
        number: String,
        title: String,
        body: String,
        onOpen: () -> Unit,
        onClose: () -> Unit,
    ) {
        val app = context.applicationContext
        onMain {
            if (!canShow(app)) return@onMain
            replaceSlots(CardSlot.OTP)
            val code = Rules.otpCode(body)
            val card =
                buildOtpCard(
                    app,
                    title,
                    body,
                    code,
                    onCopy = { code?.let { copyCode(app, it) } },
                    onClose = {
                        closeOtp(number)
                        onClose()
                    },
                )
            val params = layoutParams(app, OTP_TOP_DP, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
            present(app, card, params, otpNumber = number, onTap = onOpen)
        }
    }

    /** Removes the OTP card for [number] when it is on screen. Safe to call from any thread. */
    fun closeOtp(number: String) =
        onMain {
            if (otpShown?.otpNumber == number) dismissOtp(animate = true)
        }

    /**
     * Adds [card] in a full-width frame and fades it in. A tap on the card calls [onTap] while the card is still on
     * screen. Returns false when the window was refused.
     */
    private fun present(
        app: Context,
        card: LinearLayout,
        params: WindowManager.LayoutParams,
        otpNumber: String?,
        onTap: () -> Unit,
    ): Boolean {
        val root =
            FrameLayout(app).apply {
                val gutter = app.dp(GUTTER_DP)
                setPadding(gutter, 0, gutter, 0)
                addView(card, FrameLayout.LayoutParams(MATCH, WRAP))
            }
        card.setOnClickListener { if (shown?.root === root || otpShown?.root === root) onTap() }
        try {
            app.getSystemService(WindowManager::class.java).addView(root, params)
        } catch (e: RuntimeException) {
            // the window was refused, for example BadTokenException
            return false
        }
        val entry = Shown(app, root, otpNumber)
        if (otpNumber == null) shown = entry else otpShown = entry
        root.alpha = 0f
        root
            .animate()
            .alpha(1f)
            .setDuration(FADE_MILLIS)
            .start()
        return true
    }

    /** Removes the cards that a new card of [kind] replaces. */
    private fun replaceSlots(kind: CardSlot) {
        for (slot in slotsReplacedBy(kind)) {
            when (slot) {
                CardSlot.CALL -> dismiss(animate = false)
                CardSlot.OTP -> dismissOtp(animate = false)
            }
        }
    }

    private fun dismiss(animate: Boolean) {
        main.removeCallbacks(autoDismiss)
        val current = shown ?: return
        shown = null
        remove(current, animate)
    }

    private fun dismissOtp(animate: Boolean) {
        val current = otpShown ?: return
        otpShown = null
        remove(current, animate)
    }

    private fun remove(
        current: Shown,
        animate: Boolean,
    ) {
        if (animate) {
            current.root
                .animate()
                .alpha(0f)
                .setDuration(FADE_MILLIS)
                .withEndAction { removeRoot(current) }
                .start()
        } else {
            removeRoot(current)
        }
    }

    private fun removeRoot(current: Shown) {
        try {
            current.context.getSystemService(WindowManager::class.java).removeView(current.root)
        } catch (e: IllegalArgumentException) {
            // Already removed, for example after the overlay permission was revoked.
        }
    }

    private fun layoutParams(
        context: Context,
        topDp: Float,
        extraFlags: Int = 0,
    ): WindowManager.LayoutParams =
        WindowManager
            .LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    extraFlags,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP
                y = statusBarHeight(context) + context.dp(topDp)
                title = "CallGuardCard"
            }

    private fun buildCard(
        context: Context,
        name: String?,
        number: String,
        subtitle: String,
        spam: Boolean,
    ): LinearLayout {
        val colors = context.palette()
        val large = context.isLargeFont()
        val title = name ?: UNKNOWN_CALLER
        val lines =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(context.text(subtitle, LABEL, colors.ink2))
                val nameView = context.text(title, NAME, colors.ink).clamp(if (large) NAME_LINES_LARGE else NAME_LINES)
                addView(nameView, context.below(NAME_GAP_DP))
                addView(context.text(displayNumber(number), NUMBER, colors.ink2), context.below(LINE_GAP_DP))
                if (spam) {
                    val tag = LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = context.dp(TAG_GAP_DP) }
                    addView(spamTag(context), tag)
                }
            }
        return LinearLayout(context).apply {
            isBaselineAligned = false
            background = panel(context, CARD_RADIUS_DP, colors.island, colors.edge).apply { if (spam) wash(colors) }
            val pad = context.dp(CARD_PAD_DP)
            setPadding(pad, pad, pad, pad)
            val spoken = "Incoming call from $title, ${displayNumber(number)}"
            contentDescription = spoken + (if (spam) ", likely spam" else "")
            if (!large) addView(avatar(context, name), context.avatarParams())
            addView(lines, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
    }

    private fun spamTag(context: Context): TextView =
        context.text("Likely Spam", LABEL, context.palette().danger).apply {
            gravity = Gravity.CENTER_VERTICAL
            minHeight = context.dp(TAG_HEIGHT_DP)
            val side = context.dp(TAG_PAD_DP)
            setPadding(side, paddingTop, side, paddingBottom)
            background = panel(context, TAG_RADIUS_DP, context.palette().dangerWash)
        }

    /** Initials in a circle. A null [name] shows "??" in a dashed circle with no fill. */
    private fun avatar(
        context: Context,
        name: String?,
    ): TextView {
        val colors = context.palette()
        val color = if (name == null) colors.ink2 else colors.ink
        return context.text(initialsOf(name).uppercase(), INITIALS, color).apply {
            gravity = Gravity.CENTER
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            background =
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (name == null) {
                        val dash = context.dpF(AVATAR_DASH_DP)
                        val gap = context.dpF(AVATAR_DASH_GAP_DP)
                        setStroke(context.dp(AVATAR_STROKE_DP), colors.edge.toArgb(), dash, gap)
                    } else {
                        setColor(colors.raised.toArgb())
                    }
                }
        }
    }

    /**
     * OTP card: a header (mark, brand, "SMS · time", Close), the sender, the code, the text and a full-width Copy OTP
     * button. Without a code, the card shows the text instead and has no button.
     */
    private fun buildOtpCard(
        context: Context,
        title: String,
        body: String,
        code: String?,
        onCopy: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val colors = context.palette()
            val large = context.isLargeFont()
            background = panel(context, CARD_RADIUS_DP, colors.island, colors.edge)
            val pad = context.dp(CARD_PAD_DP)
            setPadding(pad, context.dp(HEADER_TOP_DP), pad, pad)
            clipToPadding = false
            contentDescription = "One-time code from $title"
            addView(otpHeader(context, onClose), context.below(0f).apply { marginEnd = -context.dp(CLOSE_OUTSET_DP) })
            addView(senderRow(context, title), context.below(LINE_GAP_DP))
            if (code == null) {
                val text = context.text(body, BODY, colors.ink).clamp(if (large) BODY_LINES_LARGE else BODY_LINES)
                addView(text, context.below(BODY_GAP_DP))
            } else {
                val style = if (code.length > CODE_LONG) SMALLER_CODE else CODE
                val codeView = context.text(code, style, colors.ink).apply { isScreenReaderFocusable = true }
                addView(codeView, context.below(CODE_GAP_DP))
                val lines = if (large) SNIPPET_LINES_LARGE else SNIPPET_LINES
                val snippet = context.text(body, SMALL, colors.ink2).clamp(lines)
                addView(snippet, context.below(LINE_GAP_DP))
                addView(copyButton(context, onCopy), context.below(ACTION_GAP_DP))
            }
        }

    /** Brand and "SMS · time" at the start, Close at the end. With large text the time goes under the brand. */
    private fun otpHeader(
        context: Context,
        onClose: () -> Unit,
    ): LinearLayout {
        val colors = context.palette()
        val large = context.isLargeFont()
        val brand =
            LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    icon(context, R.drawable.ic_card_mark, colors.ink2),
                    LinearLayout.LayoutParams(context.dp(MARK_DP), context.dp(MARK_DP)).apply {
                        marginEnd = context.dp(MARK_GAP_DP)
                    },
                )
                addView(context.text("CallGuard", BRAND, colors.ink))
            }
        val words =
            LinearLayout(context).apply {
                if (large) orientation = LinearLayout.VERTICAL
                addView(brand, LinearLayout.LayoutParams(WRAP, WRAP))
                val time = "SMS · " + DateFormat.getTimeFormat(context).format(Date())
                addView(
                    context.text(time, SMALL, colors.ink2),
                    LinearLayout.LayoutParams(WRAP, WRAP).apply { if (!large) marginStart = context.dp(TIME_GAP_DP) },
                )
            }
        val close =
            icon(context, R.drawable.ic_card_close, colors.ink).apply {
                scaleType = ImageView.ScaleType.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                contentDescription = "Close"
                setOnClickListener { onClose() }
            }
        return LinearLayout(context).apply {
            isBaselineAligned = false
            addView(words, LinearLayout.LayoutParams(0, WRAP, 1f).apply { gravity = Gravity.CENTER_VERTICAL })
            addView(close, LinearLayout.LayoutParams(context.dp(CLOSE_DP), context.dp(CLOSE_DP)))
        }
    }

    /** The sender's avatar, "??" when the title has no letter, then the sender's name or number. */
    private fun senderRow(
        context: Context,
        title: String,
    ): LinearLayout =
        LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            isBaselineAligned = false
            if (!context.isLargeFont()) {
                addView(avatar(context, title.takeIf { it.any(Char::isLetter) }), context.avatarParams())
            }
            val sender = context.text(title, ROW_TITLE, context.palette().ink).clamp(NAME_LINES)
            addView(sender, LinearLayout.LayoutParams(0, WRAP, 1f))
        }

    /** Full-width button with a ripple. Shows a check and "Copied" briefly after a tap. The card stays up. */
    private fun copyButton(
        context: Context,
        onCopy: () -> Unit,
    ): LinearLayout {
        val colors = context.palette()
        val icon = icon(context, R.drawable.ic_card_copy, colors.onPrimary)
        val label = context.text(COPY_LABEL, BUTTON, colors.onPrimary)
        return LinearLayout(context).apply {
            gravity = Gravity.CENTER
            minimumHeight = context.dp(ACTION_DP)
            val ripple = ColorStateList.valueOf(colors.onPrimary.copy(alpha = RIPPLE_ALPHA).toArgb())
            background = RippleDrawable(ripple, panel(context, ROUND_DP, colors.primary), null)
            addView(
                icon,
                LinearLayout.LayoutParams(context.dp(ACTION_ICON_DP), context.dp(ACTION_ICON_DP)).apply {
                    marginEnd = context.dp(ACTION_ICON_GAP_DP)
                },
            )
            addView(label, LinearLayout.LayoutParams(WRAP, WRAP))
            setOnClickListener {
                onCopy()
                icon.setImageResource(R.drawable.ic_card_check)
                label.text = COPIED_LABEL
                postDelayed({
                    icon.setImageResource(R.drawable.ic_card_copy)
                    label.text = COPY_LABEL
                }, COPIED_MILLIS)
            }
        }
    }

    /** A card drawable in [color]. It is decoration unless the caller names it. */
    private fun icon(
        context: Context,
        drawable: Int,
        color: Color,
    ): ImageView =
        ImageView(context).apply {
            setImageResource(drawable)
            imageTintList = ColorStateList.valueOf(color.toArgb())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    /**
     * A TextView in [style]. A capped style is sized in pixels, so it stops growing at its cap. The padding and line
     * spacing give each line the line height of the style.
     */
    private fun Context.text(
        value: CharSequence,
        style: CardStyle,
        color: Color,
    ): TextView =
        TextView(this).apply {
            text = value
            typeface = resources.getFont(style.font)
            fontVariationSettings = style.axes
            val unit = resources.displayMetrics.density * min(resources.configuration.fontScale, style.cap)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, style.size * unit)
            letterSpacing = style.tracking
            setTextColor(color.toArgb())
            includeFontPadding = false
            val extra = (style.line * unit).roundToInt() - paint.getFontMetricsInt(null)
            setLineSpacing(extra.toFloat(), 1f)
            val above = (extra / 2).coerceAtLeast(0)
            setPadding(0, above, 0, (extra - above).coerceAtLeast(0))
        }

    private fun TextView.clamp(lines: Int): TextView =
        apply {
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
        }

    private fun Context.below(gapDp: Float) = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(gapDp) }

    private fun Context.avatarParams(): LinearLayout.LayoutParams {
        val size = dp(AVATAR_DP)
        return LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(AVATAR_GAP_DP) }
    }

    /** Plain Views cannot read the Compose theme, so they pick the palette that the system setting asks for. */
    private fun Context.palette(): CgPalette {
        val mode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (mode == Configuration.UI_MODE_NIGHT_YES) NightPalette else DayPalette
    }

    private fun Context.isLargeFont(): Boolean = resources.configuration.fontScale >= LARGE_FONT

    /** Copies the one-time code to the clipboard. */
    private fun copyCode(
        context: Context,
        code: String,
    ) {
        val clip = ClipData.newPlainText("One-time code", code)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(clip)
    }

    private fun panel(
        context: Context,
        radiusDp: Float,
        fill: Color,
        edge: Color? = null,
    ): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpF(radiusDp)
            setColor(fill.toArgb())
            if (edge != null) setStroke(context.dp(BORDER_DP).coerceAtLeast(1), edge.toArgb())
        }

    /** Replaces the card fill with a fade from dangerWash at the top. */
    private fun GradientDrawable.wash(colors: CgPalette) {
        val fills =
            WASH_STRENGTH.map {
                colors.dangerWash
                    .copy(alpha = it)
                    .compositeOver(colors.island)
                    .toArgb()
            }
        orientation = GradientDrawable.Orientation.TOP_BOTTOM
        setColors(fills.toIntArray(), WASH_STOPS)
    }

    private fun statusBarHeight(context: Context): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else context.dp(24f)
    }

    /** Heads-up notification used when the card cannot be drawn. The post is dropped when notifications are not allowed. */
    private fun notifyFallback(
        context: Context,
        name: String,
        number: String,
        subtitle: String,
        spam: Boolean,
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Caller ID", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Name cards for calls from other apps" },
            )
        }
        val details =
            listOfNotNull(
                if (spam) "Likely Spam" else null,
                subtitle,
                notificationNumber(number),
            ).joinToString(" · ")
        val notification =
            Notification
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_callguard)
                .setColor(context.getColor(R.color.notification_accent))
                .setContentTitle(name)
                .setContentText(details)
                .setStyle(Notification.BigTextStyle().bigText(details))
                .setCategory(Notification.CATEGORY_CALL)
                .setAutoCancel(true)
                .setTimeoutAfter(DISMISS_MILLIS)
                .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post { block() }
    }

    private fun Context.dpF(value: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    private fun Context.dp(value: Float): Int = dpF(value).roundToInt()
}
