package org.hook.sleeplab

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.hook.sleeplab.camera.CameraFeed
import org.hook.sleeplab.camera.Sink
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The one camera connection for the whole app, shared like [Live]: the screen holds it to
 * show the picture, a recording holds it to save the picture, and it closes when neither
 * wants it. Main thread only, except that sinks are called on the feed's thread.
 */
object Eye {
    var status = "Camera off"; private set
    val watchers = LinkedHashSet<() -> Unit>()
    private val sinks = CopyOnWriteArrayList<Sink>()
    private val holders = HashSet<String>()
    private var feed: CameraFeed? = null
    private val main = Handler(Looper.getMainLooper())

    fun url(context: Context): String? = context.getSharedPreferences("camera", Context.MODE_PRIVATE).getString("url", null)

    /** Returns false, and does nothing, when no camera address is set. */
    fun hold(context: Context, who: String): Boolean {
        val url = url(context) ?: return false
        holders += who
        if (feed == null) feed = CameraFeed(url, sinks) { text -> main.post { if (feed != null) { status = text; watchers.toList().forEach { it() } } } }.also { it.start() }
        return true
    }

    fun release(who: String) {
        if (!holders.remove(who) || holders.isNotEmpty()) return
        val f = feed; feed = null
        status = "Camera off"
        Thread { f?.stop() }.start()                 // closing waits on the network; keep the screen free
        watchers.toList().forEach { it() }
    }

    fun add(sink: Sink) { sinks += sink }
    fun remove(sink: Sink) { sinks -= sink }
}
