// SPDX-License-Identifier: GPL-3.0-or-later
//
// Foreground service of type specialUse that keeps the effect alive, as in granular-volume /
// Quiet Dial by Rzuss (GPL-3.0), https://github.com/Rzuss/granular-volume,
// service/VolumeControlService.kt. Delayed start after boot (audio HAL still starting) is an idea
// from VolumeLockr by xunnv (GPL-3.0), https://github.com/xunnv/VolumeLockr. Listening for
// ACTION_OPEN/CLOSE_AUDIO_EFFECT_CONTROL_SESSION follows 32steps by nulldio (MIT),
// AudioSessionReceiver.kt. See NOTICE.md.

package app.volume100.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.audiofx.AudioEffect
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.volume100.R
import app.volume100.Volume100App
import app.volume100.audio.EngineState
import app.volume100.overlay.FloatingControl
import app.volume100.settings.Prefs
import app.volume100.ui.MainActivity

/**
 * Keeps the volume engine running while you use other apps, shows a notification with
 * -1% / +1% buttons, and hosts the floating button and the screen dimmer.
 */
class VolumeService : Service() {

    private val engine by lazy { (application as Volume100App).engine }
    private val dimmer by lazy { (application as Volume100App).dimmer }
    private val prefs by lazy { Prefs(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var floating: FloatingControl? = null
    private var engineStarted = false
    private var lastNotified = -1
    private var lastDimNotified: Int? = null

    private val dimListener: () -> Unit = { scheduleNotificationUpdate() }

    private val listener: (EngineState) -> Unit = { s ->
        floating?.update(s.percent)
        scheduleNotificationUpdate()
        TileService.requestListeningState(this, ComponentName(this, VolumeTileService::class.java))
    }

    /** Media apps announce their audio sessions; in "per app" mode we put our effect on each one. */
    private val sessionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
            when (intent.action) {
                AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION ->
                    engine.attachSession(id, intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME))
                AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> engine.detachSession(id)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ContextCompat.registerReceiver(
            this, sessionReceiver,
            IntentFilter().apply {
                addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
            },
            ContextCompat.RECEIVER_EXPORTED, // sent by other (media) apps
        )
        createChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(engine.percent), type)
        dimmer.addListener(dimListener)
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STEP_DOWN -> engine.step(-1)
            ACTION_STEP_UP -> engine.step(+1)
            ACTION_SHOW_PANEL -> if (!(application as Volume100App).uiVisible) showFloatingIfAllowed(forcePanel = true)
            ACTION_REFRESH_OVERLAY -> refreshOverlay()
            ACTION_DIM_ON -> { prefs.dimWanted = true; dimmer.show() }
            ACTION_DIM_OFF -> {
                prefs.dimWanted = false
                dimmer.hide()
                // Started only for the dimmer: stop again (the app screen keeps its own engine).
                if (!prefs.serviceWanted) { stopSelf(); return START_NOT_STICKY }
            }
            ACTION_DIM_REFRESH -> dimmer.refresh()
        }
        // After a reboot the dimmer stays off; after Android restarted us (START_STICKY) it comes back.
        if (intent?.getStringExtra(EXTRA_REASON) == REASON_BOOT) prefs.dimWanted = false
        if (prefs.dimWanted && !dimmer.isShowing) dimmer.show()
        if (!engineStarted) {
            // After a reboot the audio system may not be ready; wait like VolumeLockr does.
            val delay = when (intent?.getStringExtra(EXTRA_REASON)) {
                REASON_BOOT -> BOOT_DELAY_MS
                REASON_UPDATE -> 2_000L
                else -> 0L
            }
            engineStarted = true
            handler.postDelayed({ startEngine() }, delay)
        }
        return START_STICKY
    }

    private fun startEngine() {
        engine.start()
        engine.addListener(listener)
        refreshOverlay()
    }

    private fun refreshOverlay() {
        val f = floating
        when {
            (application as Volume100App).uiVisible -> removeFloating() // the app screen has its own slider
            prefs.overlayWanted -> showFloatingIfAllowed(forcePanel = false)
            f != null && f.showBubble -> removeFloating() // bubble switched off in the app
        }
    }

    /** Bubble when the user wants it; otherwise a slider-only window that disappears when it closes. */
    private fun showFloatingIfAllowed(forcePanel: Boolean) {
        if (!Settings.canDrawOverlays(this)) return
        val wantBubble = prefs.overlayWanted
        floating?.let { if (it.showBubble != wantBubble || it.secure != prefs.hideFromScreenshots) removeFloating() }
        val f = floating ?: FloatingControl(this, engine, prefs, wantBubble) { removeFloating() }
            .also { floating = it; it.add() }
        f.update(engine.percent)
        if (forcePanel) f.showPanel()
    }

    private fun removeFloating() {
        floating?.remove()
        floating = null
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(sessionReceiver) }
        handler.removeCallbacksAndMessages(null)
        engine.removeListener(listener)
        removeFloating()
        dimmer.removeListener(dimListener)
        dimmer.hide()
        prefs.dimWanted = false
        engine.stop()
        isRunning = false
        TileService.requestListeningState(this, ComponentName(this, VolumeTileService::class.java))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // Notification updates are throttled: Android drops updates that come too fast anyway.
    private val notifyRunnable = Runnable {
        val dim = if (dimmer.isShowing) prefs.dimLevel else null
        if (engine.percent != lastNotified || dim != lastDimNotified) {
            lastNotified = engine.percent
            lastDimNotified = dim
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildNotification(engine.percent))
        }
    }

    private fun scheduleNotificationUpdate() {
        handler.removeCallbacks(notifyRunnable)
        handler.postDelayed(notifyRunnable, 250)
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(percent: Int): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title, percent))
            .setContentText(
                if (dimmer.isShowing) getString(R.string.notification_dim_on, prefs.dimLevel)
                else getString(R.string.notification_text),
            )
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.step_down), actionIntent(ACTION_STEP_DOWN, 1))
            .addAction(0, getString(R.string.step_up), actionIntent(ACTION_STEP_UP, 2))
            // Only three buttons fit; while dimming, the third one turns the dimmer off.
            .apply {
                if (dimmer.isShowing) addAction(0, getString(R.string.dim_off_action), actionIntent(ACTION_DIM_OFF, 4))
                else addAction(0, getString(R.string.show_slider), actionIntent(ACTION_SHOW_PANEL, 3))
            }
            .build()
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this, requestCode,
            Intent(this, VolumeService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    companion object {
        const val ACTION_STEP_DOWN = "app.volume100.STEP_DOWN"
        const val ACTION_STEP_UP = "app.volume100.STEP_UP"
        const val ACTION_SHOW_PANEL = "app.volume100.SHOW_PANEL"
        const val ACTION_REFRESH_OVERLAY = "app.volume100.REFRESH_OVERLAY"
        const val ACTION_DIM_ON = "app.volume100.DIM_ON"
        const val ACTION_DIM_OFF = "app.volume100.DIM_OFF"
        const val ACTION_DIM_REFRESH = "app.volume100.DIM_REFRESH"
        const val EXTRA_REASON = "reason"
        const val REASON_BOOT = "boot"
        const val REASON_UPDATE = "update"

        private const val CHANNEL_ID = "volume_control"
        private const val NOTIFICATION_ID = 1
        private const val BOOT_DELAY_MS = 60_000L

        /** True while the service exists in this process. */
        @Volatile var isRunning = false
            private set

        /** Start from a user action (activity, tile). Returns false if Android refused. */
        fun start(context: Context, action: String? = null): Boolean = try {
            context.startForegroundService(Intent(context, VolumeService::class.java).setAction(action))
            true
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException (API 31+) extends IllegalStateException.
            false
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, VolumeService::class.java))
        }
    }
}
