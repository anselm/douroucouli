package org.hook.sleeplab.audio

import android.content.Context
import android.media.MediaRecorder
import java.io.File

/**
 * Records the microphone as AAC in files of about [segmentBytes] each, with no gap between them.
 * Android rolls files over by size, not time; at 32 kbit/s a minute is about 240 kB.
 * It asks [next] for each file, calls [started] at the moment a file begins receiving sound,
 * and calls [problem] if recording stops on its own. The caller must hold RECORD_AUDIO.
 *
 * 16 kHz mono keeps everything below 8 kHz, which covers snoring and breathing, at about
 * 15 MB an hour. The unprocessed source avoids the phone's noise suppression and automatic
 * gain, both of which would distort how loud a sound was.
 */
class AudioRecorder(
    private val context: Context,
    private val next: () -> File,
    private val started: (File) -> Unit,
    private val problem: (String) -> Unit,
    private val segmentBytes: Long = 2_400_000,
) {
    private var recorder: MediaRecorder? = null
    private var queued: File? = null

    fun start() {
        if (recorder != null) return
        val first = next()
        try {
            recorder = MediaRecorder(context).apply {
                setAudioSource(MediaRecorder.AudioSource.UNPROCESSED)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioChannels(1)
                setAudioEncodingBitRate(32000)
                setMaxFileSize(segmentBytes)
                setOutputFile(first)
                setOnInfoListener { r, what, _ ->
                    when (what) {
                        MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_APPROACHING ->
                            try { queued = next().also { r.setNextOutputFile(it) } } catch (e: Exception) { problem("cannot queue the next file: ${e.message}") }
                        MediaRecorder.MEDIA_RECORDER_INFO_NEXT_OUTPUT_FILE_STARTED -> queued?.let { started(it) }
                        MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED -> { stop(); problem("the file filled and no next file was ready; restarting"); start() }
                    }
                }
                setOnErrorListener { _, what, extra -> stop(); problem("recorder error $what/$extra") }
                prepare()
                start()
            }
            started(first)
        } catch (e: Exception) {
            recorder?.release(); recorder = null
            problem("could not start: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    fun stop() {
        val r = recorder ?: return
        recorder = null
        try { r.stop() } catch (e: RuntimeException) { /* nothing was recorded yet */ }
        r.release()
    }
}
