// SPDX-License-Identifier: GPL-3.0-only
// (GPL-3.0-only, not "or later": this file adapts code from granular-volume, which is licensed
// under GPL version 3 without the "or any later version" option. See NOTICE.md.)
//
// Adapted from granular-volume / Quiet Dial by Rzuss (GPL-3.0),
// https://github.com/Rzuss/granular-volume, .../audio/DynamicsProcessingStrategy.kt
// (pure gain block: all stages off, input gain as a flat dB scaler, control listener).
// High priority as in 32steps by nulldio (MIT), https://github.com/nulldio/32steps. See NOTICE.md.

package app.volume100.audio

import android.media.audiofx.DynamicsProcessing
import android.util.Log

/** Main effect: flat, uncoloured gain, on the whole output mix (session 0) or on one app's session. API 28+. */
class DynamicsProcessingEffect(private val session: Int = AttenuationEffect.GLOBAL_SESSION) : AttenuationEffect {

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
        dp = DynamicsProcessing(AttenuationEffect.PRIORITY, session, config).also {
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
