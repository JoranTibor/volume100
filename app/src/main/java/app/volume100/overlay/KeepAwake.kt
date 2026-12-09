// SPDX-License-Identifier: GPL-3.0-or-later
//
// "Keep the screen on" without the dimmer: an invisible 1 x 1 pixel window with FLAG_KEEP_SCREEN_ON,
// the same flag the dimmer layer uses. No wake lock, so no extra permission (only "Display over
// other apps", which the app already asks for). Our own code.

package app.volume100.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager

class KeepAwake(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null

    val isOn get() = view != null

    fun set(on: Boolean) = if (on) show() else hide()

    private fun show() {
        if (view != null) return
        val v = View(context)
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { wm.addView(v, params) }.isSuccess) view = v
    }

    private fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }
}
