// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.settings

import android.content.Context

/**
 * The only data this app stores: its own settings, on the phone, never backed up
 * (allowBackup=false) and never sent anywhere.
 */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("volume100", Context.MODE_PRIVATE)

    /** Last chosen percentage, restored when the engine starts (if the hardware step still matches). */
    var lastPercent: Int
        get() = sp.getInt(KEY_PERCENT, -1)
        set(v) = sp.edit().putInt(KEY_PERCENT, v).apply()

    /** The user turned the background service on; restart it after a reboot or app update. */
    var serviceWanted: Boolean
        get() = sp.getBoolean(KEY_SERVICE, false)
        set(v) = sp.edit().putBoolean(KEY_SERVICE, v).apply()

    /** Show the floating button while the service runs. */
    var overlayWanted: Boolean
        get() = sp.getBoolean(KEY_OVERLAY, false)
        set(v) = sp.edit().putBoolean(KEY_OVERLAY, v).apply()

    var bubbleX: Int
        get() = sp.getInt(KEY_X, 0)
        set(v) = sp.edit().putInt(KEY_X, v).apply()

    var bubbleY: Int
        get() = sp.getInt(KEY_Y, 400)
        set(v) = sp.edit().putInt(KEY_Y, v).apply()

    private companion object {
        const val KEY_PERCENT = "last_percent"
        const val KEY_SERVICE = "service_wanted"
        const val KEY_OVERLAY = "overlay_wanted"
        const val KEY_X = "bubble_x"
        const val KEY_Y = "bubble_y"
    }
}
