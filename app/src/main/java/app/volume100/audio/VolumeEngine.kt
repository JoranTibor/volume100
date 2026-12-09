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
import app.volume100.core.AppMix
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
    /** Mixer per app switched on in the settings. */
    val mixerOn: Boolean = false,
    /** Package names of apps that announced an open audio session right now (oldest first). */
    val activeApps: List<String> = emptyList(),
    /** Extra quiet range for the current output, dB (0, 12 or 24). */
    val quietExtraDb: Int = 0,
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
    /**
     * Every audio session a media app announced (official route), insertion order = age. In mode
     * "per app", or with the mixer on, each one gets its own effect; otherwise we only remember it,
     * so switching the mixer or the mode on later works without restarting the music.
     */
    private val sessions = linkedMapOf<Int, Session>()
    private var mode = prefs.effectMode
    private var mixerOn = prefs.mixerOn
    /** Gain of the main volume right now (the part below the hardware step). */
    private var mainDb = 0f
    private var curve = curveReader.read(stream)
    private var mapper = mapperFor(curve)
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
        mixerOn = prefs.mixerOn
        if (mode == Prefs.MODE_GLOBAL) effect = createEffect(AttenuationEffect.GLOBAL_SESSION)
        percent = prefs.lastPercent.coerceAtLeast(0)
        recheckDevice()
        appContext.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        audioManager.registerAudioDeviceCallback(deviceCallback, handler)
    }

    /**
     * Re-reads the curve for the current output. Android remembers the hardware step per output
     * itself; we remember the exact percentage per output (headphones, each Bluetooth device). That
     * percentage comes back only when it still belongs to the step Android chose, so switching
     * output is never louder than Android would make it. Otherwise follows the system volume.
     */
    fun recheckDevice() {
        curve = curveReader.read(stream)
        mapper = mapperFor(curve)
        val index = audioManager.getStreamVolume(stream)
        val saved = prefs.devicePercent(curve.deviceKey)
        if (saved > 0 && saved != percent && mapper.map(saved).systemIndex == index) {
            percent = saved
            prefs.lastPercent = saved
        }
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

    /**
     * The quiet zone below the lowest hardware step: one hardware gap by default, plus the extra
     * range the user chose for this output ("Lowest volume": Normal / Quieter / Quietest).
     */
    private fun mapperFor(c: DeviceCurveReader.Result) =
        PercentMapper(c.curve, c.curve.gapBelow(2) + prefs.quietExtraDb(c.deviceKey))

    /** Make the bottom of the scale quieter for the current output. Same percentage, re-applied. */
    fun setQuietExtra(db: Int) {
        prefs.setQuietExtraDb(curve.deviceKey, db)
        mapper = mapperFor(curve)
        if (started) setPercent(percent) else notifyListeners()
    }

    /** Switch between "global" and "per app". Restarts the effects; the volume stays the same. */
    fun setMode(newMode: String) {
        prefs.effectMode = newMode
        if (!started) { mode = newMode; return }
        val keep = percent
        releaseEffects()
        mode = newMode
        if (mode == Prefs.MODE_GLOBAL) effect = createEffect(AttenuationEffect.GLOBAL_SESSION)
        refreshSessionEffects()
        setPercent(keep)
    }

    /**
     * Mixer per app on or off. With the mixer on, every announced app gets its own slider on top of
     * the main volume (in both modes). Off: all apps follow the main volume again.
     */
    fun setMixer(on: Boolean) {
        prefs.mixerOn = on
        mixerOn = on
        if (!started) return
        refreshSessionEffects()
        applyGain(mainDb)
        notifyListeners()
    }

    /** Mixer level of one app, 0..100 (100 = same as the main volume). Remembered per app. */
    fun setAppLevel(packageName: String, level: Int) {
        prefs.setAppLevel(packageName, level)
        if (!started) return
        sessions.values.filter { it.packageName == packageName }.forEach { it.effect?.setGainDb(sessionGainDb(it.packageName)) }
        notifyListeners()
    }

    /** Effects are needed on app sessions in mode "per app" and whenever the mixer is on. */
    private fun sessionsNeedEffects() = mode == Prefs.MODE_PER_APP || mixerOn

    /** Creates or releases the per-session effects to match the current mode and mixer setting. */
    private fun refreshSessionEffects() {
        val need = started && sessionsNeedEffects()
        sessions.forEach { (id, session) ->
            if (need && session.effect == null) {
                session.effect = createEffect(id)?.also { it.setGainDb(sessionGainDb(session.packageName)) }
            } else if (!need) {
                session.effect?.release()
                session.effect = null
            }
        }
    }

    /**
     * Gain for one app's session. Mode "per app": the main volume's gain plus the app's mixer level.
     * Mode "global": the main volume is already on the whole mix, so only the app's mixer level.
     */
    private fun sessionGainDb(packageName: String): Float {
        val appDb = if (mixerOn) AppMix.gainDb(prefs.appLevel(packageName)) else 0f
        return if (mode == Prefs.MODE_PER_APP) AppMix.combine(mainDb, appDb) else appDb
    }

    /**
     * A media app opened an audio session (ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION). Any app can send
     * this broadcast, so we only accept announcements that name a package and keep at most
     * [MAX_SESSIONS] effects (oldest dropped first). Suggested by the privacy review, 8 Dec 2026.
     */
    fun attachSession(sessionId: Int, packageName: String?) {
        if (!started || sessionId <= 0 || sessions.containsKey(sessionId)) return
        if (packageName.isNullOrBlank()) return
        while (sessions.size >= MAX_SESSIONS) {
            val oldest = sessions.keys.first()
            sessions.remove(oldest)?.effect?.release()
        }
        val session = Session(packageName)
        sessions[sessionId] = session
        if (sessionsNeedEffects()) {
            session.effect = createEffect(sessionId)?.also { it.setGainDb(sessionGainDb(packageName)) }
        }
        notifyListeners()
    }

    fun detachSession(sessionId: Int) {
        sessions.remove(sessionId)?.effect?.release()
        notifyListeners()
    }

    private fun createEffect(session: Int): AttenuationEffect? =
        listOf(DynamicsProcessingEffect(session), EqualizerEffect(session))
            .firstOrNull { it.initialize() }
            ?.also { it.onControlChanged = { handler.post { notifyListeners() } } }

    private fun applyGain(db: Float) {
        mainDb = db
        effect?.setGainDb(db)
        sessions.values.forEach { s -> s.effect?.setGainDb(sessionGainDb(s.packageName)) }
    }

    private fun releaseEffects() {
        effect?.release()
        effect = null
        sessions.values.forEach { it.effect?.release(); it.effect = null }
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
        prefs.setDevicePercent(curve.deviceKey, percent)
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
        sessions.clear()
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
            mode == Prefs.MODE_PER_APP && started -> "per app (${sessionEffectCount()} apps)"
            else -> effect?.name?.let { "$it (global)" + if (mixerOn && started) " + mixer (${sessionEffectCount()} apps)" else "" }
        },
        effectHasControl = if (mode == Prefs.MODE_PER_APP) sessions.values.all { it.effect?.hasControl() ?: true }
            else effect?.hasControl() ?: false,
        mode = mode,
        mixerOn = mixerOn,
        activeApps = sessions.values.map { it.packageName }.distinct(),
        quietExtraDb = prefs.quietExtraDb(curve.deviceKey),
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
        prefs.setDevicePercent(curve.deviceKey, p)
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

    private fun sessionEffectCount() = sessions.values.count { it.effect != null }

    /** One announced audio session: which app, and our effect on it (if one is needed now). */
    private class Session(val packageName: String, var effect: AttenuationEffect? = null)

    private companion object {
        const val MAX_SESSIONS = 32
    }

    private fun notifyListeners() {
        val s = state()
        listeners.toList().forEach { it(s) }
    }
}
