// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.volume100.Volume100App
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs

/**
 * DEBUG BUILDS ONLY: test hooks for automated stress tests over adb. Examples:
 *   adb shell am broadcast -a app.volume100.debug.COMMAND -p app.volume100 --es cmd percent --ei value 37
 *   ... --es cmd sweep --ei cycles 5 --ei delayMs 20
 *   ... --es cmd service --es value on|off      ... --es cmd overlay --es value on|off
 *   ... --es cmd mode --es value global|per_app ... --es cmd keys --es value on|off --ei step 2
 *   ... --es cmd dim --es value on|off --ei level 60 --ei warm 30 --es keepOn true|false
 *   ... --es cmd dimadv --es value on|off            (advanced dimming; needs the accessibility service)
 *   ... --es cmd schedule --es value on|off --ei start 1380 --ei end 300   (minutes after midnight)
 *   ... --es cmd timer --ei minutes 2 --es value off|on|cancel   (dimmer off/on after N minutes)
 *   ... --es cmd sleep --ei seconds 90 --ei fade 30   (sleep timer; --es value cancel to stop)
 *   ... --es cmd keepon --es value on|off      (keep the screen on, with or without the dimmer)
 *   ... --es cmd mixer --es value on|off      ... --es cmd applevel --es pkg com.example.player --ei value 40
 *   ... --es cmd session --ei id 1234 --es pkg com.example.player --es value open|close   (fake announcement)
 *   ... --es cmd state
 * Results are written to logcat with tag Volume100Debug.
 */
class DebugCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as Volume100App
        val engine = app.engine
        val prefs = Prefs(context)
        val value = intent.getStringExtra("value")
        engine.start()
        when (intent.getStringExtra("cmd")) {
            "percent" -> engine.setPercent(intent.getIntExtra("value", engine.percent))
            "step" -> engine.step(intent.getIntExtra("value", 1))
            "sweep" -> sweep(context, intent.getIntExtra("cycles", 1), intent.getIntExtra("delayMs", 20).toLong())
            "service" -> if (value == "on") {
                prefs.serviceWanted = true
                if (!VolumeService.start(context)) Log.w(TAG, "service start refused by Android (app not in foreground?)")
            } else {
                prefs.serviceWanted = false
                VolumeService.stop(context)
            }
            "overlay" -> {
                prefs.overlayWanted = value == "on"
                VolumeService.start(context, VolumeService.ACTION_REFRESH_OVERLAY)
            }
            "panel" -> VolumeService.start(context, VolumeService.ACTION_SHOW_PANEL)
            // Opens the bar as if a volume button was pressed; value = normal/right/left sets the option first.
            "keypanel" -> {
                value?.let { prefs.keyBarSide = it }
                VolumeService.start(context, VolumeService.ACTION_SHOW_KEY_PANEL)
            }
            "mode" -> engine.setMode(value ?: Prefs.MODE_GLOBAL)
            "keys" -> {
                prefs.keysWanted = value == "on"
                prefs.keyStep = intent.getIntExtra("step", prefs.keyStep)
            }
            "dim" -> {
                if (intent.hasExtra("level")) prefs.dimLevel = intent.getIntExtra("level", prefs.dimLevel)
                if (intent.hasExtra("warm")) prefs.warmLevel = intent.getIntExtra("warm", prefs.warmLevel)
                intent.getStringExtra("keepOn")?.let { prefs.keepScreenOn = it == "true" }
                when (value) {
                    "on" -> VolumeService.start(context, VolumeService.ACTION_DIM_ON)
                    "off" -> VolumeService.start(context, VolumeService.ACTION_DIM_OFF)
                    else -> VolumeService.start(context, VolumeService.ACTION_DIM_REFRESH)
                }
            }
            "dimadv" -> {
                prefs.dimAdvanced = value == "on"
                app.dimmer.refresh()
            }
            "schedule" -> {
                if (intent.hasExtra("start")) prefs.dimScheduleStart = intent.getIntExtra("start", 0)
                if (intent.hasExtra("end")) prefs.dimScheduleEnd = intent.getIntExtra("end", 0)
                prefs.dimScheduleOn = value == "on"
                VolumeService.start(context, VolumeService.ACTION_DIM_SCHEDULE_CHANGED)
            }
            "timer" -> {
                if (value == "cancel") prefs.dimTimerAt = 0L else {
                    prefs.dimTimerTurnsOn = value == "on"
                    prefs.dimTimerAt = System.currentTimeMillis() + intent.getIntExtra("minutes", 1) * 60_000L
                }
                VolumeService.start(context, VolumeService.ACTION_DIM_SCHEDULE_CHANGED)
            }
            "sleep" -> if (value == "cancel") {
                VolumeService.start(context, VolumeService.ACTION_SLEEP_CANCEL)
            } else {
                if (intent.hasExtra("fade")) prefs.sleepFadeSeconds = intent.getIntExtra("fade", 30)
                prefs.sleepAt = System.currentTimeMillis() + intent.getIntExtra("seconds", 60) * 1000L
                context.startForegroundService(
                    Intent(context, VolumeService::class.java).setAction(VolumeService.ACTION_SLEEP_EXTEND)
                        .putExtra(VolumeService.EXTRA_MINUTES, 0),
                )
            }
            "keepon" -> {
                prefs.keepScreenOn = value == "on"
                VolumeService.start(context, VolumeService.ACTION_KEEP_AWAKE)
            }
            "mixer" -> engine.setMixer(value == "on")
            "applevel" -> intent.getStringExtra("pkg")?.let { engine.setAppLevel(it, intent.getIntExtra("value", 100)) }
            "session" -> {
                val id = intent.getIntExtra("id", -1)
                if (value == "close") engine.detachSession(id) else engine.attachSession(id, intent.getStringExtra("pkg"))
            }
            "state" -> Unit
            else -> Log.w(TAG, "unknown cmd")
        }
        logState(context)
    }

    /** 0 -> 100 -> 0 in 1% steps, [cycles] times, then logs the state. */
    private fun sweep(context: Context, cycles: Int, delayMs: Long) {
        val engine = (context.applicationContext as Volume100App).engine
        val handler = Handler(Looper.getMainLooper())
        val sequence = (0 until cycles).flatMap { (0..100).toList() + (99 downTo 0).toList() }
        sequence.forEachIndexed { i, p -> handler.postDelayed({ engine.setPercent(p) }, i * delayMs) }
        handler.postDelayed({ Log.i(TAG, "sweep done: ${sequence.size} steps"); logState(context) }, sequence.size * delayMs + 50)
    }

    private fun logState(context: Context) {
        val s = (context.applicationContext as Volume100App).engine.state()
        val am = context.getSystemService(AudioManager::class.java)
        Log.i(
            TAG,
            "state percent=${s.percent} wantIndex=${s.target.systemIndex} realIndex=${am.getStreamVolume(AudioManager.STREAM_MUSIC)} " +
                "gainDb=${"%.2f".format(s.target.gainDb)} effect=${s.effectName} control=${s.effectHasControl} " +
                "mode=${s.mode} running=${s.running} service=${VolumeService.isRunning} " +
                "dim=${(context.applicationContext as Volume100App).dimmer.isShowing} dimLevel=${Prefs(context).dimLevel} " +
                "warm=${Prefs(context).warmLevel} maxDim=${(context.applicationContext as Volume100App).dimmer.maxDimPercent} " +
                "advanced=${Prefs(context).dimAdvanced}/${(context.applicationContext as Volume100App).dimmer.advancedActive} " +
                "schedule=${Prefs(context).dimScheduleOn}:${Prefs(context).dimScheduleStart}-${Prefs(context).dimScheduleEnd} " +
                "timerAt=${Prefs(context).dimTimerAt} timerOn=${Prefs(context).dimTimerTurnsOn} " +
                "sleepAt=${Prefs(context).sleepAt} fade=${Prefs(context).sleepFadeSeconds} " +
                "output=${s.curve.deviceKey} saved=${Prefs(context).devicePercent(s.curve.deviceKey)} " +
                "mixer=${s.mixerOn} apps=${s.activeApps.joinToString(",") { "$it:${Prefs(context).appLevel(it)}" }}",
        )
    }

    private companion object { const val TAG = "Volume100Debug" }
}
