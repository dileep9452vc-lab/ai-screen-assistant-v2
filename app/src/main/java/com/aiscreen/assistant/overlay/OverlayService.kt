package com.aiscreen.assistant.overlay

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.aiscreen.assistant.capture.FrameBus

class OverlayService : Service() {
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var dotView: View? = null
    private var titleView: TextView? = null
    private var hideButton: TextView? = null
    private var answerRow: LinearLayout? = null
    private var answerBadge: TextView? = null
    private var metaText: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                removeOverlay()
                FrameBus.setOverlayVisible(false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW -> {
                if (!Settings.canDrawOverlays(this)) {
                    FrameBus.setOverlayVisible(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayAttached()
                FrameBus.setOverlayVisible(true)
            }
            ACTION_UPDATE -> {
                if (!FrameBus.isOverlayVisible) return START_NOT_STICKY
                if (!Settings.canDrawOverlays(this)) {
                    FrameBus.setOverlayVisible(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayAttached()
                val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_READY
                val answer = intent.getStringExtra(EXTRA_ANSWER).orEmpty()
                val confidence = intent.getIntExtra(EXTRA_CONFIDENCE, 0)
                val answerText = intent.getStringExtra(EXTRA_ANSWER_TEXT).orEmpty()
                val hasQuestion = intent.getBooleanExtra(EXTRA_HAS_QUESTION, false)
                val autoExpand = intent.getBooleanExtra(EXTRA_AUTO_EXPAND, true)

                applyStatus(mode, answer, confidence, answerText, hasQuestion, autoExpand)
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    FrameBus.setOverlayVisible(false)
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayAttached()
                FrameBus.setOverlayVisible(true)
            }
        }
        return START_NOT_STICKY
    }

    private fun applyStatus(
        mode: String,
        answer: String,
        confidence: Int,
        answerText: String,
        hasQuestion: Boolean,
        autoExpand: Boolean
    ) {
        val dotColor = when (mode) {
            MODE_ANALYZING -> Color.rgb(245, 158, 11)
            MODE_ANSWERED -> Color.rgb(56, 189, 248)
            MODE_ERROR -> Color.rgb(239, 68, 68)
            else -> Color.rgb(34, 197, 94)
        }
        dotView?.background = circleDrawable(dotColor)

        titleView?.text = when (mode) {
            MODE_ANALYZING -> "Scanning…"
            MODE_ERROR -> "Error"
            MODE_ANSWERED -> if (hasQuestion) "AI · $answer" else "AI Ready"
            else -> "AI Active"
        }

        if (hasQuestion && mode == MODE_ANSWERED) {
            answerBadge?.text = answer.ifBlank { "—" }
            val snippet = if (answerText.length > 26) answerText.take(26) + "…" else answerText
            metaText?.text = if (snippet.isNotBlank()) "$confidence% · $snippet" else "Confidence $confidence%"
            if (autoExpand) isExpanded = true
        } else if (mode == MODE_ERROR) {
            answerBadge?.text = "!"
            metaText?.text = answerText.ifBlank { "Check API key" }
            isExpanded = true
        } else if (mode == MODE_READY && autoExpand) {
            isExpanded = false
        }

        applyExpandState()
    }

    private fun ensureOverlayAttached() {
        if (rootView != null) return
        buildOverlay()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun circleDrawable(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun buildOverlay() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.argb(232, 11, 15, 23))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(115, 56, 189, 248))
            }
            elevation = dp(8).toFloat()
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        dotView = View(this).apply {
            background = circleDrawable(Color.rgb(34, 197, 94))
            layoutParams = LinearLayout.LayoutParams(dp(8), dp(8)).apply {
                marginEnd = dp(7)
            }
        }

        titleView = TextView(this).apply {
            text = "AI Active"
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(Color.rgb(232, 238, 247))
            maxLines = 1
        }

        hideButton = TextView(this).apply {
            text = "✕"
            textSize = 12f
            setTextColor(Color.rgb(148, 163, 184))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(2), dp(4), dp(2))
            contentDescription = "Hide floating overlay"
            setOnClickListener {
                // Only hide the floating window; background capture keeps running
                removeOverlay()
                FrameBus.requestOverlayVisibility(false)
                stopSelf()
            }
        }

        headerRow.addView(dotView)
        headerRow.addView(titleView)
        headerRow.addView(hideButton)

        answerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(2))
            visibility = View.GONE
        }

        answerBadge = TextView(this).apply {
            text = "—"
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(Color.rgb(7, 16, 25))
            gravity = Gravity.CENTER
            minimumWidth = dp(32)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.rgb(56, 189, 248))
                cornerRadius = dp(10).toFloat()
            }
        }

        metaText = TextView(this).apply {
            text = "Ready"
            textSize = 11.5f
            setTextColor(Color.rgb(186, 198, 214))
            setPadding(dp(9), 0, dp(2), 0)
            maxLines = 2
        }

        answerRow?.addView(answerBadge)
        answerRow?.addView(metaText)

        container.addView(headerRow)
        container.addView(answerRow)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = dp(140)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        container.setOnTouchListener { view, event ->
            val lp = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y
                    touchX = event.rawX; touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                    val maxW = (resources.displayMetrics.widthPixels - view.width).coerceAtLeast(0)
                    val maxH = (resources.displayMetrics.heightPixels - view.height).coerceAtLeast(0)
                    lp.x = (startX + dx).coerceIn(0, maxW)
                    lp.y = (startY + dy).coerceIn(0, maxH)
                    runCatching { windowManager?.updateViewLayout(container, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        isExpanded = !isExpanded
                        applyExpandState()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(container, params)
            rootView = container
        }.onFailure {
            rootView = null
            FrameBus.setOverlayVisible(false)
            stopSelf()
        }
    }

    private fun applyExpandState() {
        answerRow?.visibility = if (isExpanded) View.VISIBLE else View.GONE
    }

    private fun removeOverlay() {
        rootView?.let { view ->
            runCatching { windowManager?.removeView(view) }
        }
        rootView = null
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SHOW = "com.aiscreen.assistant.overlay.SHOW"
        const val ACTION_UPDATE = "com.aiscreen.assistant.overlay.UPDATE"
        const val ACTION_HIDE = "com.aiscreen.assistant.overlay.HIDE"

        const val EXTRA_MODE = "mode"
        const val EXTRA_ANSWER = "answer"
        const val EXTRA_ANSWER_TEXT = "answer_text"
        const val EXTRA_CONFIDENCE = "confidence"
        const val EXTRA_HAS_QUESTION = "has_question"
        const val EXTRA_AUTO_EXPAND = "auto_expand"

        const val MODE_READY = "ready"
        const val MODE_ANALYZING = "analyzing"
        const val MODE_ANSWERED = "answered"
        const val MODE_ERROR = "error"
    }
}