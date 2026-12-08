// SPDX-License-Identifier: GPL-3.0-or-later
//
// Screen dimmer: a see-through, click-through overlay over the whole screen, so the screen can go
// darker than Android's lowest brightness. Idea from Red Moon (GPL-3.0-or-later,
// https://github.com/LibreShift/red-moon, based on Shades, MIT) and MidnightBeam (MIT,
// https://github.com/MadeinTaly/midnightbeam). Our own code. See NOTICE.md.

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
 */
class ScreenDimmer(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = Prefs(context)
    private var view: View? = null
    private val listeners = mutableListOf<() -> Unit>()

    val isShowing: Boolean get() = view != null

    /**
     * Most opacity Android allows while touches still reach the app below (Android 12+: 0.8).
     * Older Android has no such limit, but we keep the same ceiling so the screen stays readable.
     */
    val maxAlpha: Float
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
        } else 0.8f

    val maxDimPercent: Int get() = DimFilter.maxDimPercent(maxAlpha)

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun notifyListeners() = listeners.toList().forEach { it() }

    /** Show (or update) the dimming with the levels from the settings. Returns false without permission. */
    fun show(): Boolean {
        if (!Settings.canDrawOverlays(context)) return false
        val layer = DimFilter.layer(prefs.dimLevel, prefs.warmLevel, maxAlpha)
        val v = view ?: View(context).also { view = it }
        v.setBackgroundColor(layer.argb)
        val params = params(layer.alpha, prefs.dimKeepScreenOn, prefs.hideFromScreenshots)
        val ok = runCatching {
            if (v.isAttachedToWindow || v.parent != null) wm.updateViewLayout(v, params) else wm.addView(v, params)
        }.isSuccess
        if (!ok) view = null
        notifyListeners()
        return ok
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        notifyListeners()
    }

    /** Apply changed settings if dimming is on. */
    fun refresh() { if (isShowing) show() }

    private fun params(alpha: Float, keepOn: Boolean, secure: Boolean) = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            (if (keepOn) WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON else 0) or
            (if (secure) WindowManager.LayoutParams.FLAG_SECURE else 0),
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
}
