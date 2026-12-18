package com.callguard.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.LinearLayout
import android.widget.TextView
import com.callguard.R
import com.callguard.spam.classify.Rules
import com.callguard.ui.displayNumber
import com.callguard.ui.initialsOf
import kotlin.math.roundToInt

/**
 * Caller card drawn over another app with TYPE_APPLICATION_OVERLAY, styled like OverlayCardPreview in
 * ui/screens/IncomingCallScreen.kt. Plain Views, one card at a time, shown and dismissed on the main thread.
 * Without "display over other apps" it posts a heads-up notification on the caller_id channel instead.
 */
object OverlayCard {
    private const val DISMISS_MILLIS = 6_000L
    private const val OTP_CARD_RADIUS_DP = 20f
    private const val OTP_INSET_DP = 8f
    private const val OTP_PANEL_RADIUS_DP = 14f
    private const val OTP_PANEL_PAD_DP = 16f
    private const val OTP_HEADER_DP = 48f
    private const val OTP_CLOSE_SP = 28f
    private const val OTP_HEADER_PAD_DP = 24f
    private const val OTP_AVATAR_DP = 40f
    private const val OTP_AVATAR_GAP_DP = 12f
    private const val OTP_CODE_GAP_DP = 12f
    private const val OTP_HINT_GAP_DP = 2f
    private const val OTP_RULE_GAP_DP = 14f
    private const val OTP_ACTION_DP = 48f
    private const val OTP_ACTION_GAP_DP = 12f
    private const val OTP_ACTION_RADIUS_DP = 12f
    private const val OTP_CODE_SP = 32f
    private const val OTP_CODE_SPACING = 0.02f
    private const val OTP_NAME_SP = 16f
    private const val OTP_HINT_SP = 13f
    private const val OTP_BODY_LINES = 3
    private const val OTP_HEADER_SP = 13f
    private const val OTP_TIME_SP = 12f
    private const val OTP_AVATAR_SP = 15f
    private const val OTP_ACTION_SP = 15f
    private const val OTP_COPIED_MILLIS = 1_500L
    private const val OTP_COPY_LABEL = "Copy OTP"
    private const val OTP_COPIED_LABEL = "Copied"
    private const val OTP_HINT = "Don't share your OTP with anyone"
    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val OTP_ACCENT = Color.parseColor("#17784A")
    private val OTP_ACCENT_TINT = Color.parseColor("#E3F1EA")
    private val OTP_PANEL = Color.parseColor("#F5F5F7")
    private val OTP_INK = Color.parseColor("#141416")
    private val OTP_MUTED = Color.parseColor("#5C5C60")
    private val OTP_RULE = Color.parseColor("#E0E0E4")
    private const val FADE_MILLIS = 160L
    private const val CHANNEL_ID = "caller_id"
    private const val NOTIFICATION_ID = 4217

    // Same values as CgColors in ui/theme/Theme.kt. Views cannot read Compose colors.
    private val SURFACE = Color.parseColor("#1B1B1D")
    private val SURFACE_HIGH = Color.parseColor("#2A2A2D")
    private val DIVIDER = Color.parseColor("#1F1F21")
    private val WHITE = Color.parseColor("#FFFFFF")
    private val TEXT_DIM = Color.parseColor("#9A9A9E")
    private val RED = Color.parseColor("#D71921")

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

    /** Shows the card for six seconds, or until it is tapped. Safe to call from any thread. */
    fun show(
        context: Context,
        name: String,
        number: String,
        subtitle: String,
        spam: Boolean = false,
    ) {
        val app = context.applicationContext
        onMain {
            if (!canShow(app)) {
                notifyFallback(app, name, number, subtitle, spam)
                return@onMain
            }
            replaceSlots(CardSlot.CALL)
            val card = buildCard(app, name, number, subtitle, spam)
            if (!present(app, card, layoutParams(app), otpNumber = null, onTap = { dismiss(animate = true) })) {
                notifyFallback(app, name, number, subtitle, spam)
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
            val params = layoutParams(app, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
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
                val gutter = app.dp(16f)
                setPadding(gutter, 0, gutter, 0)
                addView(card, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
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
                y = statusBarHeight(context) + context.dp(8f)
                title = "CallGuardCard"
            }

    private fun buildCard(
        context: Context,
        name: String,
        number: String,
        subtitle: String,
        spam: Boolean,
    ): LinearLayout {
        val res = context.resources

        val avatar =
            FrameLayout(context).apply {
                background = panel(context, SURFACE_HIGH, radiusDp = 17f, strokeDp = 1.5f, strokeColor = WHITE)
                addView(
                    TextView(context).apply {
                        text = initialsOf(name).uppercase()
                        typeface = res.getFont(R.font.doto_black)
                        textSize = 13f
                        letterSpacing = 0.08f
                        setTextColor(WHITE)
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                    },
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
                )
            }

        val labels =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    TextView(context).apply {
                        text = name.uppercase()
                        typeface = res.getFont(R.font.doto_black)
                        textSize = 18f
                        letterSpacing = 0.055f
                        setTextColor(WHITE)
                        isSingleLine = true
                        ellipsize = TextUtils.TruncateAt.END
                        includeFontPadding = false
                    },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
                )
                addView(
                    TextView(context).apply {
                        text = listOf(subtitle.uppercase(), displayNumber(number)).filter { it.isNotBlank() }.joinToString(" · ")
                        typeface = res.getFont(R.font.space_mono_regular)
                        textSize = 11f
                        letterSpacing = 0.14f
                        setTextColor(TEXT_DIM)
                        isSingleLine = true
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = context.dp(4f)
                    },
                )
            }

        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = panel(context, SURFACE, radiusDp = 24f, strokeDp = 1f, strokeColor = DIVIDER)
            val pad = context.dp(14f)
            setPadding(pad, pad, pad, pad)
            isClickable = true
            contentDescription = "Incoming call from $name" + (if (spam) ", likely spam" else "")
            addView(avatar, LinearLayout.LayoutParams(context.dp(52f), context.dp(34f)).apply { marginEnd = context.dp(12f) })
            addView(labels, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (spam) {
                addView(
                    View(context).apply { background = panel(context, RED, radiusDp = 4f) },
                    LinearLayout.LayoutParams(context.dp(8f), context.dp(8f)).apply { marginStart = context.dp(8f) },
                )
            }
        }
    }

    /**
     * OTP card in the Truecaller layout: an accent card with a header (app name, time and Close), and a light panel
     * with the sender, the code and a Copy OTP row. Without a code, the panel shows the text instead.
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
            background = panel(context, OTP_ACCENT, radiusDp = OTP_CARD_RADIUS_DP)
            contentDescription = "One-time code from $title"
            addView(otpHeader(context, onClose), LinearLayout.LayoutParams(MATCH, context.dp(OTP_HEADER_DP)))
            val inset = context.dp(OTP_INSET_DP)
            addView(
                otpPanel(context, title, body, code, onCopy),
                LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(inset, 0, inset, inset) },
            )
        }

    private fun otpHeader(
        context: Context,
        onClose: () -> Unit,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(context).apply {
                    text = "CallGuard"
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = OTP_HEADER_SP
                    setTextColor(WHITE)
                    setPadding(context.dp(OTP_HEADER_PAD_DP), 0, 0, 0)
                },
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
            addView(
                TextView(context).apply {
                    text = "SMS • " + DateFormat.format("HH:mm", System.currentTimeMillis())
                    typeface = Typeface.DEFAULT
                    textSize = OTP_TIME_SP
                    setTextColor(WHITE)
                },
                LinearLayout.LayoutParams(WRAP, WRAP),
            )
            addView(
                LinearLayout(context).apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    addView(
                        TextView(context).apply {
                            text = "×"
                            typeface = Typeface.DEFAULT_BOLD
                            textSize = OTP_CLOSE_SP
                            setTextColor(WHITE)
                            gravity = Gravity.CENTER
                            contentDescription = "Close"
                            setOnClickListener { onClose() }
                        },
                        LinearLayout.LayoutParams(context.dp(OTP_HEADER_DP), context.dp(OTP_HEADER_DP)),
                    )
                },
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
        }

    private fun otpPanel(
        context: Context,
        title: String,
        body: String,
        code: String?,
        onCopy: () -> Unit,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(context, OTP_PANEL, radiusDp = OTP_PANEL_RADIUS_DP)
            val pad = context.dp(OTP_PANEL_PAD_DP)
            setPadding(pad, pad, pad, pad)
            addView(identityRow(context, title), LinearLayout.LayoutParams(MATCH, WRAP))
            if (code == null) {
                addView(
                    bodyText(context, body),
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(OTP_CODE_GAP_DP) },
                )
            } else {
                addView(
                    codeText(context, code),
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(OTP_CODE_GAP_DP) },
                )
                addView(
                    hintText(context),
                    LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = context.dp(OTP_HINT_GAP_DP) },
                )
                addView(
                    View(context).apply { setBackgroundColor(OTP_RULE) },
                    LinearLayout.LayoutParams(MATCH, context.dp(1f)).apply { topMargin = context.dp(OTP_RULE_GAP_DP) },
                )
                addView(
                    copyButton(context, onCopy),
                    LinearLayout.LayoutParams(MATCH, context.dp(OTP_ACTION_DP)).apply {
                        topMargin = context.dp(OTP_ACTION_GAP_DP)
                    },
                )
            }
        }

    /** Round avatar with the sender's first letter, or "#" for a number. Then the sender's name. */
    private fun identityRow(
        context: Context,
        title: String,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val letter = title.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
            addView(
                FrameLayout(context).apply {
                    background =
                        GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(OTP_ACCENT)
                        }
                    addView(
                        TextView(context).apply {
                            text = letter
                            typeface = Typeface.DEFAULT_BOLD
                            textSize = OTP_AVATAR_SP
                            setTextColor(WHITE)
                            gravity = Gravity.CENTER
                        },
                        FrameLayout.LayoutParams(MATCH, MATCH),
                    )
                },
                LinearLayout.LayoutParams(context.dp(OTP_AVATAR_DP), context.dp(OTP_AVATAR_DP)).apply {
                    marginEnd = context.dp(OTP_AVATAR_GAP_DP)
                },
            )
            addView(
                TextView(context).apply {
                    text = title
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    textSize = OTP_NAME_SP
                    setTextColor(OTP_INK)
                    isSingleLine = true
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, WRAP, 1f),
            )
        }

    private fun codeText(
        context: Context,
        code: String,
    ): TextView =
        TextView(context).apply {
            text = code
            typeface = Typeface.DEFAULT_BOLD
            textSize = OTP_CODE_SP
            letterSpacing = OTP_CODE_SPACING
            setTextColor(OTP_INK)
            isSingleLine = true
        }

    private fun hintText(context: Context): TextView =
        TextView(context).apply {
            text = OTP_HINT
            typeface = Typeface.DEFAULT
            textSize = OTP_HINT_SP
            setTextColor(OTP_MUTED)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }

    /** The full text, for a message with no code. */
    private fun bodyText(
        context: Context,
        body: String,
    ): TextView =
        TextView(context).apply {
            text = body
            typeface = Typeface.DEFAULT
            textSize = OTP_NAME_SP
            setTextColor(OTP_INK)
            maxLines = OTP_BODY_LINES
            ellipsize = TextUtils.TruncateAt.END
        }

    /** Full-width tinted row with accent text. Shows "Copied" for a moment after a tap. The card stays up. */
    private fun copyButton(
        context: Context,
        onCopy: () -> Unit,
    ): TextView =
        TextView(context).apply {
            text = OTP_COPY_LABEL
            typeface = Typeface.DEFAULT_BOLD
            textSize = OTP_ACTION_SP
            setTextColor(OTP_ACCENT)
            gravity = Gravity.CENTER
            background = panel(context, OTP_ACCENT_TINT, radiusDp = OTP_ACTION_RADIUS_DP)
            setOnClickListener {
                onCopy()
                text = OTP_COPIED_LABEL
                postDelayed({ text = OTP_COPY_LABEL }, OTP_COPIED_MILLIS)
            }
        }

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
        fill: Int,
        radiusDp: Float,
        strokeDp: Float = 0f,
        strokeColor: Int = Color.TRANSPARENT,
    ): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = context.dpF(radiusDp)
            setColor(fill)
            if (strokeDp > 0f) setStroke(context.dpF(strokeDp).roundToInt().coerceAtLeast(1), strokeColor)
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
                if (spam) "LIKELY SPAM" else null,
                subtitle.uppercase(),
                displayNumber(number),
            ).joinToString(" · ")
        val notification =
            Notification
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle(name)
                .setContentText(details)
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
