// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.settings

import android.content.Context

/**
 * The only data this app stores: its own settings, on the phone. Never backed up and never copied
 * to a new phone (allowBackup=false + res/xml/data_extraction_rules.xml), never sent anywhere.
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

    /** How the digital gain is applied: on all audio at once, or per app session. */
    var effectMode: String
        get() = sp.getString(KEY_MODE, MODE_GLOBAL) ?: MODE_GLOBAL
        set(v) = sp.edit().putString(KEY_MODE, v).apply()

    /** Floating button docked at a screen edge: 0 = not docked, -1 = left, 1 = right. */
    var dockSide: Int
        get() = sp.getInt(KEY_DOCK, 0)
        set(v) = sp.edit().putInt(KEY_DOCK, v).apply()

    /** The user wants the hardware volume buttons to give fine steps (needs the accessibility service). */
    var keysWanted: Boolean
        get() = sp.getBoolean(KEY_KEYS, false)
        set(v) = sp.edit().putBoolean(KEY_KEYS, v).apply()

    /** Percent per hardware button press: 1, 2 or 5. */
    var keyStep: Int
        get() = sp.getInt(KEY_STEP, 2)
        set(v) = sp.edit().putInt(KEY_STEP, v).apply()

    /** Screen dimmer is on (only while the service runs; not restarted after a reboot). */
    var dimWanted: Boolean
        get() = sp.getBoolean(KEY_DIM, false)
        set(v) = sp.edit().putBoolean(KEY_DIM, v).apply()

    /** How much darker than the current brightness, 0..100 (Android caps it at about 80). */
    var dimLevel: Int
        get() = sp.getInt(KEY_DIM_LEVEL, 40)
        set(v) = sp.edit().putInt(KEY_DIM_LEVEL, v).apply()

    /** Warm (blue light) filter strength, 0..100. */
    var warmLevel: Int
        get() = sp.getInt(KEY_WARM, 0)
        set(v) = sp.edit().putInt(KEY_WARM, v).apply()

    /** Keep the screen on while dimming is on. */
    var dimKeepScreenOn: Boolean
        get() = sp.getBoolean(KEY_KEEP_ON, false)
        set(v) = sp.edit().putBoolean(KEY_KEEP_ON, v).apply()

    /** Mark our floating windows as secure, so screenshots and screen recordings leave them out. */
    var hideFromScreenshots: Boolean
        get() = sp.getBoolean(KEY_SECURE, false)
        set(v) = sp.edit().putBoolean(KEY_SECURE, v).apply()

    companion object {
        const val MODE_GLOBAL = "global"
        const val MODE_PER_APP = "per_app"

        private const val KEY_PERCENT = "last_percent"
        private const val KEY_SERVICE = "service_wanted"
        private const val KEY_OVERLAY = "overlay_wanted"
        private const val KEY_X = "bubble_x"
        private const val KEY_Y = "bubble_y"
        private const val KEY_MODE = "effect_mode"
        private const val KEY_DOCK = "dock_side"
        private const val KEY_KEYS = "keys_wanted"
        private const val KEY_STEP = "key_step"
        private const val KEY_DIM = "dim_wanted"
        private const val KEY_DIM_LEVEL = "dim_level"
        private const val KEY_WARM = "warm_level"
        private const val KEY_KEEP_ON = "dim_keep_screen_on"
        private const val KEY_SECURE = "hide_from_screenshots"
    }
}
