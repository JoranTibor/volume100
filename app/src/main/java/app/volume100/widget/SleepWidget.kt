// SPDX-License-Identifier: GPL-3.0-or-later
//
// Home-screen widget for the sleep timer. Starting the timer with one tap from a widget is an idea
// from Sleep Timer by Xitee (GPL-3.0-or-later), https://f-droid.org/packages/dev.xitee.sleeptimer/.
// Our own code and design. See NOTICE.md.

package app.volume100.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import app.volume100.R
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import app.volume100.ui.MainActivity

/**
 * Sleep-timer widget: "Sleep timer · 30 min [Start]" when off, "29:59 Media stops at 23:45 [+5 min] [Stop]"
 * while running. Buttons go straight to [VolumeService]; nothing else can talk to this widget.
 * No periodic updates: it is redrawn when the timer starts, changes or stops.
 */
class SleepWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context))
    }

    companion object {
        /** Redraw all sleep-timer widgets (call after the timer or its length changed). */
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, SleepWidget::class.java)) }
                .getOrNull() ?: return
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        private fun views(context: Context): RemoteViews {
            val prefs = Prefs(context)
            val at = prefs.sleepAt
            val running = at > System.currentTimeMillis()
            val v = RemoteViews(context.packageName, R.layout.widget_sleep)
            if (running) {
                val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
                v.setTextViewText(R.id.widget_status, context.getString(R.string.sleep_notification_text, time))
                // Live countdown: Android's Chronometer ticks by itself, so no extra wake-ups.
                val base = SystemClock.elapsedRealtime() + (at - System.currentTimeMillis())
                v.setChronometer(R.id.widget_countdown, base, null, true)
                v.setChronometerCountDown(R.id.widget_countdown, true)
                v.setViewVisibility(R.id.widget_countdown, View.VISIBLE)
                v.setViewVisibility(R.id.widget_extend, View.VISIBLE)
                v.setTextViewText(R.id.widget_extend, context.getString(R.string.sleep_plus, 5))
                v.setOnClickPendingIntent(R.id.widget_extend, service(context, VolumeService.ACTION_SLEEP_EXTEND, 5, 21))
                v.setTextViewText(R.id.widget_main, context.getString(R.string.sleep_stop))
                v.setOnClickPendingIntent(R.id.widget_main, service(context, VolumeService.ACTION_SLEEP_CANCEL, 0, 22))
            } else {
                v.setTextViewText(R.id.widget_status, context.getString(R.string.sleep_widget_length, prefs.sleepMinutes))
                v.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime(), null, false)
                v.setViewVisibility(R.id.widget_countdown, View.GONE)
                v.setViewVisibility(R.id.widget_extend, View.GONE)
                v.setTextViewText(R.id.widget_main, context.getString(R.string.dim_timer_start))
                v.setOnClickPendingIntent(R.id.widget_main, service(context, VolumeService.ACTION_SLEEP_START, prefs.sleepMinutes, 23))
            }
            // Tapping the rest of the widget opens the app (to change the length or the fade-out).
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
    }
}
