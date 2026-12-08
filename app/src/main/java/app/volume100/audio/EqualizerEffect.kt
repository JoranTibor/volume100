// SPDX-License-Identifier: GPL-3.0-or-later
//
// Adapted from 32steps by nulldio (MIT), https://github.com/nulldio/32steps,
// app/src/main/java/com/thirtytwo/steps/VolumeController.kt (applyEqGain: same level on every
// band, clamped to the band range). Copyright (c) 2026 32steps. See NOTICE.md and LICENSES/MIT-32steps.txt.

package app.volume100.audio

import android.media.audiofx.Equalizer
import android.util.Log
import kotlin.math.roundToInt

/**
 * Fallback when DynamicsProcessing is missing. Range is limited by the device (often about -15 dB),
 * so the quiet zone below the lowest hardware step may be shallower.
 */
class EqualizerEffect(private val session: Int = AttenuationEffect.GLOBAL_SESSION) : AttenuationEffect {

    override val name = "Equalizer"
    override var onControlChanged: ((granted: Boolean) -> Unit)? = null
    private var eq: Equalizer? = null

    override fun initialize(): Boolean = try {
        eq = Equalizer(AttenuationEffect.PRIORITY, session).also {
            it.enabled = true
            it.setControlStatusListener { _, granted -> onControlChanged?.invoke(granted) }
        }
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "Equalizer not available: ${e.message}")
        false
    }

    override fun setGainDb(db: Float) {
        val e = eq ?: return
        try {
            val range = e.bandLevelRange // millibel
            val mb = (db.coerceAtMost(0f) * 100).roundToInt().coerceIn(range[0].toInt(), range[1].toInt())
            for (band in 0 until e.numberOfBands) e.setBandLevel(band.toShort(), mb.toShort())
        } catch (ex: RuntimeException) {
            Log.w(TAG, "setGainDb failed: ${ex.message}")
        }
    }

    override fun hasControl(): Boolean = runCatching { eq?.hasControl() }.getOrNull() ?: false

    override fun release() {
        eq?.run { runCatching { enabled = false; release() } }
        eq = null
    }

    private companion object { const val TAG = "Volume100:EQ" }
}
