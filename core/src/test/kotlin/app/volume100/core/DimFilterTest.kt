// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DimFilterTest {
    private fun shade(l: DimLayer, original: Float, channel: Int) =
        original * (1 - l.alpha) + channel / 255f * l.alpha

    @Test
    fun nothingMeansInvisible() {
        assertEquals(0f, DimFilter.layer(0, 0).alpha)
    }

    @Test
    fun dimOnlyIsBlack() {
        val l = DimFilter.layer(50, 0)
        assertEquals(0.5f, l.alpha, 1e-4f)
        assertEquals(0, l.red); assertEquals(0, l.green); assertEquals(0, l.blue)
    }

    @Test
    fun oneLayerEqualsWarmThenBlack() {
        val l = DimFilter.layer(30, 70)
        val w = 0.7f * DimFilter.MAX_WARM_ALPHA
        val d = 0.3f
        for (p in listOf(0f, 0.5f, 1f)) {
            val expectedRed = (p * (1 - w) + 1f * w) * (1 - d)
            assertEquals(expectedRed, shade(l, p, l.red), 0.004f)
            val expectedBlue = (p * (1 - w) + DimFilter.WARM_BLUE / 255f * w) * (1 - d)
            assertEquals(expectedBlue, shade(l, p, l.blue), 0.004f)
        }
    }

    @Test
    fun neverAboveTouchLimit() {
        for (dim in 0..100 step 5) for (warm in 0..100 step 5) {
            val l = DimFilter.layer(dim, warm, 0.8f)
            assertTrue(l.alpha <= 0.8f + 1e-4f, "dim=$dim warm=$warm alpha=${l.alpha}")
        }
    }

    @Test
    fun warmthKeptWhenDimmingIsCapped() {
        val l = DimFilter.layer(100, 100, 0.8f)
        assertEquals(0.8f, l.alpha, 1e-4f)
        assertTrue(l.red > 0, "still warm")
    }

    @Test
    fun maxDim() {
        assertEquals(80, DimFilter.maxDimPercent(0.8f))
    }
}
