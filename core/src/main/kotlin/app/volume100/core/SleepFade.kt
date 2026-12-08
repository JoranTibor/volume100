// SPDX-License-Identifier: GPL-3.0-or-later
//
// Sleep timer fade-out. The approach (lower the media volume step by step, then send a "pause"
// media key and put the volume back) follows SleepTimer by Simon Marquis (Apache-2.0),
// https://github.com/SimonMarquis/SleepTimer. Our own code; with 1% steps the fade is much smoother.
// See NOTICE.md.

package app.volume100.core

/** One fade step: at [atMs] after the fade starts, set the volume to [percent]. */
data class FadeStep(val atMs: Long, val percent: Int)

object SleepFade {
    /**
     * Steps from [fromPercent] down to 0, spread evenly over [durationMs]. The last step (0%) lands
     * exactly at [durationMs]. Empty when there is nothing to fade.
     */
    fun steps(fromPercent: Int, durationMs: Long): List<FadeStep> {
        val from = fromPercent.coerceIn(0, 100)
        if (from == 0 || durationMs <= 0) return emptyList()
        return (1..from).map { i -> FadeStep(atMs = durationMs * i / from, percent = from - i) }
    }
}
