// SPDX-License-Identifier: GPL-3.0-or-later
//
// Adapted from granular-volume / Quiet Dial by Rzuss (GPL-3.0),
// https://github.com/Rzuss/granular-volume, .../audio/DynamicsProcessingStrategy.kt
// (pure gain block: all stages off, input gain as a flat dB scaler, control listener).
// High priority as in 32steps by nulldio (MIT), https://github.com/nulldio/32steps. See NOTICE.md.

package app.volume100.audio

import android.media.audiofx.DynamicsProcessing
import android.util.Log

/** Main effect: flat, uncoloured gain over the whole output mix. API 28+. */
class DynamicsProcessingEffect : AttenuationEffect {

    override val name = "DynamicsProcessing"
    override var onControlChanged: ((granted: Boolean) -> Unit)? = null
    private var dp: DynamicsProcessing? = null

    override fun initialize(): Boolean = try {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            /* channelCount */ 2,
            /* preEqInUse */ false, /* preEqBandCount */ 0,
            /* mbcInUse */ false, /* mbcBandCount */ 0,
            /* postEqInUse */ false, /* postEqBandCount */ 0,
            /* limiterInUse */ false,
        ).build()
        dp = DynamicsProcessing(AttenuationEffect.PRIORITY, AttenuationEffect.GLOBAL_SESSION, config).also {
            it.enabled = true
            it.setControlStatusListener { _, granted -> onControlChanged?.invoke(granted) }
        }
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "DynamicsProcessing not available: ${e.message}")
        false
    }

    override fun setGainDb(db: Float) {
        try {
            dp?.setInputGainAllChannelsTo(db.coerceAtMost(0f))
        } catch (e: RuntimeException) {
            Log.w(TAG, "setGainDb failed: ${e.message}")
        }
    }

    override fun hasControl(): Boolean = runCatching { dp?.hasControl() }.getOrNull() ?: false

    override fun release() {
        dp?.run { runCatching { enabled = false; release() } }
        dp = null
    }

    private companion object { const val TAG = "Volume100:DP" }
}
