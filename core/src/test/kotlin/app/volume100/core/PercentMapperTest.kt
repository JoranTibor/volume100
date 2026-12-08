// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PercentMapperTest {

    // Uneven, made-up OEM-like table (absolute dB, index 0..15), coarser near the bottom.
    private val oemAbsolute = listOf(
        -758f, -58f, -52f, -47f, -42f, -38f, -34f, -30f, -27f,
        -24f, -21f, -18f, -15f, -10f, -5f, 0f,
    )

    private val curves = listOf(
        "synthetic15" to VolumeCurve.synthetic(15),
        "synthetic25" to VolumeCurve.synthetic(25),
        "oem15" to assertNotNull(VolumeCurve.fromAbsoluteDb(oemAbsolute)),
    )

    @Test
    fun zeroIsMuteAndHundredIsFullVolume() {
        for ((name, curve) in curves) {
            val m = PercentMapper(curve)
            assertEquals(0, m.map(0).systemIndex, name)
            val full = m.map(100)
            assertEquals(curve.maxIndex, full.systemIndex, name)
            assertEquals(0f, full.gainDb, name)
        }
    }

    @Test
    fun everyPercentIsLouderThanTheOneBelow() {
        for ((name, curve) in curves) {
            val m = PercentMapper(curve)
            var previous = Float.NEGATIVE_INFINITY
            for (p in 1..100) {
                val t = m.map(p)
                assertTrue(t.targetDb > previous, "$name: $p% (${t.targetDb}) not louder than ${p - 1}% ($previous)")
                previous = t.targetDb
            }
        }
    }

    @Test
    fun gainIsNeverPositiveAndAtMostOneHardwareGapAboveQuietZone() {
        for ((name, curve) in curves) {
            val m = PercentMapper(curve)
            for (p in 1..100) {
                val t = m.map(p)
                assertTrue(t.gainDb <= 0f, "$name: $p% has positive gain ${t.gainDb}")
                if (t.percent.toFloat() / 100 * curve.maxIndex >= 1f) {
                    val gap = curve.gapBelow(t.systemIndex)
                    assertTrue(-t.gainDb <= gap + 1e-3f, "$name: $p% gain ${t.gainDb} exceeds gap $gap")
                }
            }
        }
    }

    @Test
    fun hardwareStepsNeedNoExtraGain() {
        val m = PercentMapper(VolumeCurve.synthetic(15))
        for (p in listOf(20, 40, 60, 80, 100)) {
            val t = m.map(p)
            assertEquals(p * 15 / 100, t.systemIndex)
            assertTrue(abs(t.gainDb) < 1e-4f, "$p% gain ${t.gainDb}")
        }
    }

    @Test
    fun onePercentReachesBelowLowestHardwareStep() {
        val curve = VolumeCurve.synthetic(15)
        val t = PercentMapper(curve).map(1)
        assertEquals(1, t.systemIndex)
        assertTrue(t.targetDb < curve.dbAt(1) - 10f, "1% should be clearly below the lowest step")
    }

    @Test
    fun percentForIndexRoundTrips() {
        val m = PercentMapper(VolumeCurve.synthetic(15))
        for (i in 0..15) {
            val p = m.percentForIndex(i)
            assertEquals(i, m.map(p).systemIndex, "index $i -> $p%")
        }
    }

    @Test
    fun unusableDeviceDataIsRejected() {
        assertNull(VolumeCurve.fromAbsoluteDb(listOf(0f)))
        assertNull(VolumeCurve.fromAbsoluteDb(listOf(-758f, Float.NaN)))
        assertNull(VolumeCurve.fromAbsoluteDb(List(16) { 0f }))
    }

    @Test
    fun glitchesInDeviceDataAreSmoothed() {
        val glitchy = listOf(-758f, -40f, -42f, -30f, -20f, 0f)
        val curve = assertNotNull(VolumeCurve.fromAbsoluteDb(glitchy))
        val list = curve.asList().drop(1)
        assertEquals(list.sorted(), list)
    }
}
