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
    val mode: String,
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

    /** Mode "global": one effect on all audio (session 0). */
    private var effect: AttenuationEffect? = null
    /** Mode "per app": one effect per media session that an app announced (official route). */
    private val sessionEffects = linkedMapOf<Int, AttenuationEffect>() // insertion order = age
    private var mode = prefs.effectMode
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
        mode = prefs.effectMode
        if (mode == Prefs.MODE_GLOBAL) effect = createEffect(AttenuationEffect.GLOBAL_SESSION)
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
            applyGain(mapper.map(percent).gainDb)
            notifyListeners()
        } else if (percent > 0 && effectActive() && safeStopIndex(percent) == index) {
            // We lowered the step ourselves when we were stopped (see stop()); go back to the exact level.
            setPercent(percent)
        } else {
            followSystemIndex(index)
        }
    }

    fun step(delta: Int) = setPercent(percent + delta)

    /** Switch between "global" and "per app". Restarts the effects; the volume stays the same. */
    fun setMode(newMode: String) {
        prefs.effectMode = newMode
        if (!started) { mode = newMode; return }
        val keep = percent
        releaseEffects()
        mode = newMode
        if (mode == Prefs.MODE_GLOBAL) effect = createEffect(AttenuationEffect.GLOBAL_SESSION)
        setPercent(keep)
    }

    /**
     * A media app opened an audio session (ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION). Any app can send
     * this broadcast, so we only accept announcements that name a package and keep at most
     * [MAX_SESSIONS] effects (oldest dropped first). Suggested by the privacy review, 8 Dec 2026.
     */
    fun attachSession(sessionId: Int, packageName: String?) {
        if (!started || mode != Prefs.MODE_PER_APP || sessionId <= 0 || sessionEffects.containsKey(sessionId)) return
        if (packageName.isNullOrBlank()) return
        while (sessionEffects.size >= MAX_SESSIONS) {
            val oldest = sessionEffects.keys.first()
            sessionEffects.remove(oldest)?.release()
        }
        createEffect(sessionId)?.let {
            sessionEffects[sessionId] = it
            it.setGainDb(mapper.map(percent).gainDb)
            notifyListeners()
        }
    }

    fun detachSession(sessionId: Int) {
        sessionEffects.remove(sessionId)?.release()
        notifyListeners()
    }

    private fun createEffect(session: Int): AttenuationEffect? =
        listOf(DynamicsProcessingEffect(session), EqualizerEffect(session))
            .firstOrNull { it.initialize() }
            ?.also { it.onControlChanged = { handler.post { notifyListeners() } } }

    private fun applyGain(db: Float) {
        effect?.setGainDb(db)
        sessionEffects.values.forEach { it.setGainDb(db) }
    }

    private fun releaseEffects() {
        effect?.release()
        effect = null
        sessionEffects.values.forEach { it.release() }
        sessionEffects.clear()
    }

    fun setPercent(value: Int) {
        val target = mapper.map(value)
        val currentIndex = audioManager.getStreamVolume(stream)
        // Order matters to avoid a loud blip: never pass through a state louder than both the
        // start and the end. Going up: lower the gain first, then raise the index.
        // Going down: lower the index first, then raise the gain.
        if (target.systemIndex > currentIndex) {
            applyGain(target.gainDb)
            setIndex(target.systemIndex)
        } else {
            setIndex(target.systemIndex)
            applyGain(target.gainDb)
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
        if (mapper.map(percent).gainDb < 0f) setIndex(safeStopIndex(percent))
        started = false
        handler.removeCallbacks(recheckRunnable)
        appContext.contentResolver.unregisterContentObserver(observer)
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        releaseEffects()
        notifyListeners()
    }

    /** Highest hardware step that is not louder than [p] (used when the effect goes away). */
    private fun safeStopIndex(p: Int): Int {
        val target = mapper.map(p)
        if (target.systemIndex <= 1) return target.systemIndex
        return (target.systemIndex downTo 1).firstOrNull { curve.curve.dbAt(it) <= target.targetDb } ?: 1
    }

    private fun effectActive() = effect != null // only the global effect is there at once; per-app effects arrive later

    fun state(): EngineState = EngineState(
        percent = percent,
        target = mapper.map(percent),
        effectName = when {
            mode == Prefs.MODE_PER_APP && started -> "per app (${sessionEffects.size} apps)"
            else -> effect?.name?.let { "$it (global)" }
        },
        effectHasControl = if (mode == Prefs.MODE_PER_APP) sessionEffects.values.all { it.hasControl() }
            else effect?.hasControl() ?: false,
        mode = mode,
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
        applyGain(mapper.map(p).gainDb)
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

    private companion object {
        const val MAX_SESSIONS = 32
    }

    private fun notifyListeners() {
        val s = state()
        listeners.toList().forEach { it(s) }
    }
}
