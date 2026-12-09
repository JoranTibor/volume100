// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import app.volume100.Volume100App
import app.volume100.overlay.FloatingControl
import app.volume100.service.VolumeService

/**
 * What the app icon does. Invisible, closes at once:
 * - first tap: shows the floating slider bar (volume + dimmer) over whatever you were doing;
 * - tap again while the bar is open (or the gear on the bar): opens the full app with all settings.
 *   The bar's touch-catching layer lies over the icon then, so we pass the icon's position on
 *   (the launcher gives it as sourceBounds) and the layer opens the app when that spot is tapped;
 * - no "Display over other apps" permission yet: opens the full app, which explains it.
 */
class QuickLaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val canShowBar = Settings.canDrawOverlays(this) && !FloatingControl.panelVisible &&
            !(application as Volume100App).uiVisible
        if (!canShowBar || !VolumeService.start(this, VolumeService.ACTION_SHOW_PANEL, iconBounds = intent.sourceBounds)) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
