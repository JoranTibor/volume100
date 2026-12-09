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
import android.media.AudioManager
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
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

    // Colours: the phone's own (Material You) palette on Android 12+, so the bar matches the app
    // screen; warm amber fallback on older Android. One style for every button and slider.
    private fun sys(id: Int, fallback: Long): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getColor(id) else fallback.toInt()
    private val accent = sys(android.R.color.system_accent1_200, 0xFFFFB870)
    private val onAccent = sys(android.R.color.system_accent1_800, 0xFF4A2800)
    private val buttonFill = sys(android.R.color.system_accent2_700, 0xFF52443A)
    private val buttonText = sys(android.R.color.system_accent2_100, 0xFFF2DFD1)
    private val panelFill = (sys(android.R.color.system_neutral1_900, 0xFF1C1B1F) and 0x00FFFFFF) or 0xFF000000.toInt()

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
        setTextColor(onAccent)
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

    // Fixed grid, the same for both rows: [button 44][slider][button 44][value 56][button 44].
    private fun valueLabel() = TextView(context).apply {
        textSize = 17f
        setTextColor(0xFFFFFFFF.toInt())
        isSingleLine = true // "100%" must never wrap into "1/0/0/%"
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(dp(56), LinearLayout.LayoutParams.WRAP_CONTENT)
        setPadding(0, 0, dp(4), 0)
    }
    private fun slider() = SeekBar(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        // Own track: 6 dp thick, rounded, accent colour on a clearly visible light background.
        fun track(color: Int) = GradientDrawable().apply { cornerRadius = dp(3).toFloat(); setColor(color) }
        progressDrawable = android.graphics.drawable.LayerDrawable(
            arrayOf(track(0x59FFFFFF), android.graphics.drawable.ClipDrawable(track(accent), Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL)),
        ).apply { setId(0, android.R.id.background); setId(1, android.R.id.progress) }
        thumbTintList = android.content.res.ColorStateList.valueOf(accent)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { minHeight = dp(6); maxHeight = dp(6) }
    }
    /** Round button; every button on the bar looks the same. */
    private fun roundButton(symbol: String, size: Float, description: String) = TextView(context).apply {
        text = symbol
        textSize = size
        gravity = Gravity.CENTER
        includeFontPadding = false // keeps the symbol optically centred in the circle
        setTextColor(buttonText)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(buttonFill) }
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { setMargins(dp(4), 0, dp(4), 0) }
        contentDescription = description
    }

    private val label = valueLabel()

    private val seek = slider().apply { max = 100 }

    // Two rows: volume (- slider + % settings) and dimmer (moon slider %).
    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
        background = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            setColor(panelFill) // opaque: home-screen icons must not show through
            setStroke(dp(1), 0x26FFFFFF) // faint outline so the bar stands out on dark apps too
        }
    }
    private fun row() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val volumeRow = row()
    private val dimRow = row().apply { setPadding(0, dp(4), 0, 0) }

    private val divider = View(context).apply {
        setBackgroundColor(0x1FFFFFFF)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
            setMargins(dp(8), dp(6), dp(8), dp(2))
        }
    }

    private val dimSeek = slider()

    /** Empty space of a given width, so the dimmer row lines up with the volume row above it. */
    private fun spacer(widthDp: Int) = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), 1).apply { setMargins(dp(4), 0, dp(4), 0) }
    }
    private val dimLabel = valueLabel()

    /** Opens the full app (settings). */
    private val settingsButton = roundButton("⚙", 20f, "Settings").apply {
        setOnClickListener {
            hidePanel()
            context.startActivity(
                android.content.Intent(context, app.volume100.ui.MainActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    private var panelAdded = false

    // Invisible full-screen layer under the bar while it is open: a tap next to the bar (also on the
    // bubble) only closes the bar and does not reach the app below. It catches the touch itself, so
    // Android's rule against touches passing through overlays does not apply.
    private val scrimParams = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    )
    private val scrim = View(context).apply {
        setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) closePanel()
            true // swallow the whole tap
        }
    }
    private var scrimAdded = false
    private val hideRunnable = Runnable { hidePanel() }

    private val dimButton = roundButton("☾", 20f, "Dimmer").apply {
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            VolumeService.start(context, if (dimmer.isShowing) VolumeService.ACTION_DIM_OFF else VolumeService.ACTION_DIM_ON)
            handler.postDelayed({ styleDimButton() }, 150)
            scheduleHide()
        }
    }

    // ---------- optional extras (idea from the Windows Phone 8.1 volume panel; our own design) ----------
    // Ringer: system steps only (Android plays the ringtone itself, our fine-step effect cannot reach
    // it). Never down to 0: that would switch to silent, which needs "Do not disturb" access.
    // Media buttons: plain media key events, like the sleep timer; no extra permission.

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val ringRow = row().apply { setPadding(0, dp(4), 0, 0) }
    private val mediaRow = row().apply { gravity = Gravity.CENTER; setPadding(0, dp(6), 0, 0) }
    private val ringSeek = slider()
    private val ringLabel = valueLabel()
    private val extrasDivider = View(context).apply {
        setBackgroundColor(0x1FFFFFFF)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
            setMargins(dp(8), dp(6), dp(8), dp(2))
        }
    }

    /** 🔔 = ring, 📳 = vibrate. Tapping switches between the two (silent is left to Android). */
    private val ringerButton = roundButton("🔔", 18f, "Ringer").apply {
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val next = if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) AudioManager.RINGER_MODE_VIBRATE
                else AudioManager.RINGER_MODE_NORMAL
            runCatching { audio.ringerMode = next } // SecurityException when "Do not disturb" is in the way
            handler.postDelayed({ refreshRinger() }, 150)
            scheduleHide()
        }
    }

    private fun mediaButton(symbol: String, keyCode: Int, description: String) = roundButton(symbol, 18f, description).apply {
        layoutParams = LinearLayout.LayoutParams(dp(52), dp(44)).apply { setMargins(dp(10), 0, dp(10), 0) }
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            val t = android.os.SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0))
            scheduleHide()
        }
    }

    private fun refreshRinger() {
        val mode = audio.ringerMode
        ringerButton.text = if (mode == AudioManager.RINGER_MODE_NORMAL) "🔔" else "📳"
        ringSeek.max = audio.getStreamMaxVolume(AudioManager.STREAM_RING)
        ringSeek.progress = audio.getStreamVolume(AudioManager.STREAM_RING)
        ringSeek.isEnabled = mode == AudioManager.RINGER_MODE_NORMAL
        ringLabel.text = if (mode == AudioManager.RINGER_MODE_NORMAL) "${ringSeek.progress}/${ringSeek.max}" else "—"
    }

    /** Adds or removes the extra rows to match the setting; called each time the bar opens. */
    private fun applyExtras() {
        val want = prefs.barExtras
        val shown = ringRow.parent != null
        if (want && !shown) {
            panel.addView(extrasDivider)
            panel.addView(ringRow)
            panel.addView(mediaRow)
        } else if (!want && shown) {
            panel.removeView(extrasDivider)
            panel.removeView(ringRow)
            panel.removeView(mediaRow)
        }
        if (want) refreshRinger()
    }

    init {
        ringRow.addView(ringerButton)
        ringRow.addView(ringSeek)
        ringRow.addView(spacer(44))
        ringRow.addView(ringLabel)
        ringRow.addView(spacer(44))
        mediaRow.addView(mediaButton("⏮", KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Previous"))
        mediaRow.addView(mediaButton("⏯", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, "Play or pause"))
        mediaRow.addView(mediaButton("⏭", KeyEvent.KEYCODE_MEDIA_NEXT, "Next"))
        ringSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                s?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                runCatching { audio.setStreamVolume(AudioManager.STREAM_RING, progress.coerceAtLeast(1), 0) }
                refreshRinger()
            }
            override fun onStartTrackingTouch(s: SeekBar?) = handler.removeCallbacks(hideRunnable)
            override fun onStopTrackingTouch(s: SeekBar?) = scheduleHide()
        })

        volumeRow.addView(repeatButton("−", -1))
        volumeRow.addView(seek)
        volumeRow.addView(repeatButton("+", +1))
        volumeRow.addView(label)
        volumeRow.addView(settingsButton)
        // Same columns as the volume row: [moon][slider][  ][value][  ] under [-][slider][+][value][gear]
        dimRow.addView(dimButton)
        dimRow.addView(dimSeek)
        dimRow.addView(spacer(44))
        dimRow.addView(dimLabel)
        dimRow.addView(spacer(44))
        panel.addView(volumeRow)
        panel.addView(divider)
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
        if (scrimAdded) runCatching { wm.removeView(scrim) }
        bubbleAdded = false
        panelAdded = false
        scrimAdded = false
        panelVisible = false
    }

    private fun styleDimButton() {
        val on = dimmer.isShowing
        // Same button as the others; filled with the accent colour while the dimmer is on.
        dimButton.setTextColor(if (on) onAccent else buttonText)
        dimButton.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (on) accent else buttonFill) }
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
            applyExtras()
            dimSeek.max = dimmer.maxDimPercent
            dimSeek.progress = prefs.dimLevel.coerceAtMost(dimSeek.max)
            dimLabel.text = "${dimSeek.progress}%"
            // Scrim first, so the bar lies on top of it. The bubble stays visible; tapping it closes the bar.
            scrimAdded = runCatching { wm.addView(scrim, scrimParams) }.isSuccess
            panelAdded = runCatching { wm.addView(panel, panelParams) }.isSuccess
            panelVisible = panelAdded
        }
        scheduleHide()
    }

    /** Closes the slider bar if it is open (the bubble stays). */
    fun closePanel() {
        handler.removeCallbacks(hideRunnable)
        if (panelAdded) hidePanel()
    }

    private fun hidePanel() {
        if (panelAdded) runCatching { wm.removeView(panel) }
        if (scrimAdded) runCatching { wm.removeView(scrim) }
        panelAdded = false
        scrimAdded = false
        panelVisible = false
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
                setColor((accent and 0x00FFFFFF) or 0x99000000.toInt()) // see-through: present but out of the way
            } else {
                shape = GradientDrawable.OVAL
                setColor((accent and 0x00FFFFFF) or 0xE6000000.toInt())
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
    private fun repeatButton(text: String, delta: Int): TextView = roundButton(text, 24f, if (delta < 0) "−1%" else "+1%").apply {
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

        /** Long enough to read and set both sliders; any touch on the bar restarts it. */
        private const val HIDE_AFTER_MS = 8_000L
        private const val FIRST_REPEAT_MS = 400L
        private const val REPEAT_MS = 90L
    }
}
