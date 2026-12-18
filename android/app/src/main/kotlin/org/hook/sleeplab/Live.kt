package org.hook.sleeplab

import android.content.Context
import org.hook.sleeplab.ring.LiveReading
import org.hook.sleeplab.ringble.RingClient

/**
 * The one ring connection for the whole app. The screen holds it while it is visible and
 * a recording holds it for the night, so the ring is live whenever either wants it and
 * released when neither does. It also keeps the last few minutes for the live graph.
 * Main thread only.
 */
object Live : RingClient.Listener {
    interface Watcher {
        fun reading(reading: LiveReading, atMillis: Long) {}
        fun link(up: Boolean) {}
        fun found(name: String) {}
        fun changed() {}
    }

    const val KEEP = 900          // readings kept for the graph: fifteen minutes
    val watchers = LinkedHashSet<Watcher>()
    var state = "Ring not in use"; private set
    var last: LiveReading? = null; private set
    var lastAt = 0L; private set
    val times = ArrayList<Long>(); val spo2 = ArrayList<Int>(); val pulse = ArrayList<Int>()
    private val holders = HashSet<String>()
    private var ring: RingClient? = null

    fun hold(context: Context, who: String) {
        holders += who
        if (ring != null) return
        val prefs = context.applicationContext.getSharedPreferences("ring", Context.MODE_PRIVATE)
        ring = RingClient(context.applicationContext, this, prefs.getString("name", null)).also { it.start() }
        remember = { name -> prefs.edit().putString("name", name).apply() }
    }

    fun release(who: String) {
        holders -= who
        if (holders.isNotEmpty()) return
        ring?.stop(); ring = null
        state = "Ring not in use"; last = null
        watchers.toList().forEach { it.changed() }
    }

    private var remember: (String) -> Unit = {}

    override fun onState(text: String) { if (ring == null) return; state = text; watchers.toList().forEach { it.changed() } }
    override fun onFound(name: String) { remember(name); watchers.toList().forEach { it.found(name) } }
    override fun onLink(up: Boolean) { watchers.toList().forEach { it.link(up) } }
    override fun onReading(reading: LiveReading, receivedAtMillis: Long) {
        last = reading; lastAt = receivedAtMillis
        times += receivedAtMillis; spo2 += reading.spo2 ?: -1; pulse += reading.pulse ?: -1
        if (times.size > KEEP) { times.removeAt(0); spo2.removeAt(0); pulse.removeAt(0) }
        watchers.toList().forEach { it.reading(reading, receivedAtMillis); it.changed() }
    }
}
