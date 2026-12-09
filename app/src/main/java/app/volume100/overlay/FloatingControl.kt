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
import app.volume100.core.HoldRepeat
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import app.volume100.settings.StepHaptics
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
    // The edge handle looks 14 dp thin; with "large touch targets" its touch area is 48 dp wide.
    private val handleLook = dp(14)
    private val handleW = if (prefs.largeTargets) dp(48) else handleLook
    private val handleH = dp(72)
    /** Round buttons on the bar: 48 dp (Android's minimum touch target) or the older 44 dp. */
    private val btn = if (prefs.largeTargets) 48 else 44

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
        contentDescription = context.getString(app.volume100.R.string.a11y_volume)
    }

    private var dockSide = prefs.dockSide // 0 = free, -1 = left edge, 1 = right edge
    private var bubbleAdded = false

    // ---------- panel ----------

    // Fixed width (most of the screen) so the slider, buttons and percentage always fit on one line.
    private val panelParams = overlayParams().apply {
        width = panelWidth()
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = dp(56)
    }

    // Fixed grid, the same for both rows: [button][slider][button][value 56][button] (buttons 48 or 44 dp).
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
        layoutParams = LinearLayout.LayoutParams(dp(btn), dp(btn)).apply { setMargins(dp(4), 0, dp(4), 0) }
        contentDescription = description
    }

    private val label = valueLabel().apply {
        if (prefs.tapToMute) {
            isClickable = true
            setOnClickListener { toggleMute() }
            contentDescription = context.getString(app.volume100.R.string.a11y_mute)
        }
    }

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
    private val settingsButton = roundButton("⚙", 20f, context.getString(app.volume100.R.string.a11y_settings)).apply {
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
            if (e.actionMasked == MotionEvent.ACTION_DOWN) {
                // A second tap on the Volume100 app icon (the bar was opened from it) opens the full
                // app, as the icon promises; anywhere else the tap only closes the bar.
                val onIcon = iconBounds?.let { r ->
                    android.graphics.Rect(r).apply { inset(-dp(8), -dp(8)) }.contains(e.rawX.toInt(), e.rawY.toInt())
                } == true
                closePanel()
                removeScrim() // never stays behind
                if (onIcon) openApp()
            }
            true // swallow the whole tap
        }
    }

    /** Screen position of the app icon the bar was opened from (from the launcher), or null. */
    private var iconBounds: android.graphics.Rect? = null

    private fun openApp() {
        context.startActivity(
            android.content.Intent(context, app.volume100.ui.MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
    private var scrimAdded = false
    private val hideRunnable = Runnable { hidePanel() }

    private val dimButton = roundButton("☾", 20f, context.getString(app.volume100.R.string.dim_title)).apply {
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            VolumeService.start(context, if (dimmer.isShowing) VolumeService.ACTION_DIM_OFF else VolumeService.ACTION_DIM_ON)
            handler.postDelayed({ styleDimButton() }, 150)
            scheduleHide()
        }
    }

    // ---------- upright bar next to the volume buttons (option) ----------

    // Like Android's own volume popup: [value] [+] [slider] [−] [⋯ full bar], at the right or left edge.
    private val sideLabel = valueLabel().apply {
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, dp(2))
        layoutParams = LinearLayout.LayoutParams(dp(56), LinearLayout.LayoutParams.WRAP_CONTENT)
        if (prefs.tapToMute) {
            isClickable = true
            setOnClickListener { toggleMute() }
            contentDescription = context.getString(app.volume100.R.string.a11y_mute)
        }
    }
    private val sideSlider = VerticalSlider(context, accent).apply {
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(SIDE_SLIDER_DP)).apply { setMargins(0, dp(4), 0, dp(4)) }
        contentDescription = context.getString(app.volume100.R.string.a11y_volume)
        onChange = { v -> engine.setPercent(v); StepHaptics.step(this, prefs, v) }
        onTouchStart = { handler.removeCallbacks(hideRunnable) }
        onTouchEnd = { scheduleHide() }
        // Near the screen edge the Back gesture starts; keep the slider for ourselves (Android 10+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
                v.systemGestureExclusionRects = listOf(android.graphics.Rect(0, 0, r - l, b - t))
            }
        }
    }
    private val sidePanel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(dp(4), dp(10), dp(4), dp(8))
        background = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            setColor(panelFill)
            setStroke(dp(1), 0x26FFFFFF)
        }
    }
    private val sideParams = overlayParams()
    /** The bar that is on screen now: [panel] or [sidePanel]. */
    private var shown: View = panel

    init {
        fun vertical(v: View) = v.apply {
            (layoutParams as LinearLayout.LayoutParams).setMargins(dp(4), dp(3), dp(4), dp(3))
        }
        sidePanel.addView(sideLabel)
        sidePanel.addView(vertical(repeatButton("+", +1)))
        sidePanel.addView(sideSlider)
        sidePanel.addView(vertical(repeatButton("−", -1)))
        sidePanel.addView(
            vertical(roundButton("⋯", 20f, context.getString(app.volume100.R.string.a11y_full_bar)).apply {
                setOnClickListener { switchToFullBar() }
            }),
        )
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
        layoutParams = LinearLayout.LayoutParams(dp(btn + 8), dp(btn)).apply { setMargins(dp(10), 0, dp(10), 0) }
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

    /** Adds or removes the extra rows to match the setting; called each time the full bar opens. */
    private fun applyExtras() {
        val want = prefs.barExtras
        val present = ringRow.parent != null
        if (want && !present) {
            panel.addView(extrasDivider)
            panel.addView(ringRow)
            panel.addView(mediaRow)
        } else if (!want && present) {
            panel.removeView(extrasDivider)
            panel.removeView(ringRow)
            panel.removeView(mediaRow)
        }
        if (want) refreshRinger()
    }

    init {
        ringRow.addView(ringerButton)
        ringRow.addView(ringSeek)
        ringRow.addView(spacer(btn))
        ringRow.addView(ringLabel)
        ringRow.addView(spacer(btn))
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
    }

    init {
        volumeRow.addView(repeatButton("−", -1))
        volumeRow.addView(seek)
        volumeRow.addView(repeatButton("+", +1))
        volumeRow.addView(label)
        volumeRow.addView(settingsButton)
        // Same columns as the volume row: [moon][slider][  ][value][  ] under [-][slider][+][value][gear]
        dimRow.addView(dimButton)
        dimRow.addView(dimSeek)
        dimRow.addView(spacer(btn))
        dimRow.addView(dimLabel)
        dimRow.addView(spacer(btn))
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
                engine.setPercent(progress)
                s?.let { StepHaptics.step(it, prefs, progress) }
            }
            override fun onStartTrackingTouch(s: SeekBar?) = handler.removeCallbacks(hideRunnable)
            override fun onStopTrackingTouch(s: SeekBar?) = scheduleHide()
        })
        setupBubbleTouch()
        setupBubbleActions()
    }

    /**
     * Dragging must never be the only way (WCAG 2.5.7, Android accessibility): TalkBack users get
     * these actions in the actions menu of the bubble instead.
     */
    private fun setupBubbleActions() {
        fun action(res: Int, run: () -> Unit) {
            androidx.core.view.ViewCompat.addAccessibilityAction(bubble, context.getString(res)) { _, _ -> run(); true }
        }
        action(app.volume100.R.string.a11y_open_bar) { showPanel() }
        action(app.volume100.R.string.a11y_to_edge) {
            if (dockSide == 0) dock(if (bubbleParams.x + bubbleSize / 2 < screenW / 2) -1 else 1)
        }
        action(app.volume100.R.string.a11y_from_edge) { if (dockSide != 0) undock() }
        action(app.volume100.R.string.a11y_remove_bubble_action) { dismissBubble() }
    }

    fun add() {
        if (!showBubble || bubbleAdded) return
        styleBubble()
        bubbleAdded = runCatching { wm.addView(bubble, bubbleParams) }.isSuccess
    }

    fun remove() {
        handler.removeCallbacksAndMessages(null)
        if (bubbleAdded) runCatching { wm.removeView(bubble) }
        if (panelAdded) runCatching { wm.removeView(shown) }
        removeScrim()
        hideTrash()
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
        if (percent > 0 && prefs.mutedFrom >= 0) prefs.mutedFrom = -1 // volume changed another way
        val muted = percent == 0 && prefs.mutedFrom > 0
        bubble.text = if (dockSide == 0) "$percent%" else ""
        label.text = if (muted) "🔇" else "$percent%"
        seek.progress = percent
        sideLabel.text = label.text
        sideSlider.value = percent
    }

    /** Tap on the percentage: mute; tap again: back to where it was (like Android's own panel). */
    private fun toggleMute() {
        val back = prefs.mutedFrom
        if (engine.percent == 0 && back > 0) {
            prefs.mutedFrom = -1
            engine.setPercent(back)
        } else if (engine.percent > 0) {
            prefs.mutedFrom = engine.percent
            engine.setPercent(0)
        }
        label.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        update(engine.percent)
        scheduleHide()
    }

    /** 90% of the screen width, at most 560 dp (landscape, tablets). Measured again each time. */
    private fun panelWidth() = minOf((context.resources.displayMetrics.widthPixels * 0.9f).toInt(), dp(560))

    private val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)

    /** Where the bar goes: top (like Android's own popup), bottom, or right next to the bubble. */
    private fun placePanel() {
        val dm = context.resources.displayMetrics
        when {
            prefs.barPosition == Prefs.BAR_BOTTOM -> {
                // Above the gesture bar and the ✕ drop target.
                panelParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                panelParams.y = dp(96)
            }
            prefs.barPosition == Prefs.BAR_NEAR_BUBBLE && showBubble && bubbleAdded -> {
                panel.measure(
                    View.MeasureSpec.makeMeasureSpec(panelParams.width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                val h = panel.measuredHeight
                val bubbleH = if (dockSide != 0) handleH else bubbleSize
                val below = bubbleParams.y + bubbleH + dp(8)
                val above = bubbleParams.y - h - dp(8)
                panelParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                panelParams.y = when {
                    below + h < dm.heightPixels - dp(96) -> below
                    above > dp(24) -> above
                    else -> dp(56)
                }
            }
            else -> {
                panelParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                panelParams.y = dp(56)
            }
        }
    }

    /**
     * Opens the bar. [fromKeys]: opened by a hardware volume button; with that option on, the
     * upright bar appears at the screen edge next to the buttons instead.
     */
    fun showPanel(fromKeys: Boolean = false, fromIcon: android.graphics.Rect? = null) {
        iconBounds = fromIcon
        // Never on the lock screen: the touch-catching layer would block the unlock swipe.
        if (keyguard?.isKeyguardLocked == true) return
        if (!panelAdded) {
            val side = fromKeys && prefs.keyBarSide != Prefs.KEYBAR_NORMAL
            if (side) placeSidePanel() else prepareFullBar()
            shown = if (side) sidePanel else panel
            // Scrim first, so the bar lies on top of it. The bubble stays visible; tapping it closes the bar.
            if (!scrimAdded) scrimAdded = runCatching { wm.addView(scrim, scrimParams) }.isSuccess
            panelAdded = runCatching { wm.addView(shown, if (side) sideParams else panelParams) }.isSuccess
            panelVisible = panelAdded
            // Never leave the touch-catching layer behind without the bar on top of it.
            if (!panelAdded) { removeScrim(); return }
        }
        scheduleHide()
    }

    private fun prepareFullBar() {
        panelParams.width = panelWidth() // the screen may have turned since last time
        placePanel()
        styleDimButton()
        applyExtras()
        dimSeek.max = dimmer.maxDimPercent
        dimSeek.progress = prefs.dimLevel.coerceAtMost(dimSeek.max)
        dimLabel.text = "${dimSeek.progress}%"
    }

    /** Upright bar at the right or left edge: upper part of the screen in portrait, centred in landscape. */
    private fun placeSidePanel() {
        val dm = context.resources.displayMetrics
        val landscape = dm.widthPixels > dm.heightPixels
        (sideSlider.layoutParams as LinearLayout.LayoutParams).height =
            minOf(dp(SIDE_SLIDER_DP), (dm.heightPixels * if (landscape) 0.3f else 0.25f).toInt())
        val edge = if (prefs.keyBarSide == Prefs.KEYBAR_LEFT) Gravity.START else Gravity.END
        sideParams.width = WindowManager.LayoutParams.WRAP_CONTENT
        sideParams.gravity = edge or if (landscape) Gravity.CENTER_VERTICAL else Gravity.TOP
        sideParams.x = dp(12)
        sideParams.y = if (landscape) 0 else (dm.heightPixels * 0.16f).toInt()
    }

    /** "⋯" on the upright bar: swap it for the full bar (dimmer, settings) without closing anything. */
    private fun switchToFullBar() {
        if (!panelAdded || shown === panel) return
        runCatching { wm.removeView(sidePanel) }
        prepareFullBar()
        shown = panel
        panelAdded = runCatching { wm.addView(panel, panelParams) }.isSuccess
        panelVisible = panelAdded
        if (!panelAdded) { hidePanel(); return }
        scheduleHide()
    }

    /** Closes the slider bar if it is open (the bubble stays). */
    fun closePanel() {
        handler.removeCallbacks(hideRunnable)
        if (panelAdded || scrimAdded) hidePanel()
    }

    private fun removeScrim() {
        if (scrimAdded || scrim.isAttachedToWindow) runCatching { wm.removeViewImmediate(scrim) }
        scrimAdded = false
    }

    private fun hidePanel() {
        if (panelAdded) runCatching { wm.removeView(shown) }
        removeScrim()
        panelAdded = false
        panelVisible = false
        if (!showBubble) onClosed()
    }

    private fun togglePanel() = if (panelAdded) hidePanel() else showPanel()

    private fun scheduleHide() {
        handler.removeCallbacks(hideRunnable)
        handler.postDelayed(hideRunnable, hideDelay())
    }

    /**
     * 8 s, or Android's "Time to take action" (Accessibility) when the user chose that option:
     * people who need more time set it longer there, and our pop-up follows it.
     */
    private fun hideDelay(): Long {
        if (!prefs.barSystemTimeout || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return HIDE_AFTER_MS
        val a11y = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java) ?: return HIDE_AFTER_MS
        val flags = android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS or
            android.view.accessibility.AccessibilityManager.FLAG_CONTENT_ICONS or
            android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT
        return a11y.getRecommendedTimeoutMillis(HIDE_AFTER_MS.toInt(), flags).toLong().coerceAtLeast(HIDE_AFTER_MS)
    }

    // ---------- docking ----------

    private fun styleBubble() {
        val docked = dockSide != 0
        val shape = GradientDrawable().apply {
            if (docked) {
                cornerRadius = dp(7).toFloat()
                setColor((accent and 0x00FFFFFF) or 0x99000000.toInt()) // see-through: present but out of the way
            } else {
                shape = GradientDrawable.OVAL
                setColor((accent and 0x00FFFFFF) or 0xE6000000.toInt())
            }
        }
        // Docked with a wide touch area: draw only the thin strip at the screen edge.
        val extra = handleW - handleLook
        bubble.background = when {
            !docked || extra <= 0 -> shape
            dockSide < 0 -> android.graphics.drawable.InsetDrawable(shape, 0, 0, extra, 0)
            else -> android.graphics.drawable.InsetDrawable(shape, extra, 0, 0, 0)
        }
        // The handle sits where the Back gesture starts; ask Android to leave this strip to us.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            bubble.systemGestureExclusionRects =
                if (docked) listOf(android.graphics.Rect(0, 0, handleW, handleH)) else emptyList()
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
        var longPressed = false
        var tracker: VelocityTracker? = null
        // Option "undock by long press": pulling from the edge can also start Android's Back gesture.
        val longPress = Runnable {
            if (dockSide != 0 && !moved) {
                longPressed = true
                undock()
                bubble.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
        bubble.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = bubbleParams.x; startY = bubbleParams.y
                    touchX = e.rawX; touchY = e.rawY
                    moved = false
                    longPressed = false
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                    if (dockSide != 0 && prefs.undockLongPress) handler.postDelayed(longPress, LONG_PRESS_MS)
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    val dx = e.rawX - touchX
                    val dy = e.rawY - touchY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) { moved = true; handler.removeCallbacks(longPress) }
                    if (moved) {
                        if (dockSide != 0) {
                            // Pulling a handle away from its edge brings the bubble back (unless long press is chosen).
                            if (!prefs.undockLongPress && dx * dockSide < -dp(24)) undock()
                            bubbleParams.y = startY + dy.toInt()
                        } else {
                            bubbleParams.x = startX + dx.toInt()
                            bubbleParams.y = startY + dy.toInt()
                            showTrash()
                            styleTrash(overTrash())
                        }
                        relayoutBubble()
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    tracker?.addMovement(e)
                    tracker?.computeCurrentVelocity(1000)
                    val vx = tracker?.xVelocity ?: 0f
                    tracker?.recycle()
                    tracker = null
                    val dropOnTrash = trashAdded && overTrash()
                    hideTrash()
                    when {
                        dropOnTrash -> dismissBubble()
                        longPressed -> savePosition()
                        // Tapping the edge handle opens the bar but keeps the handle at the edge (pull it out to undock).
                        !moved && dockSide != 0 -> togglePanel()
                        !moved -> togglePanel()
                        dockSide == 0 && shouldDock(vx) != 0 -> dock(shouldDock(vx))
                        else -> savePosition()
                    }
                }
            }
            true
        }
    }

    // ---------- remove target ("drop here to close") ----------

    // While you drag the bubble, a round ✕ appears at the bottom of the screen. Drop the bubble on
    // it and the floating button is switched off (switch it on again in the app).
    private val trashSize = dp(64)
    private val trash = TextView(context).apply {
        text = "✕"
        textSize = 22f
        gravity = Gravity.CENTER
        includeFontPadding = false
        contentDescription = context.getString(app.volume100.R.string.a11y_remove_bubble)
    }
    private val trashParams = overlayParams().apply {
        width = trashSize
        height = trashSize
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        y = dp(56)
        flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }
    private var trashAdded = false
    private var trashHot = false

    private fun showTrash() {
        if (!trashAdded) {
            trashHot = true // force a restyle
            styleTrash(false)
            trashAdded = runCatching { wm.addView(trash, trashParams) }.isSuccess
        }
    }

    private fun hideTrash() {
        if (trashAdded) runCatching { wm.removeView(trash) }
        trashAdded = false
    }

    private fun styleTrash(hot: Boolean) {
        if (hot == trashHot) return
        trashHot = hot
        if (hot) trash.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        trash.setTextColor(if (hot) onAccent else buttonText)
        trash.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (hot) accent else buttonFill)
            setStroke(dp(2), if (hot) accent else 0x66FFFFFF)
        }
        trash.scaleX = if (hot) 1.15f else 1f
        trash.scaleY = trash.scaleX
    }

    /** Is the middle of the bubble near the ✕? (Generous, so it is easy to hit.) */
    private fun overTrash(): Boolean {
        val dm = context.resources.displayMetrics
        val cx = bubbleParams.x + bubbleSize / 2
        val cy = bubbleParams.y + bubbleSize / 2
        val tx = dm.widthPixels / 2
        val ty = dm.heightPixels - trashParams.y - trashSize / 2
        return abs(cx - tx) < dp(72) && abs(cy - ty) < dp(96)
    }

    private fun dismissBubble() {
        bubble.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        prefs.overlayWanted = false
        android.widget.Toast.makeText(context, app.volume100.R.string.bubble_removed, android.widget.Toast.LENGTH_LONG).show()
        onClosed() // the service removes the floating control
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
            var count = 0
            override fun run() {
                engine.step(delta)
                StepHaptics.step(this@apply, prefs, engine.percent)
                handler.postDelayed(this, HoldRepeat.delayMs(count++)) // faster the longer you hold
            }
        }
        setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    handler.removeCallbacks(hideRunnable)
                    engine.step(delta)
                    StepHaptics.step(v, prefs, engine.percent)
                    repeat.count = 0
                    handler.postDelayed(repeat, HoldRepeat.FIRST_DELAY_MS)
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
        private const val LONG_PRESS_MS = 500L
        private const val SIDE_SLIDER_DP = 200
    }
}
