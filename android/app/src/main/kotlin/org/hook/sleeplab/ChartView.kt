package org.hook.sleeplab

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import org.hook.sleeplab.analysis.Dip

/**
 * Oxygen (and faintly, pulse) over a span of time, with falls shaded, movement ticked along the top and a cursor.
 * Touch picks a moment. With [pan] set, a drag slides the trace under the cursor instead, and a tap picks.
 */
class ChartView(context: Context) : View(context) {
    var times = LongArray(0); var spo2 = IntArray(0); var pulse = IntArray(0)
    var dips: List<Dip> = emptyList()
    var from = 0L; var to = 1L
    var cursor = 0L
    var labels = true
    /** Coloured strips along the bottom: from, to, colour. Used for posture. */
    var bands: List<Triple<Long, Long, Int>> = emptyList()
    private val band = Paint()
    /** Called with the chosen moment, and whether the finger has lifted. */
    var onPick: ((Long, Boolean) -> Unit)? = null
    var pan = false
    /** Start and end of each spell of movement. */
    var moves: List<Pair<Long, Long>> = emptyList()
    private val moved = Paint().apply { color = Color.rgb(200, 120, 255) }
    private var downX = 0f; private var base = 0L; private var dragging = false
    private var floor = 85

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
    private val faint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 110, 140); style = Paint.Style.STROKE; strokeWidth = 1f * d }
    private val grid = Paint().apply { color = Color.rgb(45, 45, 45); strokeWidth = 1f }
    private val shade = Paint().apply { color = Color.argb(90, 255, 140, 0) }
    private val mark = Paint().apply { color = Color.rgb(80, 170, 255); strokeWidth = 2f * d }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 11f * d }

    fun setData(t: LongArray, s: IntArray, p: IntArray, found: List<Dip>) {
        times = t; spo2 = s; pulse = p; dips = found
        floor = minOf(88, (s.filter { it > 0 }.minOrNull() ?: 88) - 1)
        invalidate()
    }

    private fun x(t: Long) = (t - from).toFloat() / (to - from).coerceAtLeast(1) * width
    private fun y(v: Int) = height - (v - floor).toFloat() / (100 - floor) * (height - 8 * d) - 4 * d

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(16, 16, 16))
        for (v in listOf(90, 95, 100)) if (v > floor) {
            c.drawLine(0f, y(v), width.toFloat(), y(v), grid)
            if (labels) c.drawText("$v", 4 * d, y(v) + 12 * d, text)
        }
        for (dip in dips) if (dip.end >= from && dip.start <= to) c.drawRect(x(dip.start), 0f, x(dip.end).coerceAtLeast(x(dip.start) + 2), height.toFloat(), shade)

        // Start a little before the window so the line enters from the edge.
        var i = times.binarySearch(from).let { if (it < 0) -it - 2 else it }.coerceAtLeast(0)
        val heart = Path(); val oxygen = Path()
        var penH = false; var penO = false
        while (i < times.size && times[i] <= to + 2000) {
            val px = x(times[i])
            if (pulse[i] > 0) { val py = height - (pulse[i] - 40).coerceIn(0, 100) / 100f * height * 0.5f; if (penH) heart.lineTo(px, py) else heart.moveTo(px, py); penH = true } else penH = false
            if (spo2[i] > 0) { if (penO) oxygen.lineTo(px, y(spo2[i])) else oxygen.moveTo(px, y(spo2[i])); penO = true } else penO = false
            i++
        }
        c.drawPath(heart, faint)
        c.drawPath(oxygen, line)
        for ((a, b, colour) in bands) if (b >= from && a <= to) { band.color = colour; c.drawRect(x(a).coerceAtLeast(0f), height - 7 * d, x(b).coerceAtMost(width.toFloat()), height.toFloat(), band) }
        for ((a, b) in moves) if (b >= from && a <= to) c.drawRect(x(a), 0f, x(b).coerceAtLeast(x(a) + 2 * d), 6 * d, moved)
        if (cursor in from..to) c.drawLine(x(cursor), 0f, x(cursor), height.toFloat(), mark)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val done = e.action == MotionEvent.ACTION_UP
        if (e.action != MotionEvent.ACTION_DOWN && e.action != MotionEvent.ACTION_MOVE && !done) return true
        parent?.requestDisallowInterceptTouchEvent(true)
        val under = from + ((e.x / width).coerceIn(0f, 1f) * (to - from)).toLong()
        if (!pan) { onPick?.invoke(under, done); return true }
        if (e.action == MotionEvent.ACTION_DOWN) { downX = e.x; base = cursor; dragging = false; return true }
        if (kotlin.math.abs(e.x - downX) > 10 * d) dragging = true
        if (dragging) onPick?.invoke(base - ((e.x - downX) / width * (to - from)).toLong(), done)
        else if (done) onPick?.invoke(under, true)
        return true
    }
}
