// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100

import android.app.Application
import app.volume100.audio.VolumeEngine

/** Holds the single [VolumeEngine]. Phase 2 moves its lifetime into a foreground service. */
class Volume100App : Application() {
    val engine: VolumeEngine by lazy { VolumeEngine(this) }
}
