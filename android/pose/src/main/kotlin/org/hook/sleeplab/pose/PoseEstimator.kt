package org.hook.sleeplab.pose

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker

/** One body landmark: position as a fraction of the picture, and how sure the model is that it is visible. */
class Landmark(val x: Float, val y: Float, val visibility: Float)

/**
 * Finds the most prominent person's 33 body landmarks in a picture (MediaPipe Pose
 * Landmarker, "full" model). Create it, use it and close it on one thread: the graphics
 * delegate is tied to the thread that made it. Runs entirely on the phone.
 *
 * It reports where joints are. It does not classify sleeping posture.
 */
class PoseEstimator(private val context: Context) {
    private var model: PoseLandmarker? = null
    var onGraphicsChip = true; private set

    private fun make(delegate: Delegate) = PoseLandmarker.createFromOptions(context,
        PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(delegate).build())
            .setRunningMode(RunningMode.IMAGE).setNumPoses(1).build())

    /** The landmarks, or null when nobody is found. */
    fun detect(bitmap: Bitmap): List<Landmark>? {
        val m = model ?: (try { make(Delegate.GPU) } catch (e: RuntimeException) { onGraphicsChip = false; make(Delegate.CPU) }).also { model = it }
        val result = try { m.detect(BitmapImageBuilder(bitmap).build()) } catch (e: RuntimeException) {
            if (!onGraphicsChip) throw e
            // The graphics delegate can fail at first use on some phones: fall back once.
            m.close(); onGraphicsChip = false
            make(Delegate.CPU).also { model = it }.detect(BitmapImageBuilder(bitmap).build())
        }
        return result.landmarks().firstOrNull()?.map { Landmark(it.x(), it.y(), it.visibility().orElse(1f)) }
    }

    fun close() { model?.close(); model = null }

    companion object {
        private const val MODEL = "pose_landmarker_full.task"
        /** A landmark counts as found above this visibility. */
        const val SEEN = 0.5f

        /** Pairs of landmarks to join when drawing a skeleton. */
        val CONNECTIONS = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 7, 0 to 4, 4 to 5, 5 to 6, 6 to 8, 9 to 10, 11 to 12, 11 to 13, 13 to 15,
            15 to 17, 15 to 19, 15 to 21, 17 to 19, 12 to 14, 14 to 16, 16 to 18, 16 to 20, 16 to 22, 18 to 20, 11 to 23, 12 to 24,
            23 to 24, 23 to 25, 24 to 26, 25 to 27, 26 to 28, 27 to 29, 28 to 30, 29 to 31, 30 to 32, 27 to 31, 28 to 32)

        private val PARTS = linkedMapOf("head" to listOf(0, 2, 5, 7, 8), "shoulders" to listOf(11, 12), "hips" to listOf(23, 24), "knees" to listOf(25, 26))

        /** Which body regions the model is confident it can see, as short text. */
        fun describe(points: List<Landmark>?, infrared: Boolean): String {
            // Measured 2026-12-17 in the browser: on infrared frames this model usually finds nobody,
            // and at a lower cutoff it draws a confident skeleton on bedding about half the time.
            val caveat = if (infrared) " (infrared picture: not reliable in the dark)" else ""
            if (points == null) return "no person found$caveat"
            return PARTS.entries.joinToString("  ") { (name, ids) ->
                val n = ids.count { points[it].visibility > SEEN }
                "$name ${if (n == ids.size) "✓" else if (n > 0) "partly" else "✗"}"
            } + caveat
        }

        /** True when the picture has no colour, which is how this camera's night picture arrives. */
        fun isInfrared(bitmap: Bitmap): Boolean {
            for (y in 1 until 9) for (x in 1 until 16) {
                val c = bitmap.getPixel(x * bitmap.width / 16, y * bitmap.height / 9)
                val r = (c shr 16) and 0xff; val g = (c shr 8) and 0xff; val b = c and 0xff
                if (kotlin.math.abs(r - g) > 10 || kotlin.math.abs(g - b) > 10) return false
            }
            return true
        }
    }
}
