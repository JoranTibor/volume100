// SPDX-License-Identifier: GPL-3.0-or-later
//
// Per-app mixer levels. Our own code. The idea of one slider per app comes from the old Windows Phone
// request and from Samsung SoundAssistant; no code from either.

package app.volume100.core

import kotlin.math.roundToInt

object AppMix {
    /** Gain for "mute": far below anything audible, still a normal number for the audio effect. */
    const val MUTE_DB = -96f

    /** Quietest level that is not mute (1%) lands here, so 1..100 spans a usable range. */
    const val MIN_DB = -60f

    /**
     * Turns a mixer slider position (0..100, 100 = as loud as the main volume) into an extra gain in dB.
     * Never above 0 dB: an app can only be made quieter than the main volume, never louder.
     *
     * 1..100 maps linearly in dB from [MIN_DB] to 0, so every 1% step changes the loudness by the same
     * amount (0.6 dB), the same "feels even" idea as the main 1% scale. 0 = mute.
     */
    fun gainDb(level: Int): Float {
        val l = level.coerceIn(0, 100)
        if (l == 0) return MUTE_DB
        if (l == 100) return 0f // not -0f: same value, but a plain 0 is clearer in logs and tests
        return MIN_DB * (100 - l) / 99f
    }

    /** Main volume gain plus app gain, never below [MUTE_DB]. */
    fun combine(mainDb: Float, appDb: Float): Float = (mainDb + appDb).coerceAtLeast(MUTE_DB)

    /** Debug helper: dB back to level, rounded (inverse of [gainDb] for 1..100). */
    fun levelFor(db: Float): Int = when {
        db <= MUTE_DB -> 0
        db >= 0f -> 100
        else -> (100 - (db / MIN_DB) * 99f).roundToInt().coerceIn(1, 100)
    }
}
