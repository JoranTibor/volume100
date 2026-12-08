// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DimScheduleTest {
    private fun t(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun crossesMidnight() {
        val s = DimSchedule(t(23), t(5))
        assertTrue(s.isActive(t(23)))
        assertTrue(s.isActive(t(0, 30)))
        assertTrue(s.isActive(t(4, 59)))
        assertFalse(s.isActive(t(5)))
        assertFalse(s.isActive(t(12)))
        assertFalse(s.isActive(t(22, 59)))
    }

    @Test
    fun sameDay() {
        val s = DimSchedule(t(13), t(14, 30))
        assertFalse(s.isActive(t(12, 59)))
        assertTrue(s.isActive(t(13)))
        assertTrue(s.isActive(t(14, 29)))
        assertFalse(s.isActive(t(14, 30)))
    }

    @Test
    fun equalMeansNever() {
        val s = DimSchedule(t(8), t(8))
        assertFalse(s.isActive(t(8)))
        assertEquals(DimSchedule.DAY, s.minutesUntilChange(t(8)))
    }

    @Test
    fun minutesUntilChange() {
        val s = DimSchedule(t(23), t(5))
        assertEquals(60, s.minutesUntilChange(t(22)))     // opens at 23:00
        assertEquals(6 * 60, s.minutesUntilChange(t(23))) // closes at 05:00
        assertEquals(1, s.minutesUntilChange(t(4, 59)))
        assertEquals(18 * 60, s.minutesUntilChange(t(5)))
    }

    @Test
    fun format() {
        assertEquals("05:07", DimSchedule.hhmm(t(5, 7)))
        assertEquals("23:00", DimSchedule.hhmm(t(23)))
    }
}
