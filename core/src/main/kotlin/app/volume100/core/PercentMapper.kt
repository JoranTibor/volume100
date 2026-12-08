// SPDX-License-Identifier: GPL-3.0-or-later
//
// Idea credit: "nearest hardware step at or above the target, plus a negative digital gain
// for the remainder" is the approach of both 32steps by nulldio (MIT,
// https://github.com/nulldio/32steps, VolumeController.buildStepTable) and granular-volume by
// Rzuss (GPL-3.0, https://github.com/Rzuss/granular-volume, VolumeCurve.Rung). The "quiet zone"
// below the lowest hardware step is inspired by granular-volume. New implementation; see NOTICE.md.

package app.volume100.core

import kotlin.math.ceil
import kotlin.math.floor

/**
 * What the engine must do to play at a given percentage.
 *
 * @property percent    0..100
 * @property systemIndex hardware index to pass to `AudioManager.setStreamVolume` (0 = mute)
 * @property gainDb     digital gain for the attenuation effect, always <= 0
 * @property targetDb   resulting loudness relative to 100% (negative infinity for 0%)
 */
data class VolumeTarget(
    val percent: Int,
    val systemIndex: Int,
    val gainDb: Float,
    val targetDb: Float,
)

/**
 * Maps 0..100% onto a [VolumeCurve].
 *
 * Percent is spread evenly over the hardware index range, so every hardware step still lands on a
 * percentage (with 15 steps: 20%, 40%, 60%, 80%, 100%; others in between) and the slider feels
 * like the phone's own slider, only 100 times finer. Between two hardware steps the loudness is
 * interpolated in dB, which sounds even to the ear.
 *
 * Below the lowest hardware step (the part a stock phone cannot reach) we keep the lowest step and
 * attenuate further, down to [quietRangeDb] below it. By default that is exactly one hardware gap
 * (the gap between step 1 and 2), so each 1% in the quiet zone is as big as elsewhere on the scale.
 * Measured on a Motorola Edge 50 Fusion: every 1% is then 0.45-0.9 dB; with a fixed 18 dB quiet
 * zone the bottom percentages jumped 2.7 dB each.
 *
 * Safety property: above the quiet zone, |gainDb| is at most one hardware gap. If the effect dies,
 * the volume jumps by at most one normal button press.
 */
class PercentMapper(
    val curve: VolumeCurve,
    quietRangeDb: Float? = null,
) {
    /** How far below the lowest hardware step 1% goes. Null = one hardware gap (even steps). */
    val quietRangeDb: Float = quietRangeDb ?: curve.gapBelow(2)

    init {
        require(this.quietRangeDb >= 0f) { "quietRangeDb must be >= 0" }
    }

    fun map(percent: Int): VolumeTarget {
        val p = percent.coerceIn(0, MAX_PERCENT)
        if (p == 0) return VolumeTarget(0, 0, 0f, Float.NEGATIVE_INFINITY)

        val max = curve.maxIndex
        // Fractional hardware position, 0 < f <= max.
        val f = (p * max).toFloat() / MAX_PERCENT

        if (f < 1f) {
            // Quiet zone: stay on index 1 and attenuate linearly in dB.
            val target = curve.dbAt(1) - (1f - f) * quietRangeDb
            return VolumeTarget(p, 1, target - curve.dbAt(1), target)
        }

        val upper = ceil(f).toInt().coerceIn(1, max)
        val lower = floor(f).toInt().coerceIn(1, max)
        val t = f - lower
        val target = curve.dbAt(lower) + (curve.dbAt(upper) - curve.dbAt(lower)) * t
        val gain = (target - curve.dbAt(upper)).coerceAtMost(0f)
        return VolumeTarget(p, upper, gain, target)
    }

    /**
     * Percentage that matches a hardware index set by someone else (system slider, other app).
     * Index 0 is 0%; otherwise the highest percentage that still uses this index.
     */
    fun percentForIndex(index: Int): Int {
        if (index <= 0) return 0
        val i = index.coerceAtMost(curve.maxIndex)
        // Floor, so the percentage maps back onto this same index (never the one above).
        return ((i * MAX_PERCENT) / curve.maxIndex).coerceIn(1, MAX_PERCENT)
    }

    companion object {
        const val MAX_PERCENT = 100
    }
}
