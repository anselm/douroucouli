package org.hook.sleeplab.rtsp

import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RtspTest {
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test fun readsPictureSizeFromAParameterSet() {
        // A common 1280x720 high-profile parameter set.
        assertEquals(Pair(1280, 720), Sps.size(hex("6764001fac2ca4014016ec0440000003004000000c83c60c9200")))
        assertEquals(null, Sps.size(hex("67")))
    }

    /** Only with RTSP_URL set. Watches the real camera for eight seconds. */
    @Test fun readsALiveCamera() {
        val url = System.getenv("RTSP_URL").orEmpty().trim().trim('"')
        if (url.isEmpty()) return
        var units = 0; var keys = 0; var bytes = 0L; var first = -1L; var last = 0L; var reports = 0
        var skew = 0L
        val client = RtspClient(url, { u ->
            units++; if (u.key) keys++; bytes += u.nals.sumOf { it.size }
            if (first < 0) first = u.rtpTime; last = u.rtpTime
        }, { c -> reports++; skew = c.arrivedMillis - c.cameraMillis })
        val t = thread { try { client.run() } catch (e: java.io.IOException) { println("ended: ${e.message}") } }
        Thread.sleep(8000); client.stop(); t.join(3000)
        println("pictures=$units key=$keys bytes=$bytes video_seconds=${(last - first) / 90000.0} size=${client.sps?.let { Sps.size(it) }} clock_reports=$reports arrival_minus_camera_ms=$skew")
        assertTrue(units > 40, "too few pictures: $units")
        assertTrue(keys >= 1, "no key picture")
        assertTrue(client.sps != null && client.pps != null)
    }
}
