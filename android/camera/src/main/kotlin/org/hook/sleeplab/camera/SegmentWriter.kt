package org.hook.sleeplab.camera

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import org.hook.sleeplab.rtsp.AccessUnit
import org.hook.sleeplab.rtsp.ClockReport
import org.hook.sleeplab.rtsp.Sps
import java.io.File
import java.nio.ByteBuffer

/**
 * Writes the camera's video exactly as the camera encoded it, in MP4 files of about
 * [segmentMillis] each, cut at key pictures.
 *
 * [started] gets each file, the phone's clock when its first picture arrived, and that
 * picture's RTP time. [clocks] gets the camera's clock reports, about one every ten
 * seconds. Together they place every picture on the camera's clock:
 *   camera time of a picture = report.cameraMillis + (picture RTP - report.rtpTime) / 90
 */
class SegmentWriter(
    private val next: () -> File,
    private val started: (file: File, arrivedMillis: Long, rtpTime: Long) -> Unit,
    private val clocks: (ClockReport) -> Unit,
    private val segmentMillis: Long = 5 * 60 * 1000,
) : Sink {
    private var muxer: MediaMuxer? = null
    private var track = 0
    private var firstRtp = 0L
    private var lastPts = -1L
    private var lastClock = 0L
    private var closed = false
    private val info = MediaCodec.BufferInfo()

    @Synchronized override fun picture(unit: AccessUnit, sps: ByteArray, pps: ByteArray) {
        if (closed) return
        val pictures = unit.nals.filter { val t = it[0].toInt() and 0x1f; t == 1 || t == 5 }
        if (pictures.isEmpty()) return
        if (muxer != null && unit.key && (unit.rtpTime - firstRtp) / 90 >= segmentMillis) finishFile()
        if (muxer == null) {
            if (!unit.key) return                                   // a file must begin on a key picture
            val size = Sps.size(sps) ?: return
            val file = next()
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, size.first, size.second).apply {
                setByteBuffer("csd-0", ByteBuffer.wrap(START + sps))
                setByteBuffer("csd-1", ByteBuffer.wrap(START + pps))
            }
            muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4).also { track = it.addTrack(format); it.start() }
            firstRtp = unit.rtpTime; lastPts = -1
            started(file, unit.arrivedMillis, unit.rtpTime)
        }
        val pts = (unit.rtpTime - firstRtp) * 1000000 / 90000
        if (pts <= lastPts) return
        lastPts = pts
        val data = ByteBuffer.allocate(pictures.sumOf { it.size + START.size })
        for (n in pictures) { data.put(START); data.put(n) }
        data.flip()
        info.set(0, data.limit(), pts, if (unit.key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
        muxer!!.writeSampleData(track, data, info)
    }

    override fun clock(report: ClockReport) {
        if (report.arrivedMillis - lastClock >= 10000) { lastClock = report.arrivedMillis; clocks(report) }
    }

    @Synchronized override fun ended() = finishFile()

    /** Finishes the current file and accepts nothing more. Safe from any thread. */
    @Synchronized fun close() { closed = true; finishFile() }

    private fun finishFile() {
        val m = muxer ?: return
        muxer = null
        try { m.stop() } catch (e: RuntimeException) { /* no pictures were written */ }
        m.release()
    }

    internal companion object { val START = byteArrayOf(0, 0, 0, 1) }
}
