// SPDX-License-Identifier: GPL-3.0-or-later
//
// Quick settings tile; structure as in 32steps by nulldio (MIT), https://github.com/nulldio/32steps,
// StepsTileService.kt. Tile for people with broken buttons is an idea from DhwaniControl
// (Apache-2.0). See NOTICE.md.

package app.volume100.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.volume100.R
import app.volume100.Volume100App
import app.volume100.ui.MainActivity

/** Tap: show the slider (starts the service if needed). Shows the current percentage. */
class VolumeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val ok = VolumeService.start(this, VolumeService.ACTION_SHOW_PANEL)
        if (!ok || !android.provider.Settings.canDrawOverlays(this)) openApp()
        updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val percent = (application as Volume100App).engine.percent
        tile.state = if (VolumeService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (VolumeService.isRunning) "$percent%" else getString(R.string.tile_off)
        }
        tile.updateTile()
    }
}
