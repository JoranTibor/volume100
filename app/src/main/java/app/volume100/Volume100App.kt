// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100

import android.app.Application
import app.volume100.audio.VolumeEngine

/** Holds the single [VolumeEngine], shared by the app screen, the service and the button service. */
class Volume100App : Application() {
    val engine: VolumeEngine by lazy { VolumeEngine(this) }

    /** True while the app's own screen is visible: the floating control then hides (no double controls). */
    @Volatile var uiVisible: Boolean = false
}
