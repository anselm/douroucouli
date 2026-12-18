package org.hook.sleeplab

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import org.hook.sleeplab.pose.Landmark
import org.hook.sleeplab.pose.PoseEstimator

/** Draws the skeleton the pose model found, over the camera picture. */
class PoseOverlay(context: Context) : View(context) {
    var points: List<Landmark>? = null
        set(value) { field = value; invalidate() }
    private val d = resources.displayMetrics.density
    private val bone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(133, 226, 201); strokeWidth = 2.5f * d }
    private val joint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 209, 133) }

    override fun onDraw(c: Canvas) {
        val p = points ?: return
        fun ok(i: Int) = p[i].visibility > PoseEstimator.SEEN
        for ((a, b) in PoseEstimator.CONNECTIONS) if (ok(a) && ok(b)) c.drawLine(p[a].x * width, p[a].y * height, p[b].x * width, p[b].y * height, bone)
        for (i in p.indices) if (ok(i)) c.drawCircle(p[i].x * width, p[i].y * height, 3.5f * d, joint)
    }
}
