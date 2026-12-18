package org.hook.sleeplab.camera

import org.hook.sleeplab.rtsp.AccessUnit
import org.hook.sleeplab.rtsp.ClockReport
import org.hook.sleeplab.rtsp.RtspClient
import org.hook.sleeplab.rtsp.Sps
import java.util.concurrent.CopyOnWriteArrayList

/** Something that consumes the camera's pictures: a file writer, a screen. Called on the feed's thread. */
interface Sink {
    /** One picture, with the stream's current parameter sets. */
    fun picture(unit: AccessUnit, sps: ByteArray, pps: ByteArray)
    /** The camera's own clock against RTP time. */
    fun clock(report: ClockReport) {}
    /** The connection ended; whatever comes next starts afresh on a key picture. */
    fun ended() {}
}

/**
 * One connection to the camera, shared by every [Sink] in [sinks]. It reconnects by itself
 * after a failure. [status] gets plain-language lines, on the feed's thread.
 */
class CameraFeed(private val url: String, private val sinks: CopyOnWriteArrayList<Sink>, private val status: (String) -> Unit) {
    @Volatile private var running = false
    @Volatile private var client: RtspClient? = null
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "camera").also { it.start() }
    }

    fun stop() {
        running = false
        client?.stop()
        thread?.join(4000)
        thread = null
    }

    private fun loop() {
        while (running) {
            var live = false
            lateinit var c: RtspClient
            c = RtspClient(url, { u ->
                val sps = c.sps; val pps = c.pps
                if (sps != null && pps != null) {
                    if (!live && u.key) { live = true; status("Camera live" + (Sps.size(sps)?.let { " ${it.first}×${it.second}" } ?: "")) }
                    for (s in sinks) s.picture(u, sps, pps)
                }
            }, { r -> for (s in sinks) s.clock(r) })
            client = c
            try {
                status("Camera connecting")
                c.run()
            } catch (e: Exception) {
                if (running) status("Camera: ${e.message ?: e.javaClass.simpleName}. Trying again.")
            } finally {
                for (s in sinks) s.ended()
            }
            if (running) try { Thread.sleep(3000) } catch (e: InterruptedException) { }
        }
        status("Camera off")
    }
}
