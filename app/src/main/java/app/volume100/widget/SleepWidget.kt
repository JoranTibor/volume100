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
import android.view.View
import android.widget.RemoteViews
import app.volume100.R
import app.volume100.service.VolumeService
import app.volume100.settings.Prefs
import app.volume100.ui.MainActivity

/**
 * Sleep-timer widget in six shapes that follow its size (Android 12+): a 1x1 circle, one-row bars
 * (narrow, normal, wide) and a 2x2 tile (narrow or wide) with a bar that empties as time passes.
 * Bars and tiles fill their cell and use the phone's own corner radius; buttons are 44-48 dp.
 * It always shows the length before you start (78 min); − / + change it in 5-minute steps, and
 * while running they take 5 minutes off or add 5. The circle and the narrow tile start / stop with a
 * tap on their face, the other shapes have a ▶ / ■ button.
 * Buttons go straight to [VolumeService] or to the app-only [SleepWidgetActions]; nothing outside
 * the app can talk to them. No periodic updates: the countdown is an Android Chronometer, and the
 * widget is redrawn only when the timer or its length changes.
 */
open class SleepWidget : AppWidgetProvider() {

    /** True for the round widget ([SleepWidgetRound]); this one is the tile / bar widget. */
    protected open val roundStyle = false

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        manager.updateAppWidget(ids, views(context, roundStyle))
    }

    // Resized: Android 12+ picks the right layout itself; older versions get one fixed layout.
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) {
        manager.updateAppWidget(id, views(context, roundStyle))
    }

    companion object {
        const val MIN_MINUTES = 5
        const val MAX_MINUTES = 240
        const val STEP_MINUTES = 5

        /** Redraw all sleep-timer widgets, tile and round (call after the timer or its length changed). */
        fun update(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            for ((cls, round) in listOf(SleepWidget::class.java to false, SleepWidgetRound::class.java to true)) {
                val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, cls)) }.getOrNull() ?: continue
                if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context, round))
            }
        }

        /** Next length for − / + : snaps to the 5-minute grid (78 → 75 or 80), within 5..240. */
        fun nextLength(current: Int, delta: Int): Int {
            if (delta > 0 && current >= MAX_MINUTES || delta < 0 && current <= MIN_MINUTES) return current
            val snapped = if (delta > 0) (current / STEP_MINUTES + 1) * STEP_MINUTES
            else ((current + STEP_MINUTES - 1) / STEP_MINUTES - 1) * STEP_MINUTES
            return snapped.coerceIn(MIN_MINUTES, MAX_MINUTES)
        }

        /**
         * The shapes; Android 12+ picks the one that fits the cell best. [face] and [button] are only
         * for the round 2x2 sizes: the frame is minW, the circle and − / + get these sizes (dp).
         */
        private enum class Shape(val layout: Int, val minW: Float, val minH: Float, val face: Float = 0f, val button: Float = 0f) {
            MINI(R.layout.widget_sleep_mini, 40f, 40f),        // 1x1 circle
            RING_S(R.layout.widget_sleep_round, 100f, 100f, 84f, 40f),  // round 2x2 on narrow cells
            RING_M(R.layout.widget_sleep_round, 128f, 128f, 108f, 44f),
            RING_L(R.layout.widget_sleep_round, 156f, 156f, 132f, 48f),
            PILL_SMALL(R.layout.widget_sleep_pill_small, 110f, 40f), // value + start
            PILL(R.layout.widget_sleep, 210f, 40f),            // − value + start
            PILL_WIDE(R.layout.widget_sleep_pill_wide, 280f, 40f), // + icon and title
            TILE_NARROW(R.layout.widget_sleep_tile_narrow, 100f, 110f), // narrow 2x2: big start button, − +
            TILE(R.layout.widget_sleep_tile, 165f, 110f),      // wide 2x2: title, length, − ▶ +
        }

        private val ROUND_SHAPES = listOf(Shape.MINI, Shape.RING_S, Shape.RING_M, Shape.RING_L)
        private val TILE_SHAPES = listOf(Shape.MINI, Shape.PILL_SMALL, Shape.PILL, Shape.PILL_WIDE, Shape.TILE_NARROW, Shape.TILE)

        private fun views(context: Context, round: Boolean): RemoteViews {
            // Android 9-11 cannot switch by size: the small circle, or the one-row bar (fits from 3x1).
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return fill(context, if (round) Shape.RING_S else Shape.PILL)
            val shapes = if (round) ROUND_SHAPES else TILE_SHAPES
            return RemoteViews(shapes.associate { SizeF(it.minW, it.minH) to fill(context, it) })
        }

        private fun fill(context: Context, shape: Shape): RemoteViews {
            val v = RemoteViews(context.packageName, shape.layout)
            if (shape.face > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Round 2x2: size the frame, circle and buttons to the cell, so nothing is cut off.
                val dip = android.util.TypedValue.COMPLEX_UNIT_DIP
                v.setViewLayoutWidth(R.id.widget_frame, shape.minW, dip)
                v.setViewLayoutHeight(R.id.widget_frame, shape.minH, dip)
                v.setViewLayoutWidth(R.id.widget_face, shape.face, dip)
                v.setViewLayoutHeight(R.id.widget_face, shape.face, dip)
                for (id in intArrayOf(R.id.widget_minus, R.id.widget_plus)) {
                    v.setViewLayoutWidth(id, shape.button, dip)
                    v.setViewLayoutHeight(id, shape.button, dip)
                }
            }
            val prefs = Prefs(context)
            val now = System.currentTimeMillis()
            val at = prefs.sleepAt
            val running = at > now
            val minutes = prefs.sleepMinutes
            val round = shape == Shape.MINI || shape.face > 0f
            val tile = shape == Shape.TILE || shape == Shape.TILE_NARROW
            // The circle and the narrow tile start / stop with their face; the rest has a ▶ / ■ button.
            val faceButton = round || shape == Shape.TILE_NARROW
            val time = if (running) android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at)) else ""
            val left = at - now
            val minutesLeft = ((left + 59_999L) / 60_000L).toInt()

            // Ring (circle) or thin bar (tile): share of the time that is left. The circle keeps its
            // faint track while the timer is off; the tile hides its bar then.
            if (round || tile) {
                val total = maxOf(prefs.sleepTotalMs, left, 1L)
                v.setProgressBar(R.id.widget_ring, 1000, if (running) (left * 1000 / total).toInt().coerceIn(0, 1000) else 0, false)
            }
            if (tile) v.setViewVisibility(R.id.widget_ring, if (running) View.VISIBLE else View.GONE)

            // The number in the middle.
            val countdown = running && shape != Shape.MINI
            if (countdown) {
                // Live countdown: Android's Chronometer ticks by itself, so no extra wake-ups.
                v.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime() + left, null, true)
                v.setChronometerCountDown(R.id.widget_countdown, true)
            } else {
                v.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime(), null, false)
            }
            v.setViewVisibility(R.id.widget_countdown, if (countdown) View.VISIBLE else View.GONE)
            v.setViewVisibility(R.id.widget_value, if (countdown) View.GONE else View.VISIBLE)
            v.setTextViewText(
                R.id.widget_value,
                when {
                    shape == Shape.MINI -> (if (running) minutesLeft else minutes).toString()
                    tile -> smallUnit(context.getString(R.string.sleep_widget_minutes, minutes), minutes.toString())
                    else -> context.getString(R.string.sleep_widget_minutes, minutes)
                },
            )
            v.setTextViewText(
                R.id.widget_status,
                when {
                    shape == Shape.TILE_NARROW -> if (running) "■  $time" else "▶  " + context.getString(R.string.dim_timer_start)
                    running && shape != Shape.MINI -> context.getString(R.string.sleep_widget_until, time)
                    round -> "min"
                    else -> context.getString(R.string.sleep_title)
                },
            )

            // − / + : the length while off, 5 minutes off / on while running.
            if (running) {
                v.setContentDescription(R.id.widget_minus, context.getString(R.string.sleep_widget_less_time))
                v.setContentDescription(R.id.widget_plus, context.getString(R.string.sleep_widget_more_time))
                v.setOnClickPendingIntent(R.id.widget_minus, service(context, VolumeService.ACTION_SLEEP_EXTEND, -STEP_MINUTES, 25))
                v.setOnClickPendingIntent(R.id.widget_plus, service(context, VolumeService.ACTION_SLEEP_EXTEND, STEP_MINUTES, 21))
            } else {
                v.setContentDescription(R.id.widget_minus, context.getString(R.string.sleep_widget_shorter))
                v.setContentDescription(R.id.widget_plus, context.getString(R.string.sleep_widget_longer))
                v.setOnClickPendingIntent(R.id.widget_minus, length(context, -1, 26))
                v.setOnClickPendingIntent(R.id.widget_plus, length(context, +1, 27))
            }

            // Start / stop: the whole face on the circle and the narrow tile, the ▶ / ■ button elsewhere.
            val main = if (running) service(context, VolumeService.ACTION_SLEEP_CANCEL, 0, 22)
            else service(context, VolumeService.ACTION_SLEEP_START, minutes, 23)
            val mainLabel = context.getString(if (running) R.string.sleep_stop else R.string.dim_timer_start)
            if (faceButton) {
                v.setOnClickPendingIntent(R.id.widget_face, main)
                v.setContentDescription(
                    R.id.widget_face,
                    "$mainLabel · " + if (running) context.getString(R.string.sleep_widget_until, time)
                    else context.getString(R.string.sleep_widget_minutes, minutes),
                )
                v.setOnClickPendingIntent(R.id.widget_root, openApp(context))
            } else {
                v.setTextViewText(R.id.widget_main, if (running) "■" else "▶")
                v.setContentDescription(R.id.widget_main, mainLabel)
                v.setOnClickPendingIntent(R.id.widget_main, main)
                // Tapping the rest of the tile or bar opens the app (to change the fade-out and more).
                v.setOnClickPendingIntent(R.id.widget_root, openApp(context))
            }
            return v
        }

        /** "75 min" with the unit smaller than the number, like a clock widget. */
        private fun smallUnit(text: String, number: String): CharSequence {
            val start = text.indexOf(number)
            if (start < 0) return text
            return android.text.SpannableString(text).apply {
                if (start > 0) setSpan(android.text.style.RelativeSizeSpan(0.45f), 0, start, 0)
                val end = start + number.length
                if (end < text.length) setSpan(android.text.style.RelativeSizeSpan(0.45f), end, text.length, 0)
            }
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context, 24,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
 * The same sleep-timer widget in its round style: a circle with a ring (2x2, three sizes so it always
 * fits the cell) or a small circle (1x1). Listed separately in the widget picker, so people can choose.
 */
class SleepWidgetRound : SleepWidget() {
    override val roundStyle = true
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
