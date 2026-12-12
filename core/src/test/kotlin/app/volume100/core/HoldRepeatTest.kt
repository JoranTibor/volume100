// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HoldRepeatTest {
    /** Milliseconds a hold needs to go from 0 to 100%, the first press included. */
    private fun timeToFull(base: Int): Long {
        var percent = base
        var t = HoldRepeat.FIRST_DELAY_MS
        var n = 0
        while (percent < 100) {
            n++
            percent += HoldRepeat.stepSize(base, n)
            if (percent < 100) t += HoldRepeat.intervalMs(n)
        }
        return t
    }

    @Test
    fun startsAtTheOldPaceThenSpeedsUp() {
        assertEquals(90, HoldRepeat.intervalMs(1))
        assertEquals(50, HoldRepeat.intervalMs(11))
        assertEquals(50, HoldRepeat.intervalMs(500))
        assertTrue((1..40).map { HoldRepeat.intervalMs(it) }.zipWithNext().all { (a, b) -> b <= a })
    }

    @Test
    fun stepsGrowButStayFineAtFirst() {
        assertEquals(1, HoldRepeat.stepSize(1, 1))
        assertEquals(2, HoldRepeat.stepSize(2, 12))
        assertEquals(4, HoldRepeat.stepSize(2, 13))
        assertEquals(6, HoldRepeat.stepSize(2, 25))
        assertEquals(10, HoldRepeat.stepSize(5, 30)) // capped at 10%
    }

    @Test
    fun fasterThanBeforeButNotInstant() {
        // Before: hardware 2% took 3.3 s, on-screen 1% took 9.3 s.
        val keys = timeToFull(2)
        val screen = timeToFull(1)
        assertTrue(keys in 1_500..2_500, "keys: $keys ms")
        assertTrue(screen in 2_000..3_500, "screen: $screen ms")
        assertTrue(timeToFull(5) >= 1_000, "5%: ${timeToFull(5)} ms")
    }
}
