// SPDX-License-Identifier: GPL-3.0-or-later
//
// Hold-to-repeat that speeds up the longer you hold, like a keyboard key or a car radio's volume knob.
// Our own code (JT's request, 9 Dec 2026).

package app.volume100.core

import kotlin.math.pow

/**
 * Timing for "hold a volume button and it keeps going": a pause before the first repeat (so a short
 * press is exactly one step), then repeats that get faster and faster until a top speed.
 *
 * With the defaults: 400 ms wait, then 150 ms between steps, about 12% shorter each step, never
 * below 35 ms. 0 -> 100% in 1% steps takes about 4.5 s instead of 9 s, and a short hold still
 * moves slowly enough to stop at the right percentage.
 */
object HoldRepeat {
    const val FIRST_DELAY_MS = 400L
    const val START_DELAY_MS = 150L
    const val MIN_DELAY_MS = 35L
    const val SPEED_UP = 0.88

    /** Wait before repeat number [repeat] (0 = the first repeat after the initial step). */
    fun delayMs(repeat: Int): Long {
        val r = repeat.coerceAtLeast(0)
        return (START_DELAY_MS * SPEED_UP.pow(r)).toLong().coerceAtLeast(MIN_DELAY_MS)
    }

    /** Total time from pressing to the step number [steps] (1 = the press itself, at 0 ms). */
    fun timeToStepMs(steps: Int): Long =
        if (steps <= 1) 0L else FIRST_DELAY_MS + (0 until steps - 2).sumOf { delayMs(it) }
}
