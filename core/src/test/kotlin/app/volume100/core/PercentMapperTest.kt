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

    // Real data: Motorola Edge 50 Fusion (cuscoi), Android 16, media stream, Bluetooth A2DP output,
    // read with AudioManager.getStreamVolumeDb on 2026-12-08.
    private val motorolaEdge50Fusion = listOf(
        Float.NEGATIVE_INFINITY, -58.0f, -52.2f, -46.3f, -41.7f, -37.0f, -32.7f, -29.2f,
        -25.5f, -21.7f, -18.3f, -14.3f, -10.5f, -7.5f, -4.0f, 0.0f,
    )

    private val curves = listOf(
        "motorolaEdge50Fusion" to assertNotNull(VolumeCurve.fromAbsoluteDb(motorolaEdge50Fusion)),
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
        for ((name, curve) in curves) {
            val t = PercentMapper(curve).map(1)
            assertEquals(1, t.systemIndex, name)
            // The quiet zone continues the slope between step 1 and 2 below step 1.
            val expected = curve.dbAt(1) - (1f - curve.maxIndex / 100f) * curve.gapBelow(2)
            assertTrue(abs(t.targetDb - expected) < 1e-3f, "$name: 1% = ${t.targetDb}, expected $expected")
            assertTrue(t.targetDb < curve.dbAt(1) - 3f, "$name: 1% should be audibly below the lowest step")
        }
    }

    @Test
    fun stepsAreEvenOnTheMotorola() {
        val m = PercentMapper(assertNotNull(VolumeCurve.fromAbsoluteDb(motorolaEdge50Fusion)))
        val steps = (2..100).map { m.map(it).targetDb - m.map(it - 1).targetDb }
        // Measured curve is roughly 3.5-5.8 dB per hardware step, so 1% is 0.45-0.9 dB everywhere,
        // including the quiet zone below the lowest hardware step.
        assertTrue(steps.min() > 0.4f, "smallest 1% step ${steps.min()} dB")
        assertTrue(steps.max() < 1.0f, "largest 1% step ${steps.max()} dB")
    }

    @Test
    fun deeperQuietZoneCanBeChosen() {
        val curve = VolumeCurve.synthetic(15)
        val t = PercentMapper(curve, quietRangeDb = 18f).map(1)
        assertTrue(t.targetDb < curve.dbAt(1) - 15f)
    }

    @Test
    fun quieterLowestVolumeOnlyChangesTheQuietZone() {
        // "Lowest volume: Quieter / Quietest" adds 12 or 24 dB below the lowest step; from the
        // lowest hardware step upwards nothing changes, and 1% only gets quieter, never louder.
        val curve = VolumeCurve.synthetic(15)
        val normal = PercentMapper(curve)
        for (extra in listOf(12f, 24f)) {
            val quiet = PercentMapper(curve, curve.gapBelow(2) + extra)
            assertTrue(quiet.map(1).targetDb <= normal.map(1).targetDb - 0.8f * extra)
            for (p in 7..100) assertEquals(normal.map(p), quiet.map(p), "p=$p extra=$extra")
            for (p in 1..6) assertTrue(quiet.map(p).targetDb <= normal.map(p).targetDb)
        }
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
