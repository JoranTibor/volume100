// SPDX-License-Identifier: GPL-3.0-or-later
//
// Adapted from 32steps by nulldio (MIT), https://github.com/nulldio/32steps,
// VolumeAccessibilityService.kt (key filter for volume up/down, haptic tick, leave calls and
// ringing to the system, start the foreground service on connect). Copyright (c) 2026 32steps.
// See NOTICE.md and LICENSES/MIT-32steps.txt.

package app.volume100.service

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import app.volume100.Volume100App
import app.volume100.core.HoldRepeat
import app.volume100.settings.Prefs

/**
 * Optional accessibility service with two jobs, each switched on separately in the app:
 * 1. makes the hardware volume buttons move media volume in 1/2/5% steps;
 * 2. draws the "advanced dimming" layer (a trusted accessibility overlay that may also cover the
 *    status bar and notifications). Drawing needs no extra accessibility capability.
 *
 * Only reads the two volume keys; it does not read the screen or anything you type
 * (see res/xml/volume_key_service.xml: no event types, no window content).
 * Works while the screen is on. Calls and ringing are left to the system.
 */
class VolumeKeyService : AccessibilityService() {

    private val engine by lazy { (application as Volume100App).engine }
    private val dimmer by lazy { (application as Volume100App).dimmer }
    private val prefs by lazy { Prefs(this) }
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())

    // Holding a button keeps stepping until it is released. Android repeats held keys only after
    // the accessibility filter, so we never see those repeats and do the repeating ourselves.
    // The repeat speeds up the longer you hold (HoldRepeat in core).
    private var holdDelta = 0
    private var holdSteps = 0
    private var holdStartedAt = 0L
    private val holdRepeat = object : Runnable {
        override fun run() {
            if (holdDelta == 0) return
            holdSteps++
            engine.step(holdDelta * HoldRepeat.stepSize(prefs.keyStep, holdSteps))
            tick()
            val atEnd = engine.percent <= 0 || engine.percent >= 100
            // Safety net in case the release never arrives: stop at 0/100% or after 15 s.
            if (atEnd || SystemClock.uptimeMillis() - holdStartedAt > 15_000L) stopHold()
            else handler.postDelayed(this, HoldRepeat.intervalMs(holdSteps))
        }
    }

    private val showPanel = Runnable {
        if (!(application as Volume100App).uiVisible) VolumeService.start(this, VolumeService.ACTION_SHOW_KEY_PANEL)
    }

    private fun stopHold() {
        holdDelta = 0
        handler.removeCallbacks(holdRepeat)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        vibrator = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
        }.getOrNull()
        engine.start()
        dimmer.accessibilityContext = this // advanced dimming can now be drawn by this service
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        stopHold()
        handler.removeCallbacks(showPanel)
        dimmer.accessibilityContext = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        dimmer.accessibilityContext = null
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val delta = when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> +1
            KeyEvent.KEYCODE_VOLUME_DOWN -> -1
            else -> return false
        }
        // A release always ends a hold, even if the buttons were switched off meanwhile.
        if (event.action == KeyEvent.ACTION_UP && holdDelta != 0) { stopHold(); return true }
        if (!prefs.keysWanted || !isMediaContext()) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                engine.start()
                // Show our slider instead of the system volume popup (if the floating control is allowed).
                // A moment later, not at once: the screenshot shortcut (power + volume down) also
                // presses volume down, and Android takes the picture right away. Showing the bar
                // after SHOW_PANEL_DELAY_MS keeps it out of that screenshot.
                handler.removeCallbacks(showPanel)
                handler.postDelayed(showPanel, SHOW_PANEL_DELAY_MS)
                engine.step(delta * prefs.keyStep)
                tick()
                stopHold()
                holdDelta = delta
                holdSteps = 0
                holdStartedAt = SystemClock.uptimeMillis()
                handler.postDelayed(holdRepeat, HoldRepeat.FIRST_DELAY_MS)
            } // repeats (if a device sends them) are ignored: holdRepeat does the repeating
        }
        return true // consumed: the system volume popup does not appear
    }

    /** Leave the buttons to Android during calls and while the phone rings. */
    private fun isMediaContext(): Boolean {
        val am = getSystemService(AudioManager::class.java)
        return when (am.mode) {
            AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION,
            AudioManager.MODE_RINGTONE, AudioManager.MODE_CALL_SCREENING -> false
            else -> true
        }
    }

    /** Same choice as on the bar: Off / Soft / Normal (Volume100 settings). */
    private fun tick() {
        val effect = when (prefs.haptics) {
            Prefs.HAPTIC_OFF -> return
            Prefs.HAPTIC_NORMAL -> VibrationEffect.EFFECT_CLICK
            else -> VibrationEffect.EFFECT_TICK
        }
        runCatching { vibrator?.vibrate(VibrationEffect.createPredefined(effect)) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = stopHold()

    private companion object {
        const val SHOW_PANEL_DELAY_MS = 350L
    }
}
