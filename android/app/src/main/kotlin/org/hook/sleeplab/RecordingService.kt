package org.hook.sleeplab

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import android.Manifest
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import org.hook.sleeplab.audio.AudioRecorder
import org.hook.sleeplab.camera.SegmentWriter
import org.hook.sleeplab.ring.LiveReading
import org.hook.sleeplab.store.Night
import org.hook.sleeplab.store.NightStore
import java.io.File

/**
 * Records a night. It runs as a foreground service with a wake lock, so it keeps
 * going with the screen off, and it owns the ring connection and the night's files.
 */
class RecordingService : Service(), Live.Watcher {
    private var night: Night? = null
    private var wake: PowerManager.WakeLock? = null
    private var mic: AudioRecorder? = null
    private var sound = ""
    private var writer: SegmentWriter? = null
    private var heard = ""
    private val cameraChanged: () -> Unit = {
        if (Eye.status != heard) { heard = Eye.status; night?.event(System.currentTimeMillis(), heard.lowercase()); Log.i(TAG, heard) }
        publish()
    }
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A null intent means Android restarted us after killing the process: carry on with a new night.
        if (intent?.action == ACTION_STOP) finish("finished") else begin(intent == null)
        return START_STICKY
    }

    private fun begin(restarted: Boolean) {
        if (night != null) return
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Recording", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notice = Notification.Builder(this, CHANNEL).setContentTitle("Sleep Lab is recording")
            .setContentText("Reading the ring").setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentIntent(open).setOngoing(true).build()
        // Android only lets a microphone service start while the app is on screen, so after a
        // restart in the background the night carries on with the ring alone.
        val canHear = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val withMic = canHear && try {
            startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); true
        } catch (e: SecurityException) { false }
        if (!withMic) startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sleeplab:night")
            .also { it.acquire(16 * 3600 * 1000L) }
        val now = System.currentTimeMillis()
        night = NightStore(nightsDir(this)).create(if (restarted) "Night (resumed after a restart)" else "Night", now, "${Build.MANUFACTURER} ${Build.MODEL}")
            .also { it.event(now, if (restarted) "started again by Android" else "started") }
        Live.watchers += this
        Live.hold(this, "night")
        sound = if (!canHear) "Microphone not allowed" else if (!withMic) "Microphone unavailable after a restart" else "Microphone starting"
        if (withMic) night?.let { n ->
            mic = AudioRecorder(this, { n.newFile("mic", "m4a") }, { file -> n.mediaStarted(file, System.currentTimeMillis()); sound = "Microphone recording"; publish() },
                { problem -> n.event(System.currentTimeMillis(), "microphone: $problem"); sound = "Microphone stopped: $problem"; Log.w(TAG, "microphone: $problem"); publish() }, SEGMENT_BYTES)
                .also { it.start() }
        }
        night?.let { n ->
            val files = n.table("camera.csv", "file,arrived_ms,first_rtp")
            val clocks = n.table("camera-clock.csv", "camera_ms,rtp,arrived_ms")
            val w = SegmentWriter({ n.newFile("cam", "mp4") },
                { file, at, rtp -> n.mediaStarted(file, at); files("${file.name},$at,$rtp") },
                { c -> clocks("${c.cameraMillis},${c.rtpTime},${c.arrivedMillis}") })
            Eye.add(w)
            if (Eye.hold(this, "night")) {
                writer = w
                Eye.watchers += cameraChanged
                // Keep Wi-Fi awake with the screen off, or the camera's stream stalls.
                wifi = getSystemService(WifiManager::class.java).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "sleeplab:camera").also { it.acquire() }
            } else Eye.remove(w)
        }
        publish()
    }

    private fun finish(how: String) {
        Live.watchers -= this
        Live.release("night")
        mic?.stop(); mic = null
        val n = night; night = null
        Eye.watchers -= cameraChanged
        writer?.let { Eye.remove(it); it.close(); Eye.release("night") }; writer = null
        wifi?.let { if (it.isHeld) it.release() }; wifi = null
        n?.close(System.currentTimeMillis(), how)
        wake?.let { if (it.isHeld) it.release() }; wake = null
        Recorder.set(Recorder.Snapshot())
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { if (night != null) finish("service destroyed"); super.onDestroy() }

    override fun found(name: String) { night?.event(System.currentTimeMillis(), "found $name") }

    override fun link(up: Boolean) { night?.event(System.currentTimeMillis(), if (up) "connected" else "disconnected", drop = !up) }

    override fun reading(reading: LiveReading, atMillis: Long) {
        val n = night ?: return
        n.reading(reading, atMillis)
        if (n.readings % 60 == 1) Log.i(TAG, "reading ${n.readings}: spo2=${reading.spo2} pulse=${reading.pulse}")
        publish()
    }

    private fun publish() {
        val n = night ?: return
        Recorder.set(Recorder.Snapshot(true, n.start, n.readings, n.drops, sound, if (writer == null) "No camera set" else Eye.status))
    }

    companion object {
        const val ACTION_START = "org.hook.sleeplab.START"
        const val ACTION_STOP = "org.hook.sleeplab.STOP"
        private const val CHANNEL = "recording"
        private const val SEGMENT_BYTES = 2_400_000L   // about ten minutes of sound per file
        private const val TAG = "SleepLab"

        /** Shared storage that belongs to the app, so a computer can copy nights off over USB or adb. */
        fun nightsDir(context: Context) = File(context.getExternalFilesDir(null), "nights")
    }
}
