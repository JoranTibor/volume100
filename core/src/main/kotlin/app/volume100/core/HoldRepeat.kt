// SPDX-License-Identifier: GPL-3.0-or-later
//
// Accelerating key repeat while a volume button is held. Our own code; the idea (start slow for
// precision, then speed up) is the usual "accelerated key repeat" found on many systems.

package app.volume100.core

/**
 * Timing for holding a volume button (hardware or the on-screen − / +).
 * The first press always moves one step. While held, the repeats start at the old pace (so small
 * corrections stay easy), then come faster and take bigger steps.
 *
 * With 2% steps a hold goes from 0 to 100% in about 1.6 seconds; with the on-screen 1% buttons in
 * about 2.4 seconds. (December 12: 2.0 s and 2.8 s; before that 3.3 s and 9.3 s.)
 */
object HoldRepeat {
    /** Wait before the first repeat: a normal tap is shorter than this, so it stays one step. */
    const val FIRST_DELAY_MS = 300L

    private const val START_INTERVAL_MS = 80L
    private const val MIN_INTERVAL_MS = 45L
    private const val INTERVAL_DROP_MS = 4L
    private const val DOUBLE_AFTER = 10
    private const val TRIPLE_AFTER = 20
    private const val MAX_STEP = 10

    /** Pause after repeat number [repeat] (1 = first repeat) before the next one. */
    fun intervalMs(repeat: Int): Long =
        (START_INTERVAL_MS - INTERVAL_DROP_MS * (repeat.coerceAtLeast(1) - 1)).coerceAtLeast(MIN_INTERVAL_MS)

    /**
     * Percent to move on repeat number [repeat], for a button that moves [baseStep] percent per
     * press. Never more than 10% at once (or the base step, if that is bigger).
     */
    fun stepSize(baseStep: Int, repeat: Int): Int {
        val factor = when {
            repeat <= DOUBLE_AFTER -> 1
            repeat <= TRIPLE_AFTER -> 2
            else -> 3
        }
        return minOf(baseStep * factor, maxOf(baseStep, MAX_STEP))
    }
}
