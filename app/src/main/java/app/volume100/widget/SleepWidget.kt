// SPDX-License-Identifier: GPL-3.0-or-later
//
// Home-screen widget for the sleep timer. Starting the timer with one tap from a widget is an idea
// from Sleep Timer by Xitee (GPL-3.0-or-later), https://f-droid.org/packages/dev.xitee.sleeptimer/.
// Our own code and design. See NOTICE.md.

package app.volume100.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import app.volume100.R
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import app.volume100.ui.MainActivity

/**
 * Sleep-timer widget. Always shows the length before you start it:
 *   off:     [−]  30 min  [+]  [Start]      (− / + change the length in 5-minute steps)
 *   running: [−]  29:59   [+]  [Stop]       (− / + take 5 minutes off or add 5; end time below)
 * One row on a 4x1 widget, with a header ("Sleep timer · Off") from two rows up (Android 12+).
 * Buttons go straight to [VolumeService] or to the app-only [SleepWidgetActions]; nothing outside
 * the app can talk to them. No periodic updates: the countdown is an Android Chronometer, and the
 * widget is redrawn only when the timer or its length changes.
 */
class SleepWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    // Resized: Android 12+ picks the right layout itself; older versions get the one-row layout.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) {
        manager.updateAppWidget(id, views(context))
    }

    companion object {
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 240
        const val STEP_MINUTES = 5

        /** Redraw all sleep-timer widgets (call after the timer or its length changed). */
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, SleepWidget::class.java)) }
                .getOrNull() ?: return
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        /** Next length for − / + : snaps to the 5-minute grid (78 → 75 or 80), within 5..240. */
        fun nextLength(current: Int, delta: Int): Int {
            if (delta > 0 && current >= MAX_MINUTES || delta < 0 && current <= MIN_MINUTES) return current
            val snapped = if (delta > 0) (current / STEP_MINUTES + 1) * STEP_MINUTES
            else ((current + STEP_MINUTES - 1) / STEP_MINUTES - 1) * STEP_MINUTES
            return snapped.coerceIn(MIN_MINUTES, MAX_MINUTES)
        }

        private fun views(context: Context): RemoteViews {
            val small = fill(context, RemoteViews(context.packageName, R.layout.widget_sleep), large = false)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return small
            val large = fill(context, RemoteViews(context.packageName, R.layout.widget_sleep_large), large = true)
            // Width x height in dp from which each layout is used.
            return RemoteViews(mapOf(SizeF(180f, 40f) to small, SizeF(180f, 110f) to large))
        }

        private fun fill(context: Context, v: RemoteViews, large: Boolean): RemoteViews {
            val prefs = Prefs(context)
            val at = prefs.sleepAt
            val running = at > System.currentTimeMillis()
            val minutes = prefs.sleepMinutes
            val time = if (running) android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at)) else ""

            if (large) {
                v.setTextViewTextSize(R.id.widget_value, TypedValue.COMPLEX_UNIT_SP, 32f)
                v.setTextViewTextSize(R.id.widget_countdown, TypedValue.COMPLEX_UNIT_SP, 32f)
                v.setTextViewText(
                    R.id.widget_state,
                    if (running) context.getString(R.string.sleep_notification_text, time) else context.getString(R.string.sleep_widget_off),
                )
            }

            if (running) {
                // Live countdown: Android's Chronometer ticks by itself, so no extra wake-ups.
                val base = SystemClock.elapsedRealtime() + (at - System.currentTimeMillis())
                v.setChronometer(R.id.widget_countdown, base, null, true)
                v.setChronometerCountDown(R.id.widget_countdown, true)
                v.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                v.setViewVisibility(R.id.widget_value, View.GONE)
                v.setTextViewText(R.id.widget_status, context.getString(R.string.sleep_widget_until, time))
                v.setViewVisibility(R.id.widget_status, if (large) View.GONE else View.VISIBLE)
                v.setContentDescription(R.id.widget_minus, context.getString(R.string.sleep_widget_less_time))
                v.setContentDescription(R.id.widget_plus, context.getString(R.string.sleep_widget_more_time))
                v.setOnClickPendingIntent(R.id.widget_minus, service(context, VolumeService.ACTION_SLEEP_EXTEND, -STEP_MINUTES, 25))
                v.setOnClickPendingIntent(R.id.widget_plus, service(context, VolumeService.ACTION_SLEEP_EXTEND, STEP_MINUTES, 21))
                v.setTextViewText(R.id.widget_main, context.getString(R.string.sleep_stop))
                v.setOnClickPendingIntent(R.id.widget_main, service(context, VolumeService.ACTION_SLEEP_CANCEL, 0, 22))
            } else {
                v.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.widget_countdown, View.GONE)
                v.setViewVisibility(R.id.widget_value, View.VISIBLE)
                v.setTextViewText(R.id.widget_value, context.getString(R.string.sleep_widget_minutes, minutes))
                v.setTextViewText(R.id.widget_status, context.getString(R.string.sleep_title))
                v.setViewVisibility(R.id.widget_status, if (large) View.GONE else View.VISIBLE)
                v.setContentDescription(R.id.widget_minus, context.getString(R.string.sleep_widget_shorter))
                v.setContentDescription(R.id.widget_plus, context.getString(R.string.sleep_widget_longer))
                v.setOnClickPendingIntent(R.id.widget_minus, length(context, -1, 26))
                v.setOnClickPendingIntent(R.id.widget_plus, length(context, +1, 27))
                v.setTextViewText(R.id.widget_main, context.getString(R.string.dim_timer_start))
                v.setOnClickPendingIntent(R.id.widget_main, service(context, VolumeService.ACTION_SLEEP_START, minutes, 23))
            }
            // Tapping the rest of the widget opens the app (to change the fade-out and more).
            v.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    context, 24,
                    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            return v
        }

        // A tap on a widget may start a foreground service (Android allows this for widget taps).
        private fun service(context: Context, action: String, minutes: Int, requestCode: Int): PendingIntent =
            PendingIntent.getForegroundService(
                context, requestCode,
                Intent(context, VolumeService::class.java).setAction(action).putExtra(VolumeService.EXTRA_MINUTES, minutes),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** − / + while the timer is off: only changes the stored length (app-only receiver). */
        private fun length(context: Context, direction: Int, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, requestCode,
                Intent(context, SleepWidgetActions::class.java)
                    .setAction(SleepWidgetActions.ACTION_LENGTH)
                    .putExtra(SleepWidgetActions.EXTRA_DIRECTION, direction),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

/**
 * Handles − / + on the widget while the timer is off. Not exported: only our own widget buttons
 * (PendingIntents made by this app) can reach it.
 */
class SleepWidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_LENGTH) return
        val prefs = Prefs(context)
        val direction = intent.getIntExtra(EXTRA_DIRECTION, 0)
        if (direction == 0) return
        prefs.sleepMinutes = SleepWidget.nextLength(prefs.sleepMinutes, direction)
        SleepWidget.update(context)
    }

    companion object {
        const val ACTION_LENGTH = "app.volume100.widget.LENGTH"
        const val EXTRA_DIRECTION = "direction"
    }
}
