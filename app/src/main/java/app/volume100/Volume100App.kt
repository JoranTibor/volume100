// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100

import android.app.Application
import app.volume100.audio.VolumeEngine
import app.volume100.overlay.ScreenDimmer

/** Holds the single [VolumeEngine] and [ScreenDimmer], shared by the app screen, the service and the button service. */
class Volume100App : Application() {
    val engine: VolumeEngine by lazy { VolumeEngine(this) }

    /** The screen dimmer window; shown only while the foreground service keeps the app alive. */
    val dimmer: ScreenDimmer by lazy { ScreenDimmer(this) }

    /** True while the app's own screen is visible: the floating control then hides (no double controls). */
    @Volatile var uiVisible: Boolean = false
}
