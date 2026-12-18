package org.hook.sleeplab

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.hook.sleeplab.store.NightStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The home screen. The ring is live whenever this is open, with a graph of the last five
 * minutes and one plain line each for the ring, the microphone and the camera, so it is
 * always clear what is and is not being captured. Start and finish a night; open past nights.
 */
class MainActivity : Activity(), Live.Watcher {
    private lateinit var picture: android.view.SurfaceView
    private var decoder: org.hook.sleeplab.camera.SurfaceDecoder? = null
    private lateinit var skeleton: PoseOverlay
    private var poseThread: android.os.HandlerThread? = null
    private var poseLine = "starting"
    private lateinit var oxygen: TextView
    private lateinit var detail: TextView
    private lateinit var chart: ChartView
    private lateinit var streams: TextView
    private lateinit var progress: TextView
    private lateinit var button: Button
    private lateinit var nights: LinearLayout
    private var listed = ""
    private val tick = Handler(Looper.getMainLooper())
    private val bluetooth = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        // Usable over the lock screen: starting and finishing a night should not need the PIN.
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (testBuild) intent?.getStringExtra("camera")?.let { getSharedPreferences("camera", MODE_PRIVATE).edit().putString("url", it.trim()).apply() }
        val d = resources.displayMetrics.density
        fun text(size: Float, color: Int, center: Boolean = true) = TextView(this).apply { textSize = size; setTextColor(color); gravity = if (center) Gravity.CENTER else Gravity.START; setPadding(40, 12, 40, 12) }
        picture = android.view.SurfaceView(this).apply {
            holder.addCallback(object : android.view.SurfaceHolder.Callback {
                override fun surfaceCreated(h: android.view.SurfaceHolder) {
                    decoder = org.hook.sleeplab.camera.SurfaceDecoder(h.surface).also { Eye.add(it) }
                    Eye.hold(this@MainActivity, "screen")
                }
                override fun surfaceChanged(h: android.view.SurfaceHolder, format: Int, w: Int, hh: Int) {}
                override fun surfaceDestroyed(h: android.view.SurfaceHolder) {
                    decoder?.let { Eye.remove(it); it.close() }; decoder = null
                    Eye.release("screen")
                }
            })
        }
        skeleton = PoseOverlay(this)
        oxygen = text(72f, Color.WHITE)
        detail = text(19f, Color.LTGRAY)
        chart = ChartView(this)
        streams = text(15f, Color.LTGRAY, center = false).apply { setLineSpacing(6 * d, 1f) }
        progress = text(15f, Color.GRAY)
        nights = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        button = Button(this).apply { textSize = 20f; setPadding(64, 32, 64, 32); setOnClickListener { pressed() } }
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT; val fill = LinearLayout.LayoutParams.MATCH_PARENT
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK); isFillViewport = true
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, (30 * d).toInt(), 0, (24 * d).toInt())
                addView(android.widget.FrameLayout(this@MainActivity).apply { addView(picture); addView(skeleton) }, LinearLayout.LayoutParams(fill, resources.displayMetrics.widthPixels * 9 / 16))
                addView(oxygen); addView(detail)
                addView(chart, LinearLayout.LayoutParams(fill, (130 * d).toInt()).apply { topMargin = 16; bottomMargin = 16 })
                addView(streams, LinearLayout.LayoutParams(fill, wrap))
                addView(button, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = 32; bottomMargin = 8 })
                addView(progress)
                addView(nights, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = 24 })
                addView(Button(this@MainActivity).apply { text = "Camera address"; textSize = 13f; setOnClickListener { askCamera() } }, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = 32 })
            })
        })
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent) }

    /** Commands arriving in an intent are honoured only in a debuggable build, so no other app can drive a released one. */
    private val testBuild get() = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0

    /** `adb shell am start -n org.hook.sleeplab/.MainActivity --es do start` (or `stop`) drives the app without touching it. */
    private fun command() {
        if (!testBuild) return
        val what = intent?.getStringExtra("do") ?: return
        intent.removeExtra("do")
        val recording = Recorder.snapshot.recording
        if (what == "start" && !recording) pressed()
        if (what == "stop" && recording) startService(Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP))
    }

    override fun onResume() { super.onResume(); command() }

    private fun allowed() = bluetooth.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    override fun onStart() {
        super.onStart()
        Recorder.onChange = { render() }
        Live.watchers += this
        Eye.watchers += eyeChanged
        val ask = (bluetooth + Manifest.permission.POST_NOTIFICATIONS + Manifest.permission.RECORD_AUDIO).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (ask.isNotEmpty()) requestPermissions(ask.toTypedArray(), 1)
        if (allowed()) Live.hold(this, "screen")
        startPose()
        every()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) { if (allowed()) Live.hold(this, "screen"); render() }

    override fun onStop() {
        super.onStop()
        Recorder.onChange = null; Live.watchers -= this; Live.release("screen"); Eye.watchers -= eyeChanged
        tick.removeCallbacksAndMessages(null)
        poseThread?.quitSafely(); poseThread = null
    }

    /**
     * A few times a second, copies the live picture at 640×360 and asks the pose model where
     * the body is. Everything here runs on one background thread, as the model requires.
     */
    private fun startPose() {
        val thread = android.os.HandlerThread("pose").also { it.start() }
        poseThread = thread
        val handler = Handler(thread.looper)
        val frame = android.graphics.Bitmap.createBitmap(640, 360, android.graphics.Bitmap.Config.ARGB_8888)
        var model: org.hook.sleeplab.pose.PoseEstimator? = null
        fun again(delay: Long, step: () -> Unit) { if (poseThread === thread) handler.postDelayed(step, delay) else { model?.close(); model = null } }
        lateinit var step: () -> Unit
        step = {
            if (!picture.holder.surface.isValid || !Eye.status.startsWith("Camera live")) {
                tick.post { skeleton.points = null; poseLine = "waiting for the camera" }
                again(1000, step)
            } else android.view.PixelCopy.request(picture, frame, { result ->
                if (result == android.view.PixelCopy.SUCCESS) try {
                    val m = model ?: org.hook.sleeplab.pose.PoseEstimator(applicationContext).also { model = it }
                    val began = android.os.SystemClock.elapsedRealtime()
                    val points = m.detect(frame)
                    val took = android.os.SystemClock.elapsedRealtime() - began
                    val text = org.hook.sleeplab.pose.PoseEstimator.describe(points, org.hook.sleeplab.pose.PoseEstimator.isInfrared(frame))
                    android.util.Log.d("SleepLab", "pose ${took}ms gpu=${m.onGraphicsChip} $text")
                    tick.post { skeleton.points = points; poseLine = text }
                } catch (e: Exception) {
                    android.util.Log.w("SleepLab", "pose failed", e)
                    tick.post { skeleton.points = null; poseLine = "not working: ${e.message ?: e.javaClass.simpleName}" }
                }
                again(250, step)
            }, handler)
        }
        handler.post(step)
    }

    override fun changed() = render()
    private val eyeChanged: () -> Unit = { render() }

    private fun every() { render(); tick.postDelayed({ every() }, 1000) }

    private fun pressed() {
        if (Recorder.snapshot.recording) {
            AlertDialog.Builder(this).setMessage("Finish this night's recording?")
                .setPositiveButton("Finish") { _, _ -> startService(Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)) }
                .setNegativeButton("Keep recording", null).show()
        } else if (allowed()) {
            startForegroundService(Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_START))
        }
    }

    private fun render() {
        val s = Recorder.snapshot
        val now = System.currentTimeMillis()
        val age = (now - Live.lastAt) / 1000
        val r = Live.last.takeIf { age < 5 }
        oxygen.text = r?.spo2?.let { "$it%" } ?: "--"
        detail.text = when {
            r == null -> ""
            r.pulse == null -> if (r.fingerOn) "Measuring" else "The ring is not on a finger"
            else -> "Pulse ${r.pulse}" + (r.perfusion?.let { "  ·  Perfusion $it%" } ?: "") + (if (r.motion > 0) "  ·  Moving" else "")
        }
        chart.times = Live.times.toLongArray(); chart.spo2 = Live.spo2.toIntArray(); chart.pulse = Live.pulse.toIntArray()
        chart.from = now - 5 * 60 * 1000; chart.to = now; chart.cursor = 0
        chart.invalidate()

        val ring = when {
            !allowed() -> "Bluetooth is not allowed for Sleep Lab. Allow it in Settings."
            r != null -> "Live, a reading every second" + (if (s.recording) "  ·  saving" else "  ·  not saving")
            Live.last != null && age < 3600 -> "${Live.state}  ·  last reading $age s ago"
            else -> Live.state
        }
        val hasCamera = getSharedPreferences("camera", MODE_PRIVATE).getString("url", null) != null
        streams.text = "Ring:  $ring\n" +
            "Microphone:  " + (if (s.recording) s.sound.removePrefix("Microphone ") else "starts with the night") + "\n" +
            "Pose:  $poseLine\n" +
            "Camera:  " + (if (!hasCamera) "no address set" else Eye.status.removePrefix("Camera").trim().trimStart(':').trim() + (if (s.recording && s.picture != "No camera set") "  ·  saving" else "  ·  not saving"))

        progress.text = if (!s.recording) "Nothing is being saved" else {
            val e = (now - s.startedAt) / 1000
            "Recording since ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(s.startedAt))}  ·  %d:%02d:%02d\n%d readings saved on this phone".format(e / 3600, e / 60 % 60, e % 60, s.readings) +
                (if (s.drops > 0) "  ·  ${s.drops} ring reconnections" else "")
        }
        button.text = if (s.recording) "Finish" else "Start night"

        val rows = NightStore(RecordingService.nightsDir(this)).list().take(8).map { n ->
            val length = n.end?.let { (it - n.start) / 60000 }
            val how = if (n.status == "Ready" && length != null) "$length min" else if (s.recording && n.start == s.startedAt) "recording" else "interrupted"
            Triple(n.id, how, "${SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault()).format(Date(n.start))}  ·  $how" + if (how == "recording") "" else "  ·  ${n.readings} readings")
        }
        // Rebuild the list only when it changes, so a tap is never lost to a redraw.
        val key = rows.joinToString("|") { it.third }
        if (key != listed) {
            listed = key
            nights.removeAllViews()
            for ((id, how, line) in rows) nights.addView(TextView(this).apply {
                text = line; textSize = 15f; setTextColor(if (how == "recording") Color.GRAY else Color.LTGRAY); gravity = Gravity.CENTER; setPadding(32, 22, 32, 22)
                if (how != "recording") setOnClickListener { startActivity(Intent(this@MainActivity, NightActivity::class.java).putExtra("id", id)) }
            })
        }
    }

    /** Asks for the camera's RTSP address. It holds the camera's password, so it stays in the app's private settings. */
    private fun askCamera() {
        val prefs = getSharedPreferences("camera", MODE_PRIVATE)
        val field = android.widget.EditText(this).apply { setText(prefs.getString("url", "rtsp://")); setSingleLine() }
        AlertDialog.Builder(this).setTitle("Camera address").setMessage("The camera's RTSP address, with its user name and password. Leave empty for no camera.")
            .setView(field)
            .setPositiveButton("Save") { _, _ ->
                field.text.toString().trim().let { v -> prefs.edit().apply { if (v.isEmpty() || v == "rtsp://") remove("url") else putString("url", v) }.apply() }
                if (decoder != null) { Eye.release("screen"); Eye.hold(this, "screen") }      // use the new address at once
            }
            .setNegativeButton("Cancel", null).show()
    }
}
