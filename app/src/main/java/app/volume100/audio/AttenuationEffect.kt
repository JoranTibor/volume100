// SPDX-License-Identifier: GPL-3.0-only
// (GPL-3.0-only, not "or later": this file adapts code from granular-volume, which is licensed
// under GPL version 3 without the "or any later version" option. See NOTICE.md.)
//
// Adapted from granular-volume / Quiet Dial by Rzuss (GPL-3.0),
// https://github.com/Rzuss/granular-volume, android/app/src/main/java/com/granularvolume/audio/AudioEffectStrategy.kt
// (strategy interface with control tracking). See NOTICE.md.

package app.volume100.audio

/** A digital gain stage on the global output mix (audio session 0). */
interface AttenuationEffect {
    /** Short name for the device check screen. */
    val name: String

    /** @return true when the effect was created and enabled. */
    fun initialize(): Boolean

    /** Gain in dB, <= 0. Values below the effect's range are clamped by the implementation. */
    fun setGainDb(db: Float)

    /**
     * Android gives control of an effect to the newest owner with the highest priority. If another
     * app (for example an equalizer or the phone's own sound enhancer) takes it, our writes do nothing.
     */
    fun hasControl(): Boolean

    var onControlChanged: ((granted: Boolean) -> Unit)?

    fun release()

    companion object {
        const val GLOBAL_SESSION = 0

        /** 32steps uses the maximum priority; granular-volume found priority 0 can lose control. */
        const val PRIORITY = Int.MAX_VALUE
    }
}
