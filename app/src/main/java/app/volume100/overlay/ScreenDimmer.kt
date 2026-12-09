// SPDX-License-Identifier: GPL-3.0-or-later
//
// Screen dimmer: a see-through, click-through overlay over the whole screen, so the screen can go
// darker than Android's lowest brightness. Idea from Red Moon (GPL-3.0-or-later,
// https://github.com/LibreShift/red-moon, based on Shades, MIT) and MidnightBeam (MIT,
// https://github.com/MadeinTaly/midnightbeam), including the optional accessibility overlay for
// the status bar ("advanced dimming"). Our own code. See NOTICE.md.

package app.volume100.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.input.InputManager
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import app.volume100.core.DimFilter
import app.volume100.settings.Prefs

/**
 * Owns the single dimming window. Lives in [app.volume100.Volume100App]; the foreground service
 * only keeps the process alive. Touches always go through to the apps underneath.
 *
 * Two kinds of window:
 * - normal: an app overlay. Android lets touches through only up to 80% darker, and the status bar
 *   and pull-down menu stay bright.
 * - advanced: drawn by our accessibility service (TYPE_ACCESSIBILITY_OVERLAY). Android trusts it, so
 *   it may go darker and also covers the status bar and notifications. Needs the service switched on.
 */
class ScreenDimmer(private val context: Context) {
    private val prefs = Prefs(context)
    private var view: View? = null
    private var shownWith: WindowManager? = null
    private var shownAdvanced = false
    private val listeners = mutableListOf<() -> Unit>()

    /** Set by the accessibility service while it is connected; null otherwise. */
    var accessibilityContext: Context? = null
        set(value) {
            field = value
            refresh() // switch between normal and advanced window when the service comes or goes
            notifyListeners()
        }

    val isShowing: Boolean get() = view != null

    /** True when advanced dimming is wanted and the accessibility service is there to draw it. */
    val advancedActive: Boolean get() = prefs.dimAdvanced && accessibilityContext != null

    /**
     * Most opacity Android allows while touches still reach the app below (Android 12+: 0.8).
     * Older Android has no such limit, but we keep the same ceiling so the screen stays readable.
     * Advanced dimming is exempt; we still stop at 95% so the screen never goes fully black.
     */
    val maxAlpha: Float
        get() = when {
            advancedActive -> ADVANCED_MAX_ALPHA
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
            else -> 0.8f
        }

    val maxDimPercent: Int get() = DimFilter.maxDimPercent(maxAlpha)

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun notifyListeners() = listeners.toList().forEach { it() }

    /** Show (or update) the dimming with the levels from the settings. Returns false without permission. */
    fun show(): Boolean {
        val advanced = advancedActive
        val ctx = if (advanced) accessibilityContext!! else context
        if (!advanced && !Settings.canDrawOverlays(context)) return false
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        // Switching between normal and advanced needs a new window from the other WindowManager.
        if (view != null && (shownWith !== wm || shownAdvanced != advanced)) removeWindow()
        val layer = DimFilter.layer(prefs.dimLevel, prefs.warmLevel, maxAlpha)
        val v = view ?: View(ctx).also { view = it }
        v.setBackgroundColor(layer.argb)
        val params = params(layer.alpha, false, advanced) // keeping the screen on: see KeepAwake
        val ok = runCatching {
            if (shownWith != null) wm.updateViewLayout(v, params) else wm.addView(v, params)
        }.isSuccess
        if (ok) { shownWith = wm; shownAdvanced = advanced } else { view = null; shownWith = null }
        notifyListeners()
        return ok
    }

    fun hide() {
        removeWindow()
        notifyListeners()
    }

    private fun removeWindow() {
        val v = view
        val wm = shownWith
        if (v != null && wm != null) runCatching { wm.removeView(v) }
        view = null
        shownWith = null
    }

    /** Apply changed settings if dimming is on. */
    fun refresh() { if (isShowing) show() }

    private fun params(alpha: Float, keepOn: Boolean, advanced: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        if (advanced) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (keepOn) WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON else 0),
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        // Android only lets touches through when the WINDOW alpha is at most maxAlpha (view alpha does not count).
        this.alpha = alpha
        // Cover the whole screen, including behind the camera cut-out and the navigation bar where allowed.
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setFitInsetsTypes(0)
        val dm = context.resources.displayMetrics
        val extra = maxOf(dm.widthPixels, dm.heightPixels) / 4 // covers the bars on most phones
        height = maxOf(dm.widthPixels, dm.heightPixels) + extra
        width = height
        y = -extra / 2
    }

    companion object {
        const val ADVANCED_MAX_ALPHA = 0.95f
    }
}
