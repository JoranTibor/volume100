// SPDX-License-Identifier: GPL-3.0-or-later
//
// Idea credit: reading the device's real per-step dB curve instead of guessing it comes from
// granular-volume / Quiet Dial by Rzuss (GPL-3.0, https://github.com/Rzuss/granular-volume,
// audio/VolumeCurve.kt). The synthetic fallback curve follows 32steps by nulldio
// (MIT, https://github.com/nulldio/32steps, VolumeController.measurePerLevelMb).
// This file is a new implementation; see NOTICE.md.

package app.volume100.core

import kotlin.math.log10

/**
 * Loudness of each hardware volume index of one stream, in dB relative to the maximum index.
 *
 * - `relDb[maxIndex] == 0f`, lower indices are negative.
 * - Index 0 is treated as mute (its value is ignored).
 * - Values are made monotone non-decreasing, because some OEM tables contain small glitches.
 */
class VolumeCurve private constructor(private val relDb: FloatArray) {

    /** Highest hardware index, e.g. 15 on most phones, 25 on Pixels. */
    val maxIndex: Int get() = relDb.lastIndex

    /** dB of a hardware index relative to max. Index 0 returns [Float.NEGATIVE_INFINITY]. */
    fun dbAt(index: Int): Float =
        if (index <= 0) Float.NEGATIVE_INFINITY else relDb[index.coerceAtMost(maxIndex)]

    /** Loudness gap between [index] and the index below it (dB, >= 0). Index 1 uses index 2's gap. */
    fun gapBelow(index: Int): Float {
        if (maxIndex < 2) return DEFAULT_GAP_DB
        val i = index.coerceIn(2, maxIndex)
        return (relDb[i] - relDb[i - 1]).coerceAtLeast(0f)
    }

    fun asList(): List<Float> = relDb.toList()

    companion object {
        const val DEFAULT_GAP_DB = 3f

        /** Values at or below this are treated as "no sound". AudioManager may return -Float.MAX. */
        private const val MUTE_THRESHOLD_DB = -200f

        /**
         * Builds a curve from absolute dB values as returned by
         * `AudioManager.getStreamVolumeDb(stream, index, deviceType)` for index 0..max.
         * Returns null when the data is unusable, so the caller can fall back to [synthetic].
         */
        fun fromAbsoluteDb(absDb: List<Float>): VolumeCurve? {
            if (absDb.size < 2) return null
            val top = absDb.last()
            if (!top.isFinite() || top <= MUTE_THRESHOLD_DB) return null

            val rel = FloatArray(absDb.size)
            rel[0] = Float.NEGATIVE_INFINITY
            var previous = Float.NEGATIVE_INFINITY
            for (i in 1 until absDb.size) {
                val raw = absDb[i]
                val value = if (raw.isFinite() && raw > MUTE_THRESHOLD_DB) raw - top else previous
                // Keep it monotone; a non-finite first audible step is unusable.
                val fixed = maxOf(value, previous)
                if (!fixed.isFinite()) return null
                rel[i] = fixed
                previous = fixed
            }
            rel[rel.lastIndex] = 0f
            // A flat curve (all zero) carries no information.
            if (rel[1] >= 0f && absDb.size > 2) return null
            return VolumeCurve(rel)
        }

        /** Estimated curve when the device does not report dB values: 20*log10(i/max). */
        fun synthetic(maxIndex: Int): VolumeCurve {
            require(maxIndex >= 1) { "maxIndex must be >= 1" }
            val rel = FloatArray(maxIndex + 1) { i ->
                if (i == 0) Float.NEGATIVE_INFINITY
                else (20.0 * log10(i.toDouble() / maxIndex)).toFloat()
            }
            return VolumeCurve(rel)
        }
    }
}
