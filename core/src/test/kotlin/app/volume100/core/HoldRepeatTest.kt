// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HoldRepeatTest {
    @Test
    fun startsSlow() = assertEquals(HoldRepeat.START_DELAY_MS, HoldRepeat.delayMs(0))

    @Test
    fun getsFasterUntilTopSpeed() {
        val d = (0..60).map { HoldRepeat.delayMs(it) }
        assertTrue(d.zipWithNext().all { (a, b) -> b <= a })
        assertEquals(HoldRepeat.MIN_DELAY_MS, d.last())
        assertTrue(d[5] < d[0])
    }

    @Test
    fun fullRangeIsQuickButNotInstant() {
        val ms = HoldRepeat.timeToStepMs(101)
        assertTrue(ms in 3_000L..6_000L, "0 -> 100% took $ms ms")
    }

    @Test
    fun aShortHoldStaysPrecise() {
        // Holding for one second gives only a handful of steps, so stopping on target is easy.
        val stepsInOneSecond = (1..100).count { HoldRepeat.timeToStepMs(it) <= 1_000L }
        assertTrue(stepsInOneSecond in 3..8, "steps in 1 s: $stepsInOneSecond")
    }
}
