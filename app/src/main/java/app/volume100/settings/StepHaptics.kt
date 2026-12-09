// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.settings

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * One vibration per 1% step, as chosen in the app (Off / Soft / Normal). "Soft" uses Android's
 * SEGMENT_FREQUENT_TICK (Android 14+), which Google describes for "individual percentages" and
 * expects to be very soft. At 0% and 100% a clearer tick, so you feel the end. Android's own
 * "touch feedback" setting still applies on top of this.
 */
object StepHaptics {
    fun step(view: View, prefs: Prefs, percent: Int) {
        val mode = prefs.haptics
        if (mode == Prefs.HAPTIC_OFF) return
        val constant = when {
            percent <= 0 || percent >= 100 ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.VIRTUAL_KEY
            mode == Prefs.HAPTIC_SOFT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
            mode == Prefs.HAPTIC_SOFT -> HapticFeedbackConstants.CLOCK_TICK
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(constant)
    }
}
