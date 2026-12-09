// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo

/**
 * A simple upright slider (0..max, bottom = 0) for the bar next to the volume buttons, drawn like
 * the horizontal bar: a 6 dp rounded track, filled in the accent colour, with a round thumb.
 * Our own small view instead of a rotated SeekBar, so touch, size and TalkBack behave predictably.
 * TalkBack sees it as a slider and can move it with the volume gestures (scroll up / down).
 */
class VerticalSlider(context: Context, private val accent: Int) : View(context) {

    /** Called with the new value when the user moves the slider (not when [value] is set in code). */
    var onChange: ((Int) -> Unit)? = null
    var onTouchStart: (() -> Unit)? = null
    var onTouchEnd: (() -> Unit)? = null

    var max = 100
    var value = 0
        set(v) {
            val c = v.coerceIn(0, max)
            if (c != field) { field = c; invalidate() }
        }

    private val density = resources.displayMetrics.density
    private val trackW = 6 * density
    private val thumbR = 10 * density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x59FFFFFF }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val rect = RectF()

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private val trackTop get() = paddingTop + thumbR
    private val trackBottom get() = height - paddingBottom - thumbR
    private fun yFor(v: Int) = trackBottom - (trackBottom - trackTop) * v / max.coerceAtLeast(1)

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val r = trackW / 2
        rect.set(cx - r, trackTop, cx + r, trackBottom)
        canvas.drawRoundRect(rect, r, r, trackPaint)
        val y = yFor(value)
        rect.set(cx - r, y, cx + r, trackBottom)
        canvas.drawRoundRect(rect, r, r, fillPaint)
        canvas.drawCircle(cx, y, thumbR, fillPaint)
    }

    @SuppressLint("ClickableViewAccessibility") // TalkBack uses the scroll actions below
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                onTouchStart?.invoke()
                moveTo(e.y)
            }
            MotionEvent.ACTION_MOVE -> moveTo(e.y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> onTouchEnd?.invoke()
        }
        return true
    }

    private fun moveTo(y: Float) {
        val span = (trackBottom - trackTop).coerceAtLeast(1f)
        val v = (((trackBottom - y) / span) * max).toInt().coerceIn(0, max)
        if (v != value) {
            value = v
            onChange?.invoke(v)
        }
    }

    // ---------- accessibility: behave like a SeekBar ----------

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.SeekBar"
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0f, max.toFloat(), value.toFloat(),
        )
        if (value < max) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        if (value > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val delta = when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> 1
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> -1
            else -> return super.performAccessibilityAction(action, arguments)
        }
        val v = (value + delta).coerceIn(0, max)
        if (v != value) { value = v; onChange?.invoke(v) }
        return true
    }
}
