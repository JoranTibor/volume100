// SPDX-License-Identifier: GPL-3.0-or-later
//
// Adapted from granular-volume / Quiet Dial by Rzuss (GPL-3.0), https://github.com/Rzuss/granular-volume,
// receiver/BootReceiver.kt: restart only if the user had it on, also after an app update
// (MY_PACKAGE_REPLACED), and never crash when Android refuses the start. See NOTICE.md.

package app.volume100.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.volume100.settings.Prefs

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reason = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, "android.intent.action.QUICKBOOT_POWERON" -> VolumeService.REASON_BOOT
            Intent.ACTION_MY_PACKAGE_REPLACED -> VolumeService.REASON_UPDATE
            else -> return
        }
        if (!Prefs(context).serviceWanted) return
        try {
            context.startForegroundService(
                Intent(context, VolumeService::class.java).putExtra(VolumeService.EXTRA_REASON, reason),
            )
        } catch (e: IllegalStateException) {
            Log.w("Volume100:Boot", "Restart after $reason refused: ${e.message}")
        }
    }
}
