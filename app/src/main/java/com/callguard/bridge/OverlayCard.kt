package com.callguard.bridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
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
    private const val OTP_RADIUS_DP = 20f
    private const val OTP_PAD_DP = 20f
    private const val OTP_SENDER_SP = 12f
    private const val OTP_SENDER_SPACING = 0.08f
    private const val OTP_CODE_SP = 44f
    private const val OTP_CODE_SPACING = 0.04f
    private const val OTP_BODY_SP = 14f
    private const val OTP_BODY_LINES = 3
    private const val OTP_GAP_DP = 8f
    private const val OTP_ROW_GAP_DP = 16f
    private const val OTP_TOUCH_DP = 48f
    private const val OTP_BUTTON_PAD_DP = 16f
    private const val OTP_BUTTON_RADIUS_DP = 12f
    private const val OTP_BUTTON_SP = 12f
    private const val OTP_BUTTON_SPACING = 0.06f
    private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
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
            dismiss(animate = false)
            val card = buildCard(app, name, number, subtitle, spam)
            if (!present(app, card, layoutParams(app), otpNumber = null, onTap = { dismiss(animate = true) })) {
                notifyFallback(app, name, number, subtitle, spam)
                return@onMain
            }
            main.postDelayed(autoDismiss, DISMISS_MILLIS)
        }
    }

    /**
     * Persistent card for an OTP text: sender, text and a Close button. It has no timeout and does not close on a
     * touch outside. It stays until Close is tapped or [closeOtp] is called for [number]. Tapping the card calls
     * [onOpen] and leaves it on screen. A new OTP card replaces the card on screen. Safe to call from any thread.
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
            dismiss(animate = false)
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
            if (shown?.otpNumber == number) dismiss(animate = true)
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
        card.setOnClickListener { if (shown?.root === root) onTap() }
        try {
            app.getSystemService(WindowManager::class.java).addView(root, params)
        } catch (e: RuntimeException) {
            // the window was refused, for example BadTokenException
            return false
        }
        shown = Shown(app, root, otpNumber)
        root.alpha = 0f
        root
            .animate()
            .alpha(1f)
            .setDuration(FADE_MILLIS)
            .start()
        return true
    }

    private fun dismiss(animate: Boolean) {
        main.removeCallbacks(autoDismiss)
        val current = shown ?: return
        shown = null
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

    /** Card for an OTP text: the sender, the code (or the text when no code is found), and COPY and CLOSE. */
    private fun buildOtpCard(
        context: Context,
        title: String,
        body: String,
        code: String?,
        onCopy: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout {
        val pad = context.dp(OTP_PAD_DP)
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = panel(context, SURFACE, radiusDp = OTP_RADIUS_DP, strokeDp = 1f, strokeColor = DIVIDER)
            setPadding(pad, pad, pad, pad)
            contentDescription = "One-time code from $title"
            addView(senderLine(context, title), matchWrapParams())
            addView(
                codeOrText(context, code, body),
                matchWrapParams().apply { topMargin = context.dp(OTP_GAP_DP) },
            )
            addView(
                buttonRow(context, code, onCopy, onClose),
                matchWrapParams().apply { topMargin = context.dp(OTP_ROW_GAP_DP) },
            )
        }
    }

    private fun senderLine(
        context: Context,
        title: String,
    ): TextView =
        TextView(context).apply {
            text = title.uppercase()
            typeface = context.resources.getFont(R.font.space_mono_regular)
            textSize = OTP_SENDER_SP
            letterSpacing = OTP_SENDER_SPACING
            setTextColor(TEXT_DIM)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }

    /** The code in large type, or the full text in smaller type when no code is found. */
    private fun codeOrText(
        context: Context,
        code: String?,
        body: String,
    ): TextView =
        TextView(context).apply {
            setTextColor(WHITE)
            if (code != null) {
                text = code
                typeface = context.resources.getFont(R.font.space_mono_bold)
                textSize = OTP_CODE_SP
                letterSpacing = OTP_CODE_SPACING
            } else {
                text = body
                typeface = context.resources.getFont(R.font.space_mono_regular)
                textSize = OTP_BODY_SP
                maxLines = OTP_BODY_LINES
                ellipsize = TextUtils.TruncateAt.END
            }
        }

    /** A label on the left, then COPY (only when a code is found) and CLOSE on the right. */
    private fun buttonRow(
        context: Context,
        code: String?,
        onCopy: () -> Unit,
        onClose: () -> Unit,
    ): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(context).apply {
                    text = if (code != null) "ONE-TIME CODE" else ""
                    typeface = context.resources.getFont(R.font.space_mono_regular)
                    textSize = OTP_SENDER_SP
                    letterSpacing = OTP_SENDER_SPACING
                    setTextColor(TEXT_DIM)
                },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            if (code != null) {
                val copy = actionButton(context, "COPY", RED, onCopy)
                addView(copy, wrapParams().apply { marginEnd = context.dp(OTP_GAP_DP) })
            }
            addView(actionButton(context, "CLOSE", SURFACE_HIGH, onClose), wrapParams())
        }

    private fun matchWrapParams() = LinearLayout.LayoutParams(MATCH, WRAP)

    private fun wrapParams() = LinearLayout.LayoutParams(WRAP, WRAP)

    /** A button at least [OTP_TOUCH_DP] high and wide, with a rounded fill. */
    private fun actionButton(
        context: Context,
        label: String,
        fill: Int,
        onClick: () -> Unit,
    ): TextView =
        TextView(context).apply {
            text = label
            typeface = context.resources.getFont(R.font.space_mono_regular)
            textSize = OTP_BUTTON_SP
            letterSpacing = OTP_BUTTON_SPACING
            setTextColor(WHITE)
            gravity = Gravity.CENTER
            minWidth = context.dp(OTP_TOUCH_DP)
            minHeight = context.dp(OTP_TOUCH_DP)
            setPadding(context.dp(OTP_BUTTON_PAD_DP), 0, context.dp(OTP_BUTTON_PAD_DP), 0)
            background = panel(context, fill, radiusDp = OTP_BUTTON_RADIUS_DP)
            setOnClickListener { onClick() }
        }

    /** Copies the one-time code to the clipboard. The card stays up. */
    private fun copyCode(
        context: Context,
        code: String,
    ) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("One-time code", code))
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
