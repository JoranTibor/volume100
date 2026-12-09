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

    /**
     * Keep the screen on (it does not switch off by itself), with or without the dimmer. Same stored
     * key as the old dimmer-only option, so a choice made there carries over.
     */
    var keepScreenOn: Boolean
        get() = sp.getBoolean(KEY_KEEP_ON, false)
        set(v) = sp.edit().putBoolean(KEY_KEEP_ON, v).apply()

    /** Advanced dimming: also over the status bar, via the accessibility service. Needs the user's consent. */
    var dimAdvanced: Boolean
        get() = sp.getBoolean(KEY_DIM_ADV, false)
        set(v) = sp.edit().putBoolean(KEY_DIM_ADV, v).apply()

    /** Daily schedule on/off, and its window in minutes after midnight (default 23:00-05:00). */
    var dimScheduleOn: Boolean
        get() = sp.getBoolean(KEY_SCHED, false)
        set(v) = sp.edit().putBoolean(KEY_SCHED, v).apply()

    var dimScheduleStart: Int
        get() = sp.getInt(KEY_SCHED_START, 23 * 60)
        set(v) = sp.edit().putInt(KEY_SCHED_START, v).apply()

    var dimScheduleEnd: Int
        get() = sp.getInt(KEY_SCHED_END, 5 * 60)
        set(v) = sp.edit().putInt(KEY_SCHED_END, v).apply()

    /** One-off timer: wall-clock time (ms) when the dimmer turns [dimTimerTurnsOn] ? on : off. 0 = no timer. */
    var dimTimerAt: Long
        get() = sp.getLong(KEY_TIMER_AT, 0L)
        set(v) = sp.edit().putLong(KEY_TIMER_AT, v).apply()

    var dimTimerTurnsOn: Boolean
        get() = sp.getBoolean(KEY_TIMER_ON, false)
        set(v) = sp.edit().putBoolean(KEY_TIMER_ON, v).apply()

    /** Last minutes typed for the timer, so the field remembers it (default 60). */
    var dimTimerMinutes: Int
        get() = sp.getInt(KEY_TIMER_MIN, 60)
        set(v) = sp.edit().putInt(KEY_TIMER_MIN, v).apply()

    /** Sleep timer: wall-clock end time (ms), 0 = not running. */
    var sleepAt: Long
        get() = sp.getLong(KEY_SLEEP_AT, 0L)
        set(v) = sp.edit().putLong(KEY_SLEEP_AT, v).apply()

    /** Last sleep-timer length in minutes (default 30). */
    var sleepMinutes: Int
        get() = sp.getInt(KEY_SLEEP_MIN, 30)
        set(v) = sp.edit().putInt(KEY_SLEEP_MIN, v).apply()

    /** How long the volume fades out before the media is paused (seconds). */
    var sleepFadeSeconds: Int
        get() = sp.getInt(KEY_SLEEP_FADE, 30)
        set(v) = sp.edit().putInt(KEY_SLEEP_FADE, v).apply()

    /** Slider bar also shows the ringer (slider + ring/vibrate) and media buttons. Off by default. */
    var barExtras: Boolean
        get() = sp.getBoolean(KEY_BAR_EXTRAS, false)
        set(v) = sp.edit().putBoolean(KEY_BAR_EXTRAS, v).apply()

    /** Mixer per app: an extra slider per app that announced its audio (optional, off by default). */
    var mixerOn: Boolean
        get() = sp.getBoolean(KEY_MIXER, false)
        set(v) = sp.edit().putBoolean(KEY_MIXER, v).apply()

    /**
     * Mixer level of one app, 0..100 (100 = as loud as the main volume). Only apps whose slider the
     * user moved are stored (by package name, on the phone only); 100 removes the entry again.
     */
    fun appLevel(packageName: String): Int = sp.getInt(KEY_APP_LEVEL + packageName, 100)

    fun setAppLevel(packageName: String, level: Int) {
        val l = level.coerceIn(0, 100)
        sp.edit().apply { if (l == 100) remove(KEY_APP_LEVEL + packageName) else putInt(KEY_APP_LEVEL + packageName, l) }.apply()
    }

    /** Package names with a stored mixer level (so the list can show them while they are silent). */
    fun mixerApps(): Set<String> =
        sp.all.keys.filter { it.startsWith(KEY_APP_LEVEL) }.map { it.removePrefix(KEY_APP_LEVEL) }.toSet()

    /**
     * Extra quiet range below the phone's lowest step, per output (0, 12 or 24 dB). Bluetooth
     * speakers are often still loud at their lowest step (JT, 9 Dec 2026).
     */
    fun quietExtraDb(deviceKey: String): Int = sp.getInt(KEY_QUIET_EXTRA + deviceKey, 0)

    fun setQuietExtraDb(deviceKey: String, db: Int) {
        sp.edit().apply { if (db == 0) remove(KEY_QUIET_EXTRA + deviceKey) else putInt(KEY_QUIET_EXTRA + deviceKey, db) }.apply()
    }

    /**
     * Fine volume remembered per output ("8:JBL Flip 5" = Bluetooth speaker), as on Windows Phone 8.1.
     * -1 = not known yet. Stored on this phone only.
     */
    fun devicePercent(deviceKey: String): Int = sp.getInt(KEY_DEVICE_PERCENT + deviceKey, -1)

    fun setDevicePercent(deviceKey: String, percent: Int) {
        val all = sp.all.keys.filter { it.startsWith(KEY_DEVICE_PERCENT) }
        sp.edit().apply {
            // Keep the list short: forget all others once there are too many (rarely happens).
            if (all.size >= MAX_DEVICES && (KEY_DEVICE_PERCENT + deviceKey) !in all) all.forEach { remove(it) }
            putInt(KEY_DEVICE_PERCENT + deviceKey, percent)
        }.apply()
    }
    // ---------- bar and bubble options (all changeable in the app; see "Bar and floating button") ----------

    /** Bar closes after Android's "Time to take action" setting instead of a fixed 8 s. */
    var barSystemTimeout: Boolean
        get() = sp.getBoolean(KEY_BAR_TIMEOUT, true)
        set(v) = sp.edit().putBoolean(KEY_BAR_TIMEOUT, v).apply()

    /** Large touch targets: 48 dp buttons and a 48 dp wide (still thin-looking) edge handle. */
    var largeTargets: Boolean
        get() = sp.getBoolean(KEY_LARGE, true)
        set(v) = sp.edit().putBoolean(KEY_LARGE, v).apply()

    /** Undock the edge handle by long-pressing it (instead of pulling, which can trigger Back). */
    var undockLongPress: Boolean
        get() = sp.getBoolean(KEY_UNDOCK_LONG, false)
        set(v) = sp.edit().putBoolean(KEY_UNDOCK_LONG, v).apply()

    /** Vibration per 1% step: HAPTIC_OFF, HAPTIC_SOFT (default) or HAPTIC_NORMAL. */
    var haptics: String
        get() = sp.getString(KEY_HAPTICS, HAPTIC_SOFT) ?: HAPTIC_SOFT
        set(v) = sp.edit().putString(KEY_HAPTICS, v).apply()

    /** Where the bar appears: BAR_TOP (default), BAR_BOTTOM or BAR_NEAR_BUBBLE. */
    var barPosition: String
        get() = sp.getString(KEY_BAR_POS, BAR_TOP) ?: BAR_TOP
        set(v) = sp.edit().putString(KEY_BAR_POS, v).apply()

    /**
     * After a hardware volume button: the normal bar (KEYBAR_NORMAL, default), or an upright bar at
     * the right or left edge, next to the buttons, like Android's own volume popup.
     */
    var keyBarSide: String
        get() = sp.getString(KEY_KEYBAR_SIDE, KEYBAR_NORMAL) ?: KEYBAR_NORMAL
        set(v) = sp.edit().putString(KEY_KEYBAR_SIDE, v).apply()

    /** Tap the percentage on the bar to mute, tap again to go back. */
    var tapToMute: Boolean
        get() = sp.getBoolean(KEY_TAP_MUTE, true)
        set(v) = sp.edit().putBoolean(KEY_TAP_MUTE, v).apply()

    /** Percentage before muting with the bar (-1 = not muted by us). */
    var mutedFrom: Int
        get() = sp.getInt(KEY_MUTED_FROM, -1)
        set(v) = sp.edit().putInt(KEY_MUTED_FROM, v).apply()

    /** Status line ("Bubble · Dimmer 40% · Timer until 23:45") under the volume on the app screen. */
    var showStatusLine: Boolean
        get() = sp.getBoolean(KEY_STATUS_LINE, true)
        set(v) = sp.edit().putBoolean(KEY_STATUS_LINE, v).apply()

    /** We asked once (in context) whether to add the sleep-timer tile; never ask again. */
    var sleepTileOffered: Boolean
        get() = sp.getBoolean(KEY_SLEEP_TILE_OFFERED, false)
        set(v) = sp.edit().putBoolean(KEY_SLEEP_TILE_OFFERED, v).apply()

    companion object {
        const val HAPTIC_OFF = "off"
        const val HAPTIC_SOFT = "soft"
        const val HAPTIC_NORMAL = "normal"
        const val BAR_TOP = "top"
        const val BAR_BOTTOM = "bottom"
        const val BAR_NEAR_BUBBLE = "bubble"
        const val KEYBAR_NORMAL = "normal"
        const val KEYBAR_RIGHT = "right"
        const val KEYBAR_LEFT = "left"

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
        private const val KEY_DIM_ADV = "dim_advanced"
        private const val KEY_SCHED = "dim_schedule_on"
        private const val KEY_SCHED_START = "dim_schedule_start"
        private const val KEY_SCHED_END = "dim_schedule_end"
        private const val KEY_TIMER_AT = "dim_timer_at"
        private const val KEY_TIMER_ON = "dim_timer_turns_on"
        private const val KEY_TIMER_MIN = "dim_timer_minutes"
        private const val KEY_SLEEP_AT = "sleep_at"
        private const val KEY_SLEEP_MIN = "sleep_minutes"
        private const val KEY_SLEEP_FADE = "sleep_fade_seconds"
        private const val KEY_MIXER = "mixer_on"
        private const val KEY_BAR_EXTRAS = "bar_extras"
        private const val KEY_APP_LEVEL = "app_level_"
        private const val KEY_DEVICE_PERCENT = "device_percent_"
        private const val KEY_QUIET_EXTRA = "quiet_extra_db_"
        private const val MAX_DEVICES = 20
        private const val KEY_BAR_TIMEOUT = "bar_system_timeout"
        private const val KEY_LARGE = "large_targets"
        private const val KEY_UNDOCK_LONG = "undock_long_press"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_BAR_POS = "bar_position"
        private const val KEY_KEYBAR_SIDE = "key_bar_side"
        private const val KEY_TAP_MUTE = "tap_to_mute"
        private const val KEY_MUTED_FROM = "muted_from"
        private const val KEY_STATUS_LINE = "show_status_line"
        private const val KEY_SLEEP_TILE_OFFERED = "sleep_tile_offered"
    }
}
