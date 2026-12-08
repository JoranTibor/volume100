// SPDX-License-Identifier: GPL-3.0-or-later
//
// Overlay window setup (TYPE_APPLICATION_OVERLAY, not focusable, SeekBar with haptic ticks,
// auto-hide timer) adapted from 32steps by nulldio (MIT), https://github.com/nulldio/32steps,
// VolumeOverlay.kt. Copyright (c) 2026 32steps. Floating bubble for broken buttons is an idea
// from DhwaniControl (Apache-2.0) and granular-volume (GPL-3.0). See NOTICE.md.

package app.volume100.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import app.volume100.audio.VolumeEngine
import app.volume100.settings.Prefs
import kotlin.math.abs

/**
 * A small round button showing the percentage, floating above other apps. Drag it anywhere;
 * tap it to open a slider with -1% / +1% (hold to repeat). The slider closes after a few seconds.
 *
 * @param showBubble false = only the slider (opened from the tile or notification), removed when it closes
 */
@SuppressLint("ClickableViewAccessibility", "SetTextI18n")
class FloatingControl(
    private val context: Context,
    private val engine: VolumeEngine,
    private val prefs: Prefs,
    var showBubble: Boolean,
    private val onClosed: () -> Unit,
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.bubbleX
        y = prefs.bubbleY
    }

    private val bubble = TextView(context).apply {
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(0xFFFFFFFF.toInt())
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xE01B5E20.toInt()) }
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(56))
        contentDescription = "Volume"
    }

    private val label = TextView(context).apply {
        textSize = 18f
        setTextColor(0xFFFFFFFF.toInt())
        minWidth = dp(52)
        gravity = Gravity.CENTER
    }

    private val seek = SeekBar(context).apply {
        max = 100
        layoutParams = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.WRAP_CONTENT)
    }

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
        background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(0xE0202020.toInt()) }
        visibility = View.GONE
    }

    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private var added = false
    private val hideRunnable = Runnable { hidePanel() }

    init {
        panel.addView(repeatButton("−", -1))
        panel.addView(seek)
        panel.addView(repeatButton("+", +1))
        panel.addView(label)
        root.addView(bubble)
        root.addView(panel)

        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                s?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                engine.setPercent(progress)
            }
            override fun onStartTrackingTouch(s: SeekBar?) = handler.removeCallbacks(hideRunnable)
            override fun onStopTrackingTouch(s: SeekBar?) = scheduleHide()
        })
        setupBubbleDrag()
    }

    fun add() {
        if (added) return
        bubble.visibility = if (showBubble) View.VISIBLE else View.GONE
        if (!showBubble) {
            // Slider only: put it near the top, centred.
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.x = 0
            params.y = dp(64)
        }
        try {
            wm.addView(root, params)
            added = true
        } catch (_: RuntimeException) {
            // No overlay permission (anymore): nothing to show.
        }
    }

    fun remove() {
        handler.removeCallbacksAndMessages(null)
        if (added) runCatching { wm.removeView(root) }
        added = false
    }

    fun update(percent: Int) {
        bubble.text = "$percent%"
        label.text = "$percent%"
        seek.progress = percent
    }

    fun showPanel() {
        panel.visibility = View.VISIBLE
        relayout()
        scheduleHide()
    }

    private fun hidePanel() {
        panel.visibility = View.GONE
        if (!showBubble) onClosed() else relayout()
    }

    private fun scheduleHide() {
        handler.removeCallbacks(hideRunnable)
        handler.postDelayed(hideRunnable, HIDE_AFTER_MS)
    }

    private fun relayout() {
        if (added) runCatching { wm.updateViewLayout(root, params) }
    }

    /** A button that steps once on tap and keeps stepping while held (for broken hardware buttons). */
    private fun repeatButton(text: String, delta: Int): Button = Button(context).apply {
        this.text = text
        textSize = 20f
        minWidth = dp(48)
        minimumWidth = dp(48)
        val repeat = object : Runnable {
            override fun run() {
                engine.step(delta)
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                handler.postDelayed(this, REPEAT_MS)
            }
        }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    handler.removeCallbacks(hideRunnable)
                    engine.step(delta)
                    v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    handler.postDelayed(repeat, FIRST_REPEAT_MS)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(repeat)
                    scheduleHide()
                }
            }
            true
        }
    }

    private fun setupBubbleDrag() {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x; startY = params.y
                    touchX = e.rawX; touchY = e.rawY
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - touchX
                    val dy = e.rawY - touchY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        relayout()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        prefs.bubbleX = params.x
                        prefs.bubbleY = params.y
                    } else if (panel.visibility == View.VISIBLE) {
                        hidePanel()
                    } else {
                        showPanel()
                    }
                }
            }
            true
        }
    }

    private companion object {
        const val HIDE_AFTER_MS = 5_000L
        const val FIRST_REPEAT_MS = 400L
        const val REPEAT_MS = 90L
    }
}
