package org.hook.sleeplab.camera

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import org.hook.sleeplab.rtsp.AccessUnit
import org.hook.sleeplab.rtsp.Sps
import java.nio.ByteBuffer

/**
 * Shows the camera's pictures on a [Surface] as they arrive, with nothing buffered, so the
 * view is as close to live as the camera allows. If the decoder cannot keep up, pictures
 * are dropped until the next key picture; it never holds the feed back.
 */
class SurfaceDecoder(private val surface: Surface) : Sink {
    private var codec: MediaCodec? = null
    private var first = 0L
    private var closed = false
    private val info = MediaCodec.BufferInfo()

    @Synchronized override fun picture(unit: AccessUnit, sps: ByteArray, pps: ByteArray) {
        if (closed) return
        val pictures = unit.nals.filter { val t = it[0].toInt() and 0x1f; t == 1 || t == 5 }
        if (pictures.isEmpty()) return
        try {
            if (codec == null) {
                if (!unit.key) return
                val size = Sps.size(sps) ?: return
                val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, size.first, size.second).apply {
                    setByteBuffer("csd-0", ByteBuffer.wrap(SegmentWriter.START + sps))
                    setByteBuffer("csd-1", ByteBuffer.wrap(SegmentWriter.START + pps))
                    setInteger(MediaFormat.KEY_LOW_LATENCY, 1)
                }
                codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also { it.configure(format, surface, null, 0); it.start() }
                first = unit.rtpTime
            }
            val c = codec!!
            val i = c.dequeueInputBuffer(5000)
            if (i < 0) { release(); return }                        // behind: start again at the next key picture
            val buffer = c.getInputBuffer(i)!!
            buffer.clear()
            for (n in pictures) { buffer.put(SegmentWriter.START); buffer.put(n) }
            c.queueInputBuffer(i, 0, buffer.position(), (unit.rtpTime - first) * 1000000 / 90000, 0)
            while (true) {
                val o = c.dequeueOutputBuffer(info, 0)
                if (o >= 0) c.releaseOutputBuffer(o, true) else if (o != MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) break
            }
        } catch (e: RuntimeException) {
            release()
        }
    }

    @Synchronized override fun ended() = release()

    /** Stops drawing. Call before the surface goes away. Safe from any thread. */
    @Synchronized fun close() { closed = true; release() }

    private fun release() {
        val c = codec ?: return
        codec = null
        try { c.stop() } catch (e: RuntimeException) { }
        c.release()
    }
}
