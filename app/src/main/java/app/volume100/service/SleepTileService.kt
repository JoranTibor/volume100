// SPDX-License-Identifier: GPL-3.0-or-later
//
// Quick settings tile for the sleep timer. A tile that starts the timer with the last length used
// is an idea from Sleep Timer by Xitee (GPL-3.0-or-later) and SleepTimer by Simon Marquis
// (Apache-2.0). Our own code. See NOTICE.md.

package app.volume100.service

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.volume100.R
import app.volume100.settings.Prefs

/** Tap: start the sleep timer with the last length, or stop it. Shows the end time while running. */
class SleepTileService : TileService() {

    private val prefs by lazy { Prefs(this) }

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val running = prefs.sleepAt > System.currentTimeMillis()
        VolumeService.start(
            this,
            if (running) VolumeService.ACTION_SLEEP_CANCEL else VolumeService.ACTION_SLEEP_START,
            prefs.sleepMinutes,
        )
        qsTile?.let { // show the new state at once; the service confirms it a moment later
            it.state = if (running) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            it.updateTile()
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val at = prefs.sleepAt
        val running = at > System.currentTimeMillis()
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.sleep_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (running) {
                android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(at))
            } else {
                getString(R.string.sleep_plus, prefs.sleepMinutes).removePrefix("+")
            }
        }
        tile.updateTile()
    }

    companion object {
        /** Ask Android to redraw the tile (after the timer started, changed or stopped). */
        fun refresh(context: Context) {
            runCatching { requestListeningState(context, ComponentName(context, SleepTileService::class.java)) }
        }
    }
}
