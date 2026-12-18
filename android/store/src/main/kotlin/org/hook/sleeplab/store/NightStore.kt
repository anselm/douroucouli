package org.hook.sleeplab.store

import org.hook.sleeplab.ring.LiveReading
import java.io.BufferedWriter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** One stored ring reading. [motion] is the first undecoded byte, which rises when the hand moves. */
class Reading(val t: Long, val spo2: Int?, val pulse: Int?, val motion: Int?)

/** A posture, entered by hand, that holds from [t] until the next label. */
class Label(val t: Long, val body: String)

/** A sound or video file and the moment it began. */
class Media(val t: Long, val file: File)

class NightData(val summary: Summary, val readings: List<Reading>, val media: List<Media>)

/** What the list of nights needs to know about one night. */
class Summary(val id: String, val title: String, val start: Long, val end: Long?, val readings: Int, val drops: Int, val status: String)

/**
 * One folder per night under [root]:
 *   run.json    what, when, how it ended
 *   ring.csv    one row per reading, stamped with this device's clock
 *   wave.csv    the ring's pulse waveform, hex, one row per reading
 *   events.csv  connects, disconnects, start, finish
 *   media.csv   when each sound or video file began
 *   mic-NNNNN.m4a and so on: the media files themselves
 * All times are milliseconds since 1970 UTC.
 */
class NightStore(private val root: File) {

    fun create(title: String, startMillis: Long, device: String): Night {
        val stamp = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        var id = stamp.format(Date(startMillis))
        while (File(root, id).exists()) id += "x"
        val dir = File(root, id)
        if (!dir.mkdirs()) throw IllegalStateException("Cannot create ${dir.path}")
        return Night(dir, id, title, startMillis, device)
    }

    fun list(): List<Summary> = (root.listFiles() ?: emptyArray())
        .mapNotNull { dir -> File(dir, "run.json").takeIf { it.isFile }?.let { parse(it.readText()) } }
        .sortedByDescending { it.start }

    /** Everything the review screen needs from one night, or null if there is no such night. */
    fun load(id: String): NightData? {
        val dir = File(root, id)
        val summary = File(dir, "run.json").takeIf { it.isFile }?.let { parse(it.readText()) } ?: return null
        fun rows(name: String) = File(dir, name).takeIf { it.isFile }?.readLines()?.drop(1)?.map { it.split(',') } ?: emptyList()
        val readings = rows("ring.csv").mapNotNull { c ->
            Reading(c.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null, c.getOrNull(2)?.toIntOrNull(), c.getOrNull(3)?.toIntOrNull(),
                c.getOrNull(8)?.take(2)?.toIntOrNull(16))
        }
        val media = rows("media.csv").mapNotNull { c -> Media(c.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null, File(dir, c.getOrNull(1) ?: return@mapNotNull null)) }
        return NightData(summary, readings, media.filter { it.file.length() > 0 })
    }

    /** Hand-entered posture changes for a night: each holds from its moment until the next. Kept in labels.csv. */
    fun labels(id: String): List<Label> = File(File(root, id), "labels.csv").takeIf { it.isFile }?.readLines()?.drop(1)
        ?.mapNotNull { line -> line.split(',').let { c -> Label(c.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null, c.getOrNull(1) ?: return@mapNotNull null) } }
        ?.sortedBy { it.t } ?: emptyList()

    fun saveLabels(id: String, labels: List<Label>) {
        val dir = File(root, id)
        val tmp = File(dir, "labels.csv.tmp")
        tmp.writeText("time_ms,body\n" + labels.sortedBy { it.t }.joinToString("") { "${it.t},${it.body.replace(',', ' ')}\n" })
        if (!tmp.renameTo(File(dir, "labels.csv"))) throw IllegalStateException("Cannot save labels.csv")
    }

    private fun parse(json: String): Summary? {
        fun text(key: String) = Regex("\"$key\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)
        fun number(key: String) = Regex("\"$key\":\\s*(-?\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull()
        return Summary(
            id = text("id") ?: return null,
            title = (text("title") ?: "").replace("\\\"", "\"").replace("\\\\", "\\"),
            start = number("start") ?: return null,
            end = number("end"),
            readings = (number("readings") ?: 0).toInt(),
            drops = (number("drops") ?: 0).toInt(),
            status = text("status") ?: "",
        )
    }
}

/** A night being recorded. Safe to call from any one thread at a time. */
class Night internal constructor(val dir: File, val id: String, private val title: String, val start: Long, private val device: String) {
    var readings = 0; private set
    var drops = 0; private set
    private var end: Long? = null
    private var status = "Recording"
    private val ring = writer("ring.csv", "time_ms,ring_seconds,spo2,pulse,perfusion,battery,state,finger,extra")
    private val wave = writer("wave.csv", "time_ms,samples_hex")
    private val events = writer("events.csv", "time_ms,event")
    private val media = writer("media.csv", "time_ms,file")
    private val counters = HashMap<String, Int>()
    private val tables = ArrayList<BufferedWriter>()

    init { saveManifest() }

    private fun writer(name: String, header: String): BufferedWriter =
        File(dir, name).bufferedWriter().also { it.write(header); it.newLine() }

    @Synchronized fun reading(r: LiveReading, atMillis: Long) {
        ring.write("$atMillis,${r.seconds},${r.spo2 ?: ""},${r.pulse ?: ""},${r.perfusion ?: ""},${r.battery},${r.state},${if (r.fingerOn) 1 else 0},${hex(r.unknown)}")
        ring.newLine()
        wave.write("$atMillis,${hex(r.wave)}")
        wave.newLine()
        readings++
        if (readings % FLUSH_EVERY == 0) flush()
    }

    /** A line for the record: "connected", "disconnected", and so on. A drop is counted when [drop] is true. */
    @Synchronized fun event(atMillis: Long, text: String, drop: Boolean = false) {
        if (drop) drops++
        events.write("$atMillis,${text.replace(',', ';').replace('\n', ' ')}")
        events.newLine()
        flush()
    }

    /** The next file for a stream of media, such as mic-00003.m4a. Nothing is written until the caller does. */
    @Synchronized fun newFile(prefix: String, extension: String): File {
        val n = counters.getOrDefault(prefix, 0)
        counters[prefix] = n + 1
        return File(dir, "%s-%05d.%s".format(prefix, n, extension))
    }

    /** A further CSV file in the night's folder. Returns the function that appends a row to it. */
    @Synchronized fun table(name: String, header: String): (String) -> Unit {
        val w = writer(name, header).also { tables += it }
        return { row -> synchronized(this) { w.write(row); w.newLine() } }
    }

    /** Records the moment a media file began, so it can be placed on the night's timeline. */
    @Synchronized fun mediaStarted(file: File, atMillis: Long) {
        media.write("$atMillis,${file.name}"); media.newLine(); media.flush()
    }

    @Synchronized fun flush() {
        ring.flush(); wave.flush(); events.flush(); tables.forEach { it.flush() }
        saveManifest()
    }

    @Synchronized fun close(endMillis: Long, how: String) {
        end = endMillis
        status = "Ready"
        events.write("$endMillis,$how"); events.newLine()
        ring.close(); wave.close(); events.close(); media.close(); tables.forEach { it.close() }
        saveManifest()
    }

    private fun saveManifest() {
        val json = buildString {
            append("{\n")
            append("  \"id\": \"$id\",\n")
            append("  \"title\": \"${title.replace("\\", "\\\\").replace("\"", "\\\"").replace(Regex("[\\u0000-\\u001f]"), " ")}\",\n")
            append("  \"device\": \"${device.replace("\"", "'")}\",\n")
            append("  \"start\": $start,\n")
            end?.let { append("  \"end\": $it,\n") }
            append("  \"readings\": $readings,\n")
            append("  \"drops\": $drops,\n")
            append("  \"status\": \"$status\"\n}\n")
        }
        val tmp = File(dir, "run.json.tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(File(dir, "run.json"))) throw IllegalStateException("Cannot save run.json")
    }

    private fun hex(b: ByteArray) = buildString(b.size * 2) { for (x in b) append(HEX[(x.toInt() shr 4) and 15]).append(HEX[x.toInt() and 15]) }

    private companion object { const val FLUSH_EVERY = 10; const val HEX = "0123456789abcdef" }
}
