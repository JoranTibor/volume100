// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppMixTest {
    @Test
    fun fullLevelChangesNothing() = assertEquals(0f, AppMix.gainDb(100))

    @Test
    fun zeroIsMute() = assertEquals(AppMix.MUTE_DB, AppMix.gainDb(0))

    @Test
    fun onePercentIsQuietButNotMute() = assertEquals(AppMix.MIN_DB, AppMix.gainDb(1))

    @Test
    fun neverLouderThanMainVolume() {
        assertTrue((-50..150).all { AppMix.gainDb(it) <= 0f })
    }

    @Test
    fun everyStepIsQuieterThanTheNext() {
        assertTrue((0 until 100).all { AppMix.gainDb(it) < AppMix.gainDb(it + 1) })
    }

    @Test
    fun evenStepsInDb() {
        val steps = (1 until 100).map { AppMix.gainDb(it + 1) - AppMix.gainDb(it) }
        assertTrue(steps.all { kotlin.math.abs(it - steps.first()) < 0.001f })
    }

    @Test
    fun combineAddsAndStopsAtMute() {
        assertEquals(-30f, AppMix.combine(-10f, -20f))
        assertEquals(AppMix.MUTE_DB, AppMix.combine(-50f, AppMix.MUTE_DB))
    }

    @Test
    fun levelForIsTheInverse() {
        assertTrue((0..100).all { AppMix.levelFor(AppMix.gainDb(it)) == it })
    }
}
