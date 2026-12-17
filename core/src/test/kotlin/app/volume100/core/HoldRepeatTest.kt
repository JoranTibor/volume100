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
    fun startsCalmThenSpeedsUp() {
        assertEquals(80, HoldRepeat.intervalMs(1))
        assertEquals(45, HoldRepeat.intervalMs(10))
        assertEquals(45, HoldRepeat.intervalMs(500))
        assertTrue((1..40).map { HoldRepeat.intervalMs(it) }.zipWithNext().all { (a, b) -> b <= a })
    }

    @Test
    fun stepsGrowButStayFineAtFirst() {
        assertEquals(1, HoldRepeat.stepSize(1, 1))
        assertEquals(2, HoldRepeat.stepSize(2, 10))
        assertEquals(4, HoldRepeat.stepSize(2, 11))
        assertEquals(6, HoldRepeat.stepSize(2, 21))
        assertEquals(10, HoldRepeat.stepSize(5, 30)) // capped at 10%
    }

    @Test
    fun fasterThanBeforeButNotInstant() {
        // Dec 12: hardware 2% took 2.0 s, on-screen 1% took 2.8 s (first version: 3.3 s and 9.3 s).
        val keys = timeToFull(2)
        val screen = timeToFull(1)
        assertTrue(keys in 1_300..1_800, "keys: $keys ms")
        assertTrue(screen in 2_000..2_600, "screen: $screen ms")
        assertTrue(timeToFull(5) >= 1_000, "5%: ${timeToFull(5)} ms")
    }
}
