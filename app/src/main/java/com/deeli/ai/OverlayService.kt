package com.deeli.ai

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

class OverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleView: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelStatusView: TextView? = null
    private var pauseBtnView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (panelView != null) {
                refreshPanelState()
                handler.postDelayed(this, 700L)
            }
        }
    }

    companion object {
        @Volatile
        var isRunning: Boolean = false

        private const val PREF_X = "overlay_x"
        private const val PREF_Y = "overlay_y"
        private const val HIGHLIGHT_DURATION_MS = 2500L

        private val mainHandler = Handler(Looper.getMainLooper())

        fun canDraw(context: Context): Boolean {
            return try {
                Settings.canDrawOverlays(context)
            } catch (_: Throwable) {
                false
            }
        }

        fun start(context: Context) {
            if (!canDraw(context)) return
            try {
                val intent = Intent(context, OverlayService::class.java)
                context.startService(intent)
            } catch (_: Throwable) {
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, OverlayService::class.java)
                context.stopService(intent)
            } catch (_: Throwable) {
            }
        }

        fun showHighlight(context: Context, rect: Rect) {
            if (!canDraw(context)) return
            if (rect.width() <= 0 || rect.height() <= 0) return
            val appCtx = context.applicationContext
            mainHandler.post {
                try {
                    val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
                    val density = appCtx.resources.displayMetrics.density
                    val pad = (6f * density).toInt()
                    val strokePx = (3f * density).toInt().coerceAtLeast(2)

                    val ringDrawable = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 12f * density
                        setColor(Color.argb(40, 34, 211, 238))
                        setStroke(strokePx, Color.parseColor("#22D3EE"))
                    }

                    val highlightView = View(appCtx).apply {
                        background = ringDrawable
                    }

                    val lp = WindowManager.LayoutParams(
                        rect.width() + pad * 2,
                        rect.height() + pad * 2,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                    ).apply {
                        gravity = Gravity.TOP or Gravity.START
                        x = (rect.left - pad).coerceAtLeast(0)
                        y = (rect.top - pad).coerceAtLeast(0)
                    }

                    wm.addView(highlightView, lp)
                    mainHandler.postDelayed({
                        try {
                            if (highlightView.isAttachedToWindow) {
                                wm.removeView(highlightView)
                            }
                        } catch (_: Throwable) {
                        }
                    }, HIGHLIGHT_DURATION_MS)
                } catch (_: Throwable) {
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!canDraw(this)) {
            stopSelf()
            return
        }

        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val dm = resources.displayMetrics
        val density = dm.density
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels
        val sizePx = (60f * density).toInt()
        val strokePx = (2f * density).toInt().coerceAtLeast(1)

        val circleDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#0A1128"))
            setStroke(strokePx, Color.parseColor("#22D3EE"))
        }

        val view = TextView(this).apply {
            text = "Deeli"
            setTextColor(Color.parseColor("#67E8F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = circleDrawable
            elevation = 8f * density
        }

        val savedX = AppPrefs.int(this, PREF_X, 16)
        val savedY = AppPrefs.int(this, PREF_Y, (screenH * 0.3f).toInt())
        val maxY = (screenH - sizePx - (40f * density).toInt()).coerceAtLeast(0)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (savedX + sizePx / 2 > screenW / 2) (screenW - sizePx).coerceAtLeast(0) else 0
            y = savedY.coerceIn(0, maxY)
        }
        bubbleParams = params

        val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var hasMoved = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            longPressTriggered = true
            stopSelf()
        }

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    hasMoved = false
                    longPressTriggered = false
                    handler.removeCallbacks(longPressRunnable)
                    handler.postDelayed(longPressRunnable, longPressTimeout)
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (!hasMoved && hypot(dx.toDouble(), dy.toDouble()) >= 12.0) {
                        hasMoved = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                    if (hasMoved && !longPressTriggered) {
                        val curW = resources.displayMetrics.widthPixels
                        val curH = resources.displayMetrics.heightPixels
                        params.x = (initialX + dx.toInt()).coerceIn(0, (curW - sizePx).coerceAtLeast(0))
                        params.y = (initialY + dy.toInt()).coerceIn(0, (curH - sizePx).coerceAtLeast(0))
                        try {
                            if (v.isAttachedToWindow) {
                                windowManager?.updateViewLayout(v, params)
                            }
                        } catch (_: IllegalArgumentException) {
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    if (!longPressTriggered) {
                        if (!hasMoved) {
                            v.performClick()
                            togglePanel()
                        } else {
                            // Snap to nearest horizontal screen edge and save position.
                            val curW = resources.displayMetrics.widthPixels
                            val curH = resources.displayMetrics.heightPixels
                            params.x = if (params.x + sizePx / 2 > curW / 2) {
                                (curW - sizePx).coerceAtLeast(0)
                            } else {
                                0
                            }
                            params.y = params.y.coerceIn(0, (curH - sizePx - (24f * density).toInt()).coerceAtLeast(0))
                            AppPrefs.putInt(this@OverlayService, PREF_X, params.x)
                            AppPrefs.putInt(this@OverlayService, PREF_Y, params.y)
                            try {
                                if (v.isAttachedToWindow) {
                                    windowManager?.updateViewLayout(v, params)
                                }
                            } catch (_: IllegalArgumentException) {
                            }
                        }
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    true
                }

                else -> false
            }
        }

        try {
            windowManager?.addView(view, params)
            bubbleView = view
        } catch (_: RuntimeException) {
            stopSelf()
        }
    }

    private fun togglePanel() {
        if (panelView != null) {
            closePanel()
        } else {
            openPanel()
        }
    }

    private fun openPanel() {
        if (panelView != null || !canDraw(this)) return
        val wm = windowManager ?: return
        val dm = resources.displayMetrics
        val density = dm.density
        val padPx = (12f * density).toInt()
        val panelWidth = (248f * density).toInt().coerceAtMost((dm.widthPixels * 0.85f).toInt())

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18f * density
            setColor(Color.parseColor("#EE0B1429"))
            setStroke((1.5f * density).toInt().coerceAtLeast(1), Color.parseColor("#6622D3EE"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(padPx, padPx, padPx, padPx)
            elevation = 12f * density
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleTv = TextView(this).apply {
            text = "Deeli Control"
            setTextColor(Color.parseColor("#22D3EE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = makeActionChip("Band", "#334155", "#E2E8F0") {
            closePanel()
        }
        headerRow.addView(titleTv)
        headerRow.addView(closeBtn)
        container.addView(headerRow)

        val statusTv = TextView(this).apply {
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            maxLines = 3
            setPadding(0, (8f * density).toInt(), 0, (10f * density).toInt())
        }
        panelStatusView = statusTv
        container.addView(statusTv)

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (6f * density).toInt()
            }
        }
        val micBtn = makeActionChip("Mic", "#0E7490", "#FFFFFF", weight = 1f) {
            closePanel()
            openMainApp(startListening = true)
        }
        val stopBtn = makeActionChip("Stop", "#9F1239", "#FFFFFF", weight = 1f) {
            AgentControl.requestStop()
            panelStatusView?.text = "Stop bheja gaya."
        }
        val gap1 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams((6f * density).toInt(), 1)
        }
        row1.addView(micBtn)
        row1.addView(gap1)
        row1.addView(stopBtn)
        container.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val pauseBtn = makeActionChip("Pause", "#4338CA", "#FFFFFF", weight = 1f) {
            if (AgentControl.paused) {
                AgentControl.resume()
            } else {
                AgentControl.pause()
            }
            refreshPanelState()
        }
        pauseBtnView = pauseBtn
        val openBtn = makeActionChip("Open app", "#1E293B", "#67E8F9", weight = 1f) {
            closePanel()
            openMainApp(startListening = false)
        }
        val gap2 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams((6f * density).toInt(), 1)
        }
        row2.addView(pauseBtn)
        row2.addView(gap2)
        row2.addView(openBtn)
        container.addView(row2)

        val bp = bubbleParams
        val startX = ((dm.widthPixels - panelWidth) / 2).coerceAtLeast(8)
        val startY = ((bp?.y ?: 240) + (68f * density).toInt()).coerceIn(24, (dm.heightPixels - (220f * density).toInt()).coerceAtLeast(24))

        val lp = WindowManager.LayoutParams(
            panelWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
        }

        // Make panel draggable from its header.
        var pInitX = 0
        var pInitY = 0
        var tInitX = 0f
        var tInitY = 0f
        headerRow.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pInitX = lp.x
                    pInitY = lp.y
                    tInitX = event.rawX
                    tInitY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - tInitX
                    val dy = event.rawY - tInitY
                    lp.x = (pInitX + dx.toInt()).coerceIn(0, (dm.widthPixels - panelWidth).coerceAtLeast(0))
                    lp.y = (pInitY + dy.toInt()).coerceIn(0, (dm.heightPixels - (120f * density).toInt()).coerceAtLeast(0))
                    try {
                        if (container.isAttachedToWindow) {
                            wm.updateViewLayout(container, lp)
                        }
                    } catch (_: IllegalArgumentException) {
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(container, lp)
            panelView = container
            panelParams = lp
            refreshPanelState()
            handler.removeCallbacks(pollRunnable)
            handler.postDelayed(pollRunnable, 700L)
        } catch (_: RuntimeException) {
            panelView = null
            panelParams = null
            panelStatusView = null
            pauseBtnView = null
        }
    }

    private fun refreshPanelState() {
        val latest = AgentControl.latestLine()
        val status = when {
            latest.isNotBlank() -> latest
            AgentControl.paused -> "Agent paused hai."
            AgentControl.running -> "Agent kaam kar raha hai..."
            else -> "Ready — koi agent kaam nahi chal raha."
        }
        panelStatusView?.text = status
        pauseBtnView?.text = if (AgentControl.paused) "Resume" else "Pause"
    }

    private fun makeActionChip(
        label: String,
        bgHex: String,
        textHex: String,
        weight: Float = 0f,
        onClick: () -> Unit
    ): TextView {
        val density = resources.displayMetrics.density
        val shape = GradientDrawable().apply {
            cornerRadius = 10f * density
            setColor(Color.parseColor(bgHex))
        }
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor(textHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = shape
            val hPad = (10f * density).toInt()
            val vPad = (7f * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            layoutParams = if (weight > 0f) {
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
            } else {
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            setOnClickListener { onClick() }
        }
    }

    private fun openMainApp(startListening: Boolean) {
        val launchIntent = Intent(this@OverlayService, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (startListening) putExtra("start_listening", true)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Throwable) {
            Toast.makeText(
                this@OverlayService,
                "App kholne mein masla aya.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun closePanel() {
        handler.removeCallbacks(pollRunnable)
        panelView?.let { pv ->
            try {
                if (pv.isAttachedToWindow) {
                    windowManager?.removeView(pv)
                }
            } catch (_: IllegalArgumentException) {
            }
        }
        panelView = null
        panelParams = null
        panelStatusView = null
        pauseBtnView = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!canDraw(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        closePanel()
        bubbleView?.let { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager?.removeView(view)
                }
            } catch (_: IllegalArgumentException) {
            }
        }
        bubbleView = null
        bubbleParams = null
        windowManager = null
        isRunning = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
