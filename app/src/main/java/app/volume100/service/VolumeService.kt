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
import app.volume100.core.DimSchedule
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
    private val keepAwake by lazy { app.volume100.overlay.KeepAwake(this) }
    private var floating: FloatingControl? = null
    private var engineStarted = false
    private var lastNotified = -1
    private var lastDimNotified: String? = null

    private val dimListener: () -> Unit = { scheduleNotificationUpdate() }

    // ---------- dimmer schedule and timer ----------
    // No alarms (that would need an extra permission): while the service runs we check every
    // 30 seconds, when the screen turns on and when the clock or time zone changes. With the screen
    // off nothing needs to happen, so a check that waits for the screen is fine.

    /** Whether the schedule window was open at the last check; null = not checked yet. */
    private var lastScheduleActive: Boolean? = null

    private val dimTick = object : Runnable {
        override fun run() {
            checkDimTimers()
            handler.postDelayed(this, 30_000L)
        }
    }

    private val clockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Screen off: close the slider bar, so it is not "still open" (invisible) after unlocking.
            if (intent.action == Intent.ACTION_SCREEN_OFF) floating?.closePanel() else checkDimTimers()
        }
    }

    private fun checkDimTimers() {
        val now = System.currentTimeMillis()
        val timerAt = prefs.dimTimerAt
        if (timerAt in 1..now) {
            prefs.dimTimerAt = 0L
            // Missed by a lot (phone was off)? Then just forget it instead of surprising the user.
            if (now - timerAt < 10 * 60_000L) setDim(prefs.dimTimerTurnsOn)
        } else if (timerAt > now) {
            // Also fire on time while the screen is on, not only at the next 30 s tick.
            handler.removeCallbacks(timerRunnable)
            handler.postDelayed(timerRunnable, (timerAt - now).coerceAtMost(30_000L))
        }
        if (prefs.dimScheduleOn) {
            val schedule = DimSchedule(prefs.dimScheduleStart, prefs.dimScheduleEnd)
            val t = java.time.LocalTime.now()
            val active = schedule.isActive(t.hour * 60 + t.minute)
            val last = lastScheduleActive
            // Only act when the window opens or closes, so turning the dimmer off by hand during the
            // window is respected. At the very first check inside the window, switch it on.
            if (last == null) { if (active && !dimmer.isShowing) setDim(true) }
            else if (active != last) setDim(active)
            lastScheduleActive = active
        } else {
            lastScheduleActive = null
        }
    }

    private val timerRunnable = Runnable { checkDimTimers() }

    private val sleepTimer by lazy {
        SleepTimer(this, handler, engine, prefs) { if (!stillNeeded() && floating == null) stopSelf() }
    }

    private fun setDim(on: Boolean) {
        prefs.dimWanted = on
        if (on) dimmer.show() else dimmer.hide()
        // Started only for the dimmer: stop again (the app screen keeps its own engine).
        if (!on && !stillNeeded() && floating == null) stopSelf()
    }

    /** The service may stop when nothing needs it: no volume service, no dimmer, no schedule, no timer. */
    private fun stillNeeded() =
        prefs.serviceWanted || prefs.keepScreenOn || dimmer.isShowing || prefs.dimScheduleOn || prefs.dimTimerAt > 0L || prefs.sleepAt > 0L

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
        ContextCompat.registerReceiver(
            this, clockReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED, // sent by Android itself
        )
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STEP_DOWN -> engine.step(-1)
            ACTION_STEP_UP -> engine.step(+1)
            ACTION_SHOW_PANEL -> if (!(application as Volume100App).uiVisible) {
                @Suppress("DEPRECATION")
                val icon = intent.getParcelableExtra<android.graphics.Rect>(EXTRA_ICON_BOUNDS)
                showFloatingIfAllowed(forcePanel = true, iconBounds = icon)
            }
            ACTION_SHOW_KEY_PANEL -> if (!(application as Volume100App).uiVisible) showFloatingIfAllowed(forcePanel = true, fromKeys = true)
            ACTION_REFRESH_OVERLAY -> refreshOverlay()
            ACTION_DIM_ON -> setDim(true)
            ACTION_DIM_OFF -> setDim(false)
            ACTION_DIM_REFRESH -> dimmer.refresh()
            ACTION_KEEP_AWAKE -> {
                keepAwake.set(prefs.keepScreenOn && Settings.canDrawOverlays(this))
                if (!stillNeeded() && floating == null) stopSelf()
            }
            ACTION_SLEEP_START -> sleepTimer.start(intent.getIntExtra(EXTRA_MINUTES, prefs.sleepMinutes))
            ACTION_SLEEP_EXTEND -> sleepTimer.extend(intent.getIntExtra(EXTRA_MINUTES, 5))
            ACTION_SLEEP_CANCEL -> sleepTimer.cancel()
            ACTION_DIM_SCHEDULE_CHANGED -> {
                lastScheduleActive = null // re-evaluate as if just started
                lastDimNotified = null
                scheduleNotificationUpdate()
            }
        }
        // After a reboot the dimmer stays off; after Android restarted us (START_STICKY) it comes back.
        if (intent?.getStringExtra(EXTRA_REASON) == REASON_BOOT) prefs.dimWanted = false
        if (prefs.dimWanted && !dimmer.isShowing) dimmer.show()
        keepAwake.set(prefs.keepScreenOn && Settings.canDrawOverlays(this))
        handler.removeCallbacks(dimTick)
        dimTick.run() // checks schedule + timer now, then every 30 s
        // A sleep timer that was running when Android restarted the service: plan it again.
        if (intent?.action == null && prefs.sleepAt > 0L) sleepTimer.reschedule()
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
    private fun showFloatingIfAllowed(forcePanel: Boolean, fromKeys: Boolean = false, iconBounds: android.graphics.Rect? = null) {
        if (!Settings.canDrawOverlays(this)) return
        val wantBubble = prefs.overlayWanted
        floating?.let { if (it.showBubble != wantBubble) removeFloating() }
        val f = floating ?: FloatingControl(this, engine, prefs, wantBubble) { removeFloating() }
            .also { floating = it; it.add() }
        f.update(engine.percent)
        if (forcePanel) f.showPanel(fromKeys, iconBounds)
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
        runCatching { unregisterReceiver(clockReceiver) }
        sleepTimer.release()
        dimmer.hide()
        keepAwake.set(false)
        prefs.dimWanted = false
        engine.stop()
        isRunning = false
        TileService.requestListeningState(this, ComponentName(this, VolumeTileService::class.java))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // Notification updates are throttled: Android drops updates that come too fast anyway.
    private val notifyRunnable = Runnable {
        val dim = if (dimmer.isShowing) "${prefs.dimLevel}/${prefs.dimTimerAt}/${prefs.dimTimerTurnsOn}" else null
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
                when {
                    dimmer.isShowing && prefs.dimTimerAt > 0L && !prefs.dimTimerTurnsOn ->
                        getString(R.string.notification_dim_until, prefs.dimLevel, clock(prefs.dimTimerAt))
                    dimmer.isShowing -> getString(R.string.notification_dim_on, prefs.dimLevel)
                    else -> getString(R.string.notification_text)
                },
            )
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.step_down), actionIntent(ACTION_STEP_DOWN, 1))
            .addAction(0, getString(R.string.step_up), actionIntent(ACTION_STEP_UP, 2))
            // No "Slider" button: from the lock screen the bar cannot be shown. While dimming, a
            // third button turns the dimmer off.
            .apply {
                if (dimmer.isShowing) addAction(0, getString(R.string.dim_off_action), actionIntent(ACTION_DIM_OFF, 4))
            }
            .build()
    }

    private fun clock(millis: Long): String =
        android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(millis))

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
        /** Where the app icon that opened the bar sits (launcher's source bounds), as a Rect. */
        const val EXTRA_ICON_BOUNDS = "app.volume100.ICON_BOUNDS"
        /** Same, but opened by a hardware volume button (may show the upright bar at the edge). */
        const val ACTION_SHOW_KEY_PANEL = "app.volume100.SHOW_KEY_PANEL"
        const val ACTION_REFRESH_OVERLAY = "app.volume100.REFRESH_OVERLAY"
        const val ACTION_DIM_ON = "app.volume100.DIM_ON"
        const val ACTION_DIM_OFF = "app.volume100.DIM_OFF"
        const val ACTION_DIM_REFRESH = "app.volume100.DIM_REFRESH"
        /** "Keep the screen on" changed: show or remove the keep-awake window. */
        const val ACTION_KEEP_AWAKE = "app.volume100.KEEP_AWAKE"
        /** Schedule or timer settings changed: check them now (also starts the service when needed). */
        const val ACTION_DIM_SCHEDULE_CHANGED = "app.volume100.DIM_SCHEDULE_CHANGED"
        const val ACTION_SLEEP_START = "app.volume100.SLEEP_START"
        const val ACTION_SLEEP_EXTEND = "app.volume100.SLEEP_EXTEND"
        const val ACTION_SLEEP_CANCEL = "app.volume100.SLEEP_CANCEL"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_REASON = "reason"
        const val REASON_BOOT = "boot"
        const val REASON_UPDATE = "update"

        const val CHANNEL_ID = "volume_control"
        private const val NOTIFICATION_ID = 1
        private const val BOOT_DELAY_MS = 60_000L

        /** True while the service exists in this process. */
        @Volatile var isRunning = false
            private set

        /** Start from a user action (activity, tile). Returns false if Android refused. */
        fun start(context: Context, action: String? = null, minutes: Int? = null, iconBounds: android.graphics.Rect? = null): Boolean = try {
            context.startForegroundService(
                Intent(context, VolumeService::class.java).setAction(action)
                    .apply { if (minutes != null) putExtra(EXTRA_MINUTES, minutes) }
                    .apply { if (iconBounds != null) putExtra(EXTRA_ICON_BOUNDS, iconBounds) },
            )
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
