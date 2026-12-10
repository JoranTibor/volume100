// SPDX-License-Identifier: GPL-3.0-or-later
//
// Sleep timer. Fade-out, "pause" media key and restoring the volume afterwards follow SleepTimer by
// Simon Marquis (Apache-2.0), https://github.com/SimonMarquis/SleepTimer; notification actions to
// extend or cancel are a common sleep-timer idea (also in Xitee's Sleep Timer, GPL-3.0-or-later).
// Our own code. See NOTICE.md.

package app.volume100.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import app.volume100.R
import app.volume100.audio.VolumeEngine
import app.volume100.core.SleepFade
import app.volume100.settings.Prefs
import app.volume100.ui.MainActivity
import app.volume100.widget.SleepWidget

/**
 * Stops media after a set time: in the last [Prefs.sleepFadeSeconds] the media volume goes down
 * in 1% steps, then a "pause" media key is sent and the volume is put back to where it was, so the
 * next time you press play it is not silent. Runs inside [VolumeService] (no alarms, no extra
 * permissions). Shows its own notification with +5 / +15 minutes and Stop.
 */
class SleepTimer(
    private val context: Context,
    private val handler: Handler,
    private val engine: VolumeEngine,
    private val prefs: Prefs,
    private val onFinished: () -> Unit,
) {
    private val fadeRunnables = mutableListOf<Runnable>()
    private var fadeFrom = -1
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private val fadeStart = Runnable { startFade() }
    private val tick = object : Runnable {
        override fun run() {
            updateNotification()
            SleepWidget.update(context) // ring and minutes left on the widget
            if (prefs.sleepAt > 0L) handler.postDelayed(this, 30_000L)
        }
    }

    val isRunning: Boolean get() = prefs.sleepAt > 0L

    /** (Re)plan from the end time in the settings. Call after start, extend, cancel or service start. */
    fun reschedule() {
        clearPending()
        SleepTileService.refresh(context)
        SleepWidget.update(context)
        val at = prefs.sleepAt
        if (at <= 0L) { notifications.cancel(NOTIFICATION_ID); return }
        val now = System.currentTimeMillis()
        if (at < now - 10 * 60_000L) { cancel(); return } // missed long ago (phone was off): forget it
        val fadeMs = prefs.sleepFadeSeconds * 1000L
        handler.postDelayed(fadeStart, (at - now - fadeMs).coerceAtLeast(0L))
        handler.post(tick)
    }

    fun start(minutes: Int) {
        prefs.sleepMinutes = minutes
        prefs.sleepAt = System.currentTimeMillis() + minutes * 60_000L
        prefs.sleepTotalMs = minutes * 60_000L
        reschedule()
    }

    fun extend(minutes: Int) {
        if (prefs.sleepAt <= 0L) return
        restoreIfFading()
        val now = System.currentTimeMillis()
        // − on the widget may shorten it, but always leave at least one minute.
        prefs.sleepAt = (maxOf(prefs.sleepAt, now) + minutes * 60_000L).coerceAtLeast(now + 60_000L)
        prefs.sleepTotalMs = maxOf(prefs.sleepTotalMs, prefs.sleepAt - now)
        reschedule()
    }

    fun cancel() {
        restoreIfFading()
        prefs.sleepAt = 0L
        clearPending()
        notifications.cancel(NOTIFICATION_ID)
        SleepTileService.refresh(context)
        SleepWidget.update(context)
        onFinished()
    }

    fun release() {
        restoreIfFading()
        clearPending()
        notifications.cancel(NOTIFICATION_ID)
    }

    private fun startFade() {
        fadeFrom = engine.percent
        val fadeMs = (prefs.sleepAt - System.currentTimeMillis()).coerceAtLeast(0L)
        SleepFade.steps(fadeFrom, fadeMs).forEach { step ->
            val r = Runnable { engine.setPercent(step.percent) }
            fadeRunnables += r
            handler.postDelayed(r, step.atMs)
        }
        val end = Runnable { finish() }
        fadeRunnables += end
        handler.postDelayed(end, fadeMs + 200L)
    }

    private fun finish() {
        pauseMedia()
        val back = fadeFrom
        fadeFrom = -1
        prefs.sleepAt = 0L
        fadeRunnables.clear()
        handler.removeCallbacks(tick)
        notifications.cancel(NOTIFICATION_ID)
        SleepTileService.refresh(context)
        SleepWidget.update(context)
        // Give the player a moment to pause before the volume goes back up; only then may the
        // service stop (stopping earlier would cancel this and leave the volume at 0).
        handler.postDelayed({
            if (back >= 0) engine.setPercent(back)
            onFinished()
        }, 1_500L)
    }

    private fun pauseMedia() {
        val am = context.getSystemService(AudioManager::class.java)
        val t = SystemClock.uptimeMillis()
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
            am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
        }
    }

    /** Extended or cancelled during the fade: put the volume back at once. */
    private fun restoreIfFading() {
        if (fadeFrom >= 0) {
            fadeRunnables.forEach { handler.removeCallbacks(it) }
            fadeRunnables.clear()
            engine.setPercent(fadeFrom)
            fadeFrom = -1
        }
    }

    private fun clearPending() {
        handler.removeCallbacks(fadeStart)
        handler.removeCallbacks(tick)
        fadeRunnables.forEach { handler.removeCallbacks(it) }
        fadeRunnables.clear()
    }

    private fun updateNotification() {
        val at = prefs.sleepAt
        if (at <= 0L) return
        val left = ((at - System.currentTimeMillis() + 59_999L) / 60_000L).coerceAtLeast(0L)
        val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
        val n: Notification = NotificationCompat.Builder(context, VolumeService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.sleep_notification_title, left.toInt()))
            .setContentText(context.getString(R.string.sleep_notification_text, time))
            .setContentIntent(
                PendingIntent.getActivity(context, 10, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .addAction(0, context.getString(R.string.sleep_plus, 5), action(VolumeService.ACTION_SLEEP_EXTEND, 5, 11))
            .addAction(0, context.getString(R.string.sleep_plus, 15), action(VolumeService.ACTION_SLEEP_EXTEND, 15, 12))
            .addAction(0, context.getString(R.string.sleep_stop), action(VolumeService.ACTION_SLEEP_CANCEL, 0, 13))
            .build()
        runCatching { notifications.notify(NOTIFICATION_ID, n) }
    }

    private fun action(action: String, minutes: Int, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context, requestCode,
            Intent(context, VolumeService::class.java).setAction(action).putExtra(VolumeService.EXTRA_MINUTES, minutes),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    companion object {
        const val NOTIFICATION_ID = 2
    }
}
