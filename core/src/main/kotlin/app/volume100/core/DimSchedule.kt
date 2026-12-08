// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

/**
 * Daily dimmer window, in minutes after midnight (0..1439). The window may cross midnight,
 * for example 23:00-05:00. Start == end means "never" (an empty window).
 */
data class DimSchedule(val startMinute: Int, val endMinute: Int) {
    init {
        require(startMinute in 0 until DAY && endMinute in 0 until DAY) { "minutes must be 0..1439" }
    }

    /** True when [minuteOfDay] falls inside the window (start included, end excluded). */
    fun isActive(minuteOfDay: Int): Boolean {
        val m = Math.floorMod(minuteOfDay, DAY)
        return when {
            startMinute == endMinute -> false
            startMinute < endMinute -> m in startMinute until endMinute
            else -> m >= startMinute || m < endMinute // crosses midnight
        }
    }

    /** Minutes from [minuteOfDay] until the window next opens or closes (1..1440). */
    fun minutesUntilChange(minuteOfDay: Int): Int {
        val m = Math.floorMod(minuteOfDay, DAY)
        if (startMinute == endMinute) return DAY
        val next = if (isActive(m)) endMinute else startMinute
        val d = Math.floorMod(next - m, DAY)
        return if (d == 0) DAY else d
    }

    companion object {
        const val DAY = 24 * 60

        fun hhmm(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)
    }
}
