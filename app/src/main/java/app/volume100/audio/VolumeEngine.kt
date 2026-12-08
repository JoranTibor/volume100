// SPDX-License-Identifier: GPL-3.0-or-later
//
// Structure (system index + effect gain, observing outside volume changes through a
// ContentObserver on Settings.System) follows 32steps by nulldio (MIT),
// https://github.com/nulldio/32steps, VolumeController.kt. Copyright (c) 2026 32steps.
// Rewritten; see NOTICE.md and LICENSES/MIT-32steps.txt.
// "Never louder when stopping" follows the safety rule of granular-volume by Rzuss (GPL-3.0).

package app.volume100.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.volume100.core.PercentMapper
import app.volume100.core.VolumeTarget
import app.volume100.settings.Prefs

/** Snapshot for the UI, the notification, the tile and the device check. */
data class EngineState(
    val percent: Int,
    val target: VolumeTarget,
    val effectName: String?,
    val effectHasControl: Boolean,
    val curve: DeviceCurveReader.Result,
    val running: Boolean,
)

/**
 * Turns "set media volume to N%" into one hardware index plus a digital gain.
 * One instance per process (see Volume100App). All calls on the main thread.
 */
class VolumeEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val stream = AudioManager.STREAM_MUSIC
    private val handler = Handler(Looper.getMainLooper())
    private val curveReader = DeviceCurveReader(audioManager)
    private val prefs = Prefs(appContext)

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

    /** Safe to call more than once. Restores the last percentage if the hardware step still matches. */
    fun start() {
        if (started) return
        started = true
        effect = listOf(DynamicsProcessingEffect(), EqualizerEffect())
            .firstOrNull { it.initialize() }
            ?.also { it.onControlChanged = { handler.post { notifyListeners() } } }
        percent = prefs.lastPercent.coerceAtLeast(0)
        recheckDevice()
        appContext.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
    }

    /**
     * Re-reads the curve for the current output. Keeps the chosen percentage when it still belongs
     * to the current hardware step; otherwise follows whatever the system volume is now.
     */
    fun recheckDevice() {
        curve = curveReader.read(stream)
        mapper = PercentMapper(curve.curve)
        val index = audioManager.getStreamVolume(stream)
        if (percent > 0 && mapper.map(percent).systemIndex == index) {
            lastIndexWeSet = index
            effect?.setGainDb(mapper.map(percent).gainDb)
            notifyListeners()
        } else {
            followSystemIndex(index)
        }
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
        prefs.lastPercent = percent
        notifyListeners()
    }

    /**
     * Releases the effect. Before that, moves to the highest hardware step that is not louder than
     * the current level, so stopping never makes the sound louder (except in the quiet zone below
     * the lowest step, where the lowest step is the best we can do without muting).
     */
    fun stop() {
        if (!started) return
        val target = mapper.map(percent)
        if (target.gainDb < 0f && target.systemIndex > 1) {
            val safeIndex = (target.systemIndex downTo 1)
                .firstOrNull { curve.curve.dbAt(it) <= target.targetDb } ?: 1
            setIndex(safeIndex)
        }
        started = false
        handler.removeCallbacks(recheckRunnable)
        appContext.contentResolver.unregisterContentObserver(observer)
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        effect?.release()
        effect = null
        notifyListeners()
    }

    fun state(): EngineState = EngineState(
        percent = percent,
        target = mapper.map(percent),
        effectName = effect?.name,
        effectHasControl = effect?.hasControl() ?: false,
        curve = curve,
        running = started,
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
        prefs.lastPercent = p
        notifyListeners()
    }

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            val index = audioManager.getStreamVolume(stream)
            if (index != lastIndexWeSet) followSystemIndex(index)
        }
    }

    /** Speaker <-> headphones <-> Bluetooth: each output has its own curve and its own volume. */
    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = scheduleRecheck()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = scheduleRecheck()
    }

    // Routing settles a moment after the device appears, so wait briefly before reading.
    private val recheckRunnable = Runnable { if (started) recheckDevice() }

    private fun scheduleRecheck() {
        handler.removeCallbacks(recheckRunnable)
        handler.postDelayed(recheckRunnable, 700)
    }

    private fun notifyListeners() {
        val s = state()
        listeners.toList().forEach { it(s) }
    }
}
