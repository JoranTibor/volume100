// SPDX-License-Identifier: GPL-3.0-or-later
//
// Structure (system index + effect gain, observing outside volume changes through a
// ContentObserver on Settings.System) follows 32steps by nulldio (MIT),
// https://github.com/nulldio/32steps, VolumeController.kt. Copyright (c) 2026 32steps.
// Rewritten; see NOTICE.md and LICENSES/MIT-32steps.txt.

package app.volume100.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.volume100.core.PercentMapper
import app.volume100.core.VolumeTarget

/** Snapshot for the UI and the device check. */
data class EngineState(
    val percent: Int,
    val target: VolumeTarget,
    val effectName: String?,
    val effectHasControl: Boolean,
    val curve: DeviceCurveReader.Result,
)

/**
 * Turns "set media volume to N%" into one hardware index plus a digital gain.
 * All calls on the main thread.
 */
class VolumeEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val stream = AudioManager.STREAM_MUSIC
    private val handler = Handler(Looper.getMainLooper())
    private val curveReader = DeviceCurveReader(audioManager)

    private var effect: AttenuationEffect? = null
    private var curve = curveReader.read(stream)
    private var mapper = PercentMapper(curve.curve)
    private var lastIndexWeSet = -1
    private var started = false

    var percent: Int = 0
        private set

    private val listeners = mutableListOf<(EngineState) -> Unit>()

    fun addListener(l: (EngineState) -> Unit) { listeners += l; l(state()) }
    fun removeListener(l: (EngineState) -> Unit) { listeners -= l }

    fun start() {
        if (started) return
        started = true
        effect = listOf(DynamicsProcessingEffect(), EqualizerEffect())
            .firstOrNull { it.initialize() }
            ?.also { it.onControlChanged = { handler.post { notifyListeners() } } }
        recheckDevice()
        appContext.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
    }

    /** Re-reads the curve (call after switching speaker/headphones) and follows the current system volume. */
    fun recheckDevice() {
        curve = curveReader.read(stream)
        mapper = PercentMapper(curve.curve)
        followSystemIndex(audioManager.getStreamVolume(stream))
    }

    fun step(delta: Int) = setPercent(percent + delta)

    fun setPercent(value: Int) {
        val target = mapper.map(value)
        val currentIndex = audioManager.getStreamVolume(stream)
        // Order matters to avoid a loud blip: never pass through a state louder than both the
        // start and the end. Going up: lower the gain first, then raise the index.
        // Going down: lower the index first, then raise the gain.
        if (target.systemIndex > currentIndex) {
            effect?.setGainDb(target.gainDb)
            setIndex(target.systemIndex)
        } else {
            setIndex(target.systemIndex)
            effect?.setGainDb(target.gainDb)
        }
        percent = target.percent
        notifyListeners()
    }

    fun stop() {
        if (!started) return
        started = false
        appContext.contentResolver.unregisterContentObserver(observer)
        effect?.release()
        effect = null
    }

    fun state(): EngineState = EngineState(
        percent = percent,
        target = mapper.map(percent),
        effectName = effect?.name,
        effectHasControl = effect?.hasControl() ?: false,
        curve = curve,
    )

    private fun setIndex(index: Int) {
        if (audioManager.getStreamVolume(stream) == index) { lastIndexWeSet = index; return }
        lastIndexWeSet = index
        audioManager.setStreamVolume(stream, index, 0) // flag 0: no system volume popup
    }

    /** Someone else changed the volume (system slider, other app): follow it, keep their index. */
    private fun followSystemIndex(index: Int) {
        lastIndexWeSet = index
        val p = mapper.percentForIndex(index)
        effect?.setGainDb(mapper.map(p).gainDb)
        percent = p
        notifyListeners()
    }

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            val index = audioManager.getStreamVolume(stream)
            if (index != lastIndexWeSet) followSystemIndex(index)
        }
    }

    private fun notifyListeners() {
        val s = state()
        listeners.forEach { it(s) }
    }
}
