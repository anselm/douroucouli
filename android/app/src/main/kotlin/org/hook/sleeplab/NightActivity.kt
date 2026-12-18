package org.hook.sleeplab

import android.app.Activity
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import org.hook.sleeplab.analysis.Dip
import org.hook.sleeplab.analysis.findDips
import org.hook.sleeplab.store.Media
import org.hook.sleeplab.store.NightData
import org.hook.sleeplab.store.NightStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Review of one night: the oxygen trace with its falls marked, and the video and sound
 * of any moment. "Fall" buttons jump to a little over a minute before each low point,
 * because the finger reports late. "Move" buttons jump to just before each spell of movement
 * the ring reported, which is where posture usually changes.
 */
class NightActivity : Activity() {
    private lateinit var night: NightData
    private lateinit var video: VideoView
    private lateinit var label: TextView
    private lateinit var detail: ChartView
    private lateinit var whole: ChartView
    private lateinit var play: Button
    private var dips: List<Dip> = emptyList()
    private var moves: List<org.hook.sleeplab.analysis.Move> = emptyList()
    private var marks = ArrayList<org.hook.sleeplab.store.Label>()
    private lateinit var summary: TextView
    private lateinit var holding: TextView
    private val store by lazy { NightStore(RecordingService.nightsDir(this)) }
    private var cams: List<Media> = emptyList()
    private var mics: List<Media> = emptyList()
    private var cursor = 0L
    private var playing = false
    private var camFile: File? = null
    private var camReady = false
    private var micFile: File? = null
    private var sound: MediaPlayer? = null
    private val tick = Handler(Looper.getMainLooper())
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val loaded = intent.getStringExtra("id")?.let { store.load(it) }
        if (loaded == null || loaded.readings.isEmpty()) { finish(); return }
        night = loaded
        marks = ArrayList(store.labels(night.summary.id))
        val t = LongArray(night.readings.size) { night.readings[it].t }
        val s = IntArray(t.size) { night.readings[it].spo2 ?: -1 }
        val p = IntArray(t.size) { night.readings[it].pulse ?: -1 }
        dips = findDips(t, s)
        moves = org.hook.sleeplab.analysis.findMoves(t, IntArray(t.size) { night.readings[it].motion ?: 0 })
        val spells = moves.map { it.start to it.end }
        cams = night.media.filter { it.file.name.startsWith("cam-") }
        mics = night.media.filter { it.file.name.startsWith("mic-") }
        val first = t.first(); val last = t.last()
        cursor = first

        val d = resources.displayMetrics.density
        fun text(size: Float, color: Int) = TextView(this).apply { textSize = size; setTextColor(color); gravity = Gravity.CENTER; setPadding(24, 12, 24, 12) }
        video = VideoView(this).apply {
            setOnPreparedListener { mp -> camReady = true; mp.setVolume(0f, 0f); seekTo(offsetIn(cams, cursor)); if (playing) start() }
            setOnCompletionListener { cams.firstOrNull { it.t > (segment(cams, cursor)?.t ?: Long.MAX_VALUE) }?.let { seek(it.t) } ?: pause() }
            setOnErrorListener { _, _, _ -> camReady = false; label.text = "This video file cannot be played (it was probably cut off)"; true }
        }
        label = text(16f, Color.WHITE).apply { setLines(2) }     // fixed height, so the buttons below never move
        val found = dips
        detail = ChartView(this).apply { setData(t, s, p, found); moves = spells; pan = true; onPick = { at, done -> scrub(at, done) } }
        whole = ChartView(this).apply { setData(t, s, p, found); moves = spells; from = first; to = last; labels = false; onPick = { at, done -> scrub(at, done) } }
        play = Button(this).apply { text = "Play"; setOnClickListener { if (playing) pause() else { playing = true; text = "Pause"; seek(cursor) } } }
        summary = text(14f, Color.GRAY)
        holding = text(14f, Color.LTGRAY)
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT; val fill = LinearLayout.LayoutParams.MATCH_PARENT
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK); gravity = Gravity.CENTER_HORIZONTAL
            if (cams.isNotEmpty()) addView(video, LinearLayout.LayoutParams(fill, resources.displayMetrics.widthPixels * 9 / 16))
            addView(label)
            addView(detail, LinearLayout.LayoutParams(fill, (170 * d).toInt()))
            addView(View(this@NightActivity), LinearLayout.LayoutParams(fill, (6 * d).toInt()))
            addView(whole, LinearLayout.LayoutParams(fill, (70 * d).toInt()))
            addView(LinearLayout(this@NightActivity).apply {
                gravity = Gravity.CENTER; setPadding(0, 16, 0, 0)
                for ((name, by) in listOf("−5 min" to -300_000L, "−1 min" to -60_000L, "−10 s" to -10_000L, "+10 s" to 10_000L, "+1 min" to 60_000L, "+5 min" to 300_000L))
                    addView(Button(this@NightActivity).apply { text = name; isAllCaps = false; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(22, 0, 22, 0); setOnClickListener { seek(cursor + by) } })
            })
            addView(LinearLayout(this@NightActivity).apply {
                gravity = Gravity.CENTER
                addView(Button(this@NightActivity).apply { text = "◀ Fall"; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { jump(-1, dips.map { it.lowAt - LEAD }, "fall") } })
                addView(Button(this@NightActivity).apply { text = "◀ Move"; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { jump(-1, moves.map { it.start - BEFORE_MOVE }, "movement") } })
                addView(play)
                addView(Button(this@NightActivity).apply { text = "Move ▶"; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { jump(1, moves.map { it.start - BEFORE_MOVE }, "movement") } })
                addView(Button(this@NightActivity).apply { text = "Fall ▶"; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { jump(1, dips.map { it.lowAt - LEAD }, "fall") } })
            })
            addView(holding)
            addView(LinearLayout(this@NightActivity).apply {
                gravity = Gravity.CENTER
                for (name in POSTURES.keys) addView(Button(this@NightActivity).apply { text = name.replaceFirstChar { it.uppercase() }; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { mark(name) } })
                addView(Button(this@NightActivity).apply { text = "Erase"; textSize = 13f; minWidth = 0; minimumWidth = 0; setPadding(28, 0, 28, 0); setOnClickListener { mark(null) } })
            })
            addView(summary)
        }.let { column -> android.widget.ScrollView(this).apply { setBackgroundColor(Color.BLACK); addView(column) } })
        describe()
        seek(first)
    }

    /** Says the body is in [body] from the cursor onward; null erases the label in force at the cursor. */
    private fun mark(body: String?) {
        if (body == null) marks.lastOrNull { it.t <= cursor }?.let { marks.remove(it) }
        else {
            marks.removeAll { kotlin.math.abs(it.t - cursor) < 2000 }
            marks.add(org.hook.sleeplab.store.Label(cursor, body))
            marks.sortBy { it.t }
        }
        store.saveLabels(night.summary.id, marks)
        describe(); show()
    }

    /** The night in words, and falls by posture once any posture is labelled. */
    private fun describe() {
        val first = night.readings.first().t; val last = night.readings.last().t
        val low = night.readings.mapNotNull { it.spo2 }.minOrNull()
        val hours = (last - first) / 3600000.0
        val bands = marks.mapIndexed { i, m -> Triple(m.t, marks.getOrNull(i + 1)?.t ?: last, POSTURES[m.body] ?: Color.GRAY) }
        detail.bands = bands; whole.bands = bands; detail.invalidate(); whole.invalidate()
        val table = if (marks.isEmpty()) "" else "\n\nBy posture, charging each fall to the posture ${LEAD / 1000} seconds before its low:\n" +
            org.hook.sleeplab.analysis.fallsByPosture(marks.map { it.t to it.body }, first, last, dips, LEAD).joinToString("\n") { r ->
                val m = r.millis / 60000
                "${r.posture}:  ${m / 60} h ${m % 60} min  ·  ${r.falls} falls  ·  " + (r.perHour?.let { "%.1f an hour".format(it) } ?: "too little time for a rate")
            } + "\nOne night cannot show which posture is better."
        summary.text = "${clock.format(Date(first)).dropLast(3)} to ${clock.format(Date(last)).dropLast(3)}  ·  lowest oxygen ${low ?: "--"}%\n" +
            "${dips.size} falls of 3 points or more" + (if (hours > 0.25) "  ·  %.1f an hour".format(dips.size / hours) else "") +
            "\nA description of the trace, not a diagnosis" + table
    }

    private fun segment(list: List<Media>, t: Long) = list.lastOrNull { it.t <= t }
    private fun offsetIn(list: List<Media>, t: Long) = (t - (segment(list, t)?.t ?: t)).toInt().coerceAtLeast(0)

    /** While a finger drags a chart only the charts follow; the picture and sound move when it lifts. */
    private fun scrub(t: Long, done: Boolean) {
        if (done) { seek(t); return }
        if (playing) pause()
        cursor = t.coerceIn(night.readings.first().t, night.readings.last().t)
        show()
    }

    /** Moves everything to [t]: the charts, the picture and the sound. */
    private fun seek(t: Long) {
        cursor = t.coerceIn(night.readings.first().t, night.readings.last().t)
        val cam = segment(cams, cursor)
        if (cam != null) {
            if (cam.file != camFile) { camFile = cam.file; camReady = false; video.setVideoPath(cam.file.path) }
            else if (camReady) { video.seekTo(offsetIn(cams, cursor)); if (playing) video.start() }
        }
        hear()
        show()
    }

    private fun hear() {
        val mic = segment(mics, cursor)
        if (mic == null || !playing) { sound?.let { if (it.isPlaying) it.pause() }; if (mic == null) return }
        try {
            if (mic!!.file != micFile) {
                sound?.release()
                sound = MediaPlayer().apply { setDataSource(mic.file.path); prepare() }
                micFile = mic.file
            }
            sound?.let { it.seekTo(offsetIn(mics, cursor)); if (playing) it.start() }
        } catch (e: Exception) { sound?.release(); sound = null; micFile = null }
    }

    private fun pause() {
        playing = false; play.text = "Play"
        if (video.isPlaying) video.pause()
        sound?.let { if (it.isPlaying) it.pause() }
    }

    /** Goes to the next or previous of [targets], which are ascending moments. */
    private fun jump(direction: Int, targets: List<Long>, what: String) {
        val target = if (direction > 0) targets.firstOrNull { it > cursor + 2000 } else targets.lastOrNull { it < cursor - 5000 }
        if (target == null) { label.text = if (targets.isEmpty()) "No ${what}s in this night" else if (direction > 0) "No later $what" else "No earlier $what"; return }
        seek(target)
    }

    private fun show() {
        detail.from = cursor - WINDOW / 2; detail.to = cursor + WINDOW / 2; detail.cursor = cursor; detail.invalidate()
        whole.cursor = cursor; whole.invalidate()
        val i = night.readings.binarySearchBy(cursor) { it.t }.let { if (it < 0) (-it - 2).coerceAtLeast(0) else it }
        val r = night.readings[i]
        val dip = dips.firstOrNull { cursor in (it.lowAt - LEAD - 1000)..it.end }
        holding.text = "Body here:  " + (marks.lastOrNull { it.t <= cursor }?.body ?: "not labelled") + "   (a label holds until the next one)"
        label.text = "${clock.format(Date(cursor))}   ${r.spo2?.let { "$it%" } ?: "--"}   pulse ${r.pulse ?: "--"}" +
            (dip?.let { "\nfall to ${it.low}% at ${clock.format(Date(it.lowAt))}" } ?: "")
    }

    private fun every() {
        if (playing) {
            val cam = segment(cams, cursor); val mic = segment(mics, cursor)
            val now = when {
                cam != null && camReady && video.isPlaying -> cam.t + video.currentPosition
                mic != null && sound?.isPlaying == true -> mic.t + sound!!.currentPosition
                else -> cursor
            }
            if (now > cursor) {
                cursor = now
                if (segment(mics, cursor)?.file != micFile) hear()          // the sound rolled into its next file
                show()
            }
            if (cursor >= night.readings.last().t) pause()
        }
        tick.postDelayed({ every() }, 250)
    }

    override fun onStart() { super.onStart(); every() }
    override fun onStop() { super.onStop(); tick.removeCallbacksAndMessages(null); if (::play.isInitialized) pause() }
    override fun onDestroy() { sound?.release(); sound = null; super.onDestroy() }

    private companion object {
        const val LEAD = 75_000L; const val WINDOW = 600_000L; const val BEFORE_MOVE = 15_000L
        val POSTURES = linkedMapOf("back" to Color.rgb(220, 90, 80), "left" to Color.rgb(80, 150, 240), "right" to Color.rgb(90, 200, 130), "front" to Color.rgb(230, 200, 80), "sat up" to Color.rgb(150, 150, 150))
    }
}
