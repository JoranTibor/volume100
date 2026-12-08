// SPDX-License-Identifier: GPL-3.0-or-later
//
// Overlay window setup (TYPE_APPLICATION_OVERLAY, not focusable, SeekBar with haptic ticks,
// auto-hide timer) adapted from 32steps by nulldio (MIT), https://github.com/nulldio/32steps,
// VolumeOverlay.kt. Copyright (c) 2026 32steps. Floating bubble for broken buttons is an idea
// from DhwaniControl (Apache-2.0) and granular-volume (GPL-3.0); docking to the screen edge is
// modelled on how game overlays (such as Moto Actions' gaming tools) tuck away. See NOTICE.md.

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
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import app.volume100.Volume100App
import app.volume100.audio.VolumeEngine
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import kotlin.math.abs

/**
 * Two small overlay windows above other apps:
 * - the **bubble**: a round button with the percentage. Drag it anywhere. Swipe or drag it to the
 *   left or right edge and it tucks away into a thin handle; tap or pull the handle to bring it back.
 * - the **panel**: [-] slider [+] with the percentage, shown near the top when you tap the bubble or
 *   the handle. Hold - or + to keep stepping. It closes by itself after a few seconds.
 *   Below it the dimmer row: the moon button turns the dimmer on and off, the slider sets how dark.
 *   The gear opens the full app.
 *
 * @param showBubble false = panel only (opened from the tile, notification or hardware keys)
 */
@SuppressLint("ClickableViewAccessibility", "SetTextI18n")
class FloatingControl(
    private val context: Context,
    private val engine: VolumeEngine,
    private val prefs: Prefs,
    val showBubble: Boolean,
    private val onClosed: () -> Unit,
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()
    private val screenW get() = context.resources.displayMetrics.widthPixels
    private val dimmer = (context.applicationContext as Volume100App).dimmer

    // No FLAG_SECURE: tested on Android 16, it does not leave our windows out of screenshots but
    // paints them black (and a secure dimmer turns the whole screenshot black).

    private val bubbleSize = dp(56)
    private val handleW = dp(14)
    private val handleH = dp(72)

    private fun overlayParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    )

    // ---------- bubble / handle ----------

    private val bubbleParams = overlayParams().apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.bubbleX
        y = prefs.bubbleY
    }

    private val bubble = TextView(context).apply {
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(0xFFFFFFFF.toInt())
        contentDescription = "Volume"
    }

    private var dockSide = prefs.dockSide // 0 = free, -1 = left edge, 1 = right edge
    private var bubbleAdded = false

    // ---------- panel ----------

    // Fixed width (most of the screen) so the slider, buttons and percentage always fit on one line.
    private val panelParams = overlayParams().apply {
        width = (context.resources.displayMetrics.widthPixels * 0.9f).toInt()
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = dp(56)
    }

    private val label = TextView(context).apply {
        textSize = 18f
        setTextColor(0xFFFFFFFF.toInt())
        isSingleLine = true // "100%" must never wrap into "1/0/0/%"
        minWidth = dp(60)
        gravity = Gravity.CENTER
        setPadding(dp(4), 0, dp(8), 0)
    }

    private val seek = SeekBar(context).apply {
        max = 100
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    // Two rows: volume (- slider + % settings) and dimmer (moon slider %).
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
        background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(0xF5202020.toInt()) }
    }
    private fun row() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val volumeRow = row()
    private val dimRow = row().apply { setPadding(0, dp(6), 0, 0) }

    private val dimSeek = SeekBar(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }
    private val dimLabel = TextView(context).apply {
        textSize = 15f
        setTextColor(0xFFFFFFFF.toInt())
        isSingleLine = true
        minWidth = dp(60)
        gravity = Gravity.CENTER
        setPadding(dp(4), 0, dp(8), 0)
    }

    /** Opens the full app (settings). */
    private val settingsButton = TextView(context).apply {
        text = "⚙"
        textSize = 20f
        gravity = Gravity.CENTER
        includeFontPadding = false
        setTextColor(0xFFFFFFFF.toInt())
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { setMargins(dp(2), 0, dp(2), 0) }
        contentDescription = "Settings"
        setOnClickListener {
            hidePanel()
            context.startActivity(
                android.content.Intent(context, app.volume100.ui.MainActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    private var panelAdded = false
    private val hideRunnable = Runnable { hidePanel() }

    private val dimButton = TextView(context).apply {
        text = "☾"
        textSize = 20f
        gravity = Gravity.CENTER
        includeFontPadding = false
        layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply { setMargins(dp(2), 0, dp(2), 0) }
        contentDescription = "Dimmer"
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            VolumeService.start(context, if (dimmer.isShowing) VolumeService.ACTION_DIM_OFF else VolumeService.ACTION_DIM_ON)
            handler.postDelayed({ styleDimButton() }, 150)
            scheduleHide()
        }
    }

    init {
        volumeRow.addView(repeatButton("−", -1))
        volumeRow.addView(seek)
        volumeRow.addView(repeatButton("+", +1))
        volumeRow.addView(label)
        volumeRow.addView(settingsButton)
        dimRow.addView(dimButton)
        dimRow.addView(dimSeek)
        dimRow.addView(dimLabel)
        panel.addView(volumeRow)
        panel.addView(dimRow)
        dimSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                prefs.dimLevel = progress
                dimLabel.text = "$progress%"
                // Moving the dimmer slider while the dimmer is off switches it on.
                if (dimmer.isShowing) dimmer.refresh()
                else { VolumeService.start(context, VolumeService.ACTION_DIM_ON); handler.postDelayed({ styleDimButton() }, 150) }
            }
            override fun onStartTrackingTouch(s: SeekBar?) = handler.removeCallbacks(hideRunnable)
            override fun onStopTrackingTouch(s: SeekBar?) = scheduleHide()
        })
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                s?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                engine.setPercent(progress)
            }
            override fun onStartTrackingTouch(s: SeekBar?) = handler.removeCallbacks(hideRunnable)
            override fun onStopTrackingTouch(s: SeekBar?) = scheduleHide()
        })
        setupBubbleTouch()
    }

    fun add() {
        if (!showBubble || bubbleAdded) return
        styleBubble()
        bubbleAdded = runCatching { wm.addView(bubble, bubbleParams) }.isSuccess
    }

    fun remove() {
        handler.removeCallbacksAndMessages(null)
        if (bubbleAdded) runCatching { wm.removeView(bubble) }
        if (panelAdded) runCatching { wm.removeView(panel) }
        bubbleAdded = false
        panelAdded = false
        panelVisible = false
    }

    private fun styleDimButton() {
        val on = dimmer.isShowing
        dimButton.setTextColor(if (on) 0xFF202020.toInt() else 0xFFFFFFFF.toInt())
        dimButton.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (on) setColor(0xFFFFB74D.toInt()) else { setColor(0x00000000); setStroke(dp(1), 0x80FFFFFF.toInt()) }
        }
    }

    fun update(percent: Int) {
        bubble.text = if (dockSide == 0) "$percent%" else ""
        label.text = "$percent%"
        seek.progress = percent
    }

    fun showPanel() {
        if (!panelAdded) {
            // Always near the top, like Android's own volume popup, so it does not cover the bubble.
            styleDimButton()
            dimSeek.max = dimmer.maxDimPercent
            dimSeek.progress = prefs.dimLevel.coerceAtMost(dimSeek.max)
            dimLabel.text = "${dimSeek.progress}%"
            panelAdded = runCatching { wm.addView(panel, panelParams) }.isSuccess
            panelVisible = panelAdded
            // The bubble would show the same number twice; hide it while the panel is open.
            if (panelAdded && bubbleAdded) bubble.visibility = View.INVISIBLE
        }
        scheduleHide()
    }

    private fun hidePanel() {
        if (panelAdded) runCatching { wm.removeView(panel) }
        panelAdded = false
        panelVisible = false
        bubble.visibility = View.VISIBLE
        if (!showBubble) onClosed()
    }

    private fun togglePanel() = if (panelAdded) hidePanel() else showPanel()

    private fun scheduleHide() {
        handler.removeCallbacks(hideRunnable)
        handler.postDelayed(hideRunnable, HIDE_AFTER_MS)
    }

    // ---------- docking ----------

    private fun styleBubble() {
        val docked = dockSide != 0
        bubble.background = GradientDrawable().apply {
            if (docked) {
                cornerRadius = dp(7).toFloat()
                setColor(0x991B5E20.toInt()) // see-through: present but out of the way
            } else {
                shape = GradientDrawable.OVAL
                setColor(0xE01B5E20.toInt())
            }
        }
        bubble.width = if (docked) handleW else bubbleSize
        bubble.height = if (docked) handleH else bubbleSize
        bubble.text = if (docked) "" else label.text
        when (dockSide) {
            -1 -> bubbleParams.x = 0
            1 -> bubbleParams.x = screenW - handleW
        }
        relayoutBubble()
    }

    private fun dock(side: Int) {
        dockSide = side
        prefs.dockSide = side
        hidePanel()
        styleBubble()
        bubble.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        savePosition()
    }

    private fun undock() {
        val side = dockSide
        dockSide = 0
        prefs.dockSide = 0
        bubbleParams.x = if (side < 0) dp(8) else screenW - bubbleSize - dp(8)
        styleBubble()
        update(engine.percent)
        savePosition()
    }

    private fun relayoutBubble() {
        if (bubbleAdded) runCatching { wm.updateViewLayout(bubble, bubbleParams) }
    }

    private fun savePosition() {
        prefs.bubbleX = bubbleParams.x
        prefs.bubbleY = bubbleParams.y
    }

    private fun setupBubbleTouch() {
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var tracker: VelocityTracker? = null
        bubble.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = bubbleParams.x; startY = bubbleParams.y
                    touchX = e.rawX; touchY = e.rawY
                    moved = false
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    val dx = e.rawX - touchX
                    val dy = e.rawY - touchY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    if (moved) {
                        if (dockSide != 0) {
                            // Pulling a handle away from its edge brings the bubble back.
                            if (dx * dockSide < -dp(24)) undock()
                            bubbleParams.y = startY + dy.toInt()
                        } else {
                            bubbleParams.x = startX + dx.toInt()
                            bubbleParams.y = startY + dy.toInt()
                        }
                        relayoutBubble()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tracker?.addMovement(e)
                    tracker?.computeCurrentVelocity(1000)
                    val vx = tracker?.xVelocity ?: 0f
                    tracker?.recycle()
                    tracker = null
                    when {
                        !moved && dockSide != 0 -> { undock(); showPanel() }
                        !moved -> togglePanel()
                        dockSide == 0 && shouldDock(vx) != 0 -> dock(shouldDock(vx))
                        else -> savePosition()
                    }
                }
            }
            true
        }
    }

    /** Dock when thrown towards an edge, or dropped close to one. Returns -1, 1 or 0. */
    private fun shouldDock(vx: Float): Int {
        val fling = dp(1200)
        val near = dp(28)
        return when {
            vx < -fling || bubbleParams.x < near -> -1
            vx > fling || bubbleParams.x > screenW - bubbleSize - near -> 1
            else -> 0
        }
    }

    /** A round button that steps once on tap and keeps stepping while held (for broken hardware buttons). */
    private fun repeatButton(text: String, delta: Int): TextView = TextView(context).apply {
        this.text = text
        textSize = 24f
        gravity = Gravity.CENTER
        includeFontPadding = false // keeps the symbol optically centred in the circle
        setTextColor(0xFF202020.toInt())
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFE0E0E0.toInt()) }
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(dp(4), 0, dp(4), 0) }
        contentDescription = if (delta < 0) "−1%" else "+1%"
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

    companion object {
        /** True while the slider panel is on screen (the app icon then opens the settings). */
        @Volatile var panelVisible = false
            private set

        private const val HIDE_AFTER_MS = 5_000L
        private const val FIRST_REPEAT_MS = 400L
        private const val REPEAT_MS = 90L
    }
}
