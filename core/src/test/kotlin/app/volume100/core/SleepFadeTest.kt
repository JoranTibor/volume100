// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SleepFadeTest {
    @Test
    fun fadesOnePercentAtATimeToZero() {
        val s = SleepFade.steps(30, 30_000)
        assertEquals(30, s.size)
        assertEquals(29, s.first().percent)
        assertEquals(FadeStep(30_000, 0), s.last())
        assertTrue(s.zipWithNext().all { (a, b) -> b.percent == a.percent - 1 && b.atMs > a.atMs })
    }

    @Test
    fun nothingToFade() {
        assertTrue(SleepFade.steps(0, 30_000).isEmpty())
        assertTrue(SleepFade.steps(50, 0).isEmpty())
    }
}
