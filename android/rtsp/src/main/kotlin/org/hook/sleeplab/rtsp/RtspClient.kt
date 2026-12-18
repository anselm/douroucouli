package org.hook.sleeplab.rtsp

import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.MessageDigest
import java.util.Base64

/** One picture: its H.264 NAL units (no start codes), in order. */
class AccessUnit(val nals: List<ByteArray>, val rtpTime: Long, val key: Boolean, val arrivedMillis: Long)

/** The camera's own statement that RTP time [rtpTime] was [cameraMillis] on its clock. */
class ClockReport(val cameraMillis: Long, val rtpTime: Long, val arrivedMillis: Long)

/**
 * A small RTSP client for an H.264 camera: video only, RTP inside the RTSP connection.
 * [run] blocks, delivering pictures until the stream ends, an error is thrown, or [stop]
 * is called from another thread. RTP times are unwrapped and count 90 000 to the second.
 */
class RtspClient(
    url: String,
    private val onUnit: (AccessUnit) -> Unit,
    private val onClock: (ClockReport) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val uri = URI(url)
    private val user = uri.userInfo?.substringBefore(':')
    private val password = uri.userInfo?.substringAfter(':', "")
    private val base = "rtsp://${uri.host}:${if (uri.port > 0) uri.port else 554}${uri.rawPath ?: ""}"
    @Volatile private var socket: Socket? = null
    private var out: OutputStream? = null
    private var cseq = 0
    private var realm: String? = null
    private var nonce: String? = null
    private var basic = false
    private var session: String? = null

    /** Parameter sets, from the camera's description and then from the stream itself. */
    @Volatile var sps: ByteArray? = null; private set
    @Volatile var pps: ByteArray? = null; private set

    fun stop() { try { socket?.close() } catch (e: IOException) { } }

    fun run() {
        val s = Socket()
        socket = s
        try {
            s.connect(InetSocketAddress(uri.host, if (uri.port > 0) uri.port else 554), 8000)
            s.soTimeout = 15000
            out = s.getOutputStream()
            val input = DataInputStream(s.getInputStream().buffered(1 shl 16))

            val sdp = request(input, "DESCRIBE", base, "Accept: application/sdp").body
            val video = sdp.substringAfter("m=video", "").substringBefore("\nm=")
            if (video.isEmpty()) throw IOException("The camera offers no video")
            if (!video.contains("H264", ignoreCase = true)) throw IOException("The camera's video is not H.264")
            Regex("sprop-parameter-sets=([^;\\s]+)").find(video)?.groupValues?.get(1)?.split(',')?.let { sets ->
                sets.getOrNull(0)?.let { sps = Base64.getDecoder().decode(it) }
                sets.getOrNull(1)?.let { pps = Base64.getDecoder().decode(it) }
            }
            val control = Regex("a=control:(\\S+)").find(video)?.groupValues?.get(1) ?: throw IOException("No video track in the description")
            val track = if (control.startsWith("rtsp://")) control else "$base/$control"

            val setup = request(input, "SETUP", track, "Transport: RTP/AVP/TCP;unicast;interleaved=0-1")
            session = setup.headers["session"]?.substringBefore(';') ?: throw IOException("The camera gave no session")
            request(input, "PLAY", base, "Range: npt=0.000-")

            read(input)
        } finally {
            try { s.close() } catch (e: IOException) { }
            socket = null
        }
    }

    private class Response(val code: Int, val headers: Map<String, String>, val body: String)

    private fun send(method: String, target: String, vararg extra: String) {
        val text = StringBuilder("$method $target RTSP/1.0\r\nCSeq: ${++cseq}\r\nUser-Agent: sleeplab\r\n")
        session?.let { text.append("Session: $it\r\n") }
        authorization(method, target)?.let { text.append("Authorization: $it\r\n") }
        extra.forEach { text.append(it).append("\r\n") }
        text.append("\r\n")
        synchronized(this) { out!!.write(text.toString().toByteArray()); out!!.flush() }
    }

    private fun request(input: DataInputStream, method: String, target: String, vararg extra: String): Response {
        send(method, target, *extra)
        var r = response(input)
        if (r.code == 401 && realm == null && !basic) {
            val challenge = r.headers["www-authenticate"] ?: throw IOException("The camera refused the login")
            if (challenge.startsWith("Basic", ignoreCase = true)) basic = true
            else {
                realm = Regex("realm=\"([^\"]*)\"").find(challenge)?.groupValues?.get(1)
                nonce = Regex("nonce=\"([^\"]*)\"").find(challenge)?.groupValues?.get(1)
            }
            if (user == null) throw IOException("The camera needs a user name and password")
            send(method, target, *extra)
            r = response(input)
        }
        if (r.code == 401) throw IOException("The camera refused the user name or password")
        if (r.code != 200) throw IOException("The camera answered $method with ${r.code}")
        return r
    }

    private fun authorization(method: String, target: String): String? {
        if (user == null) return null
        if (basic) return "Basic " + Base64.getEncoder().encodeToString("$user:$password".toByteArray())
        val r = realm ?: return null
        val n = nonce ?: return null
        val answer = md5("${md5("$user:$r:$password")}:$n:${md5("$method:$target")}")
        return "Digest username=\"$user\", realm=\"$r\", nonce=\"$n\", uri=\"$target\", response=\"$answer\""
    }

    private fun md5(s: String) = MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Reads one RTSP reply, discarding any media packets that arrive ahead of it. */
    private fun response(input: DataInputStream, first: Int = -1): Response {
        var b = if (first >= 0) first else input.readUnsignedByte()
        while (b == '$'.code) { input.readUnsignedByte(); input.skipBytes(input.readUnsignedShort()); b = input.readUnsignedByte() }
        val head = StringBuilder().append(b.toChar())
        while (!head.endsWith("\r\n\r\n")) { head.append(input.readUnsignedByte().toChar()); if (head.length > 16384) throw IOException("The camera sent something that is not RTSP") }
        val lines = head.trim().split("\r\n")
        val code = lines[0].split(' ').getOrNull(1)?.toIntOrNull() ?: throw IOException("The camera sent something that is not RTSP")
        val headers = lines.drop(1).associate { it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim() }
        val body = ByteArray(headers["content-length"]?.toIntOrNull() ?: 0).also { input.readFully(it) }
        return Response(code, headers, String(body))
    }

    private fun read(input: DataInputStream) {
        var nals = ArrayList<ByteArray>()
        var key = false
        var current = -1L          // unwrapped RTP time of the picture being collected
        var lastRaw = -1L
        var wraps = 0L
        var part: java.io.ByteArrayOutputStream? = null
        var kept = now()

        fun flush() {
            if (nals.isNotEmpty()) onUnit(AccessUnit(nals, current, key, now()))
            nals = ArrayList(); key = false
        }
        fun add(nal: ByteArray) {
            when (nal[0].toInt() and 0x1f) {
                7 -> sps = nal
                8 -> pps = nal
                5 -> key = true
            }
            nals += nal
        }

        while (true) {
            val b = input.readUnsignedByte()
            if (b != '$'.code) { response(input, b); continue }     // the reply to a keep-alive
            val channel = input.readUnsignedByte()
            val packet = ByteArray(input.readUnsignedShort()).also { input.readFully(it) }
            if (now() - kept > 20000) { kept = now(); send("GET_PARAMETER", base) }

            if (channel == 1) {       // RTCP: a sender report ties RTP time to the camera's clock
                if (packet.size >= 20 && (packet[1].toInt() and 0xff) == 200) {
                    fun u32(i: Int) = ((packet[i].toLong() and 0xff) shl 24) or ((packet[i + 1].toLong() and 0xff) shl 16) or ((packet[i + 2].toLong() and 0xff) shl 8) or (packet[i + 3].toLong() and 0xff)
                    val millis = (u32(8) - 2208988800L) * 1000 + (u32(12) * 1000 ushr 32)
                    val raw = u32(16)
                    val unwrapped = if (lastRaw < 0) raw else raw + (wraps + if (raw < lastRaw - (1L shl 31)) 1 else if (raw > lastRaw + (1L shl 31)) -1 else 0) * (1L shl 32)
                    onClock(ClockReport(millis, unwrapped, now()))
                }
                continue
            }
            if (channel != 0 || packet.size < 13) continue

            val csrc = packet[0].toInt() and 0x0f
            var at = 12 + 4 * csrc
            if (packet[0].toInt() and 0x10 != 0) { if (packet.size < at + 4) continue; at += 4 + 4 * (((packet[at + 2].toInt() and 0xff) shl 8) or (packet[at + 3].toInt() and 0xff)) }
            var end = packet.size
            if (packet[0].toInt() and 0x20 != 0) end -= packet[end - 1].toInt() and 0xff
            if (end <= at) continue
            val marker = packet[1].toInt() and 0x80 != 0
            val raw = ((packet[4].toLong() and 0xff) shl 24) or ((packet[5].toLong() and 0xff) shl 16) or ((packet[6].toLong() and 0xff) shl 8) or (packet[7].toLong() and 0xff)
            if (lastRaw >= 0 && raw < lastRaw - (1L shl 31)) wraps++
            lastRaw = raw
            val time = raw + wraps * (1L shl 32)
            if (time != current) { flush(); current = time }

            when (val type = packet[at].toInt() and 0x1f) {
                in 1..23 -> add(packet.copyOfRange(at, end))
                24 -> {       // several small units in one packet
                    var i = at + 1
                    while (i + 2 <= end) {
                        val n = ((packet[i].toInt() and 0xff) shl 8) or (packet[i + 1].toInt() and 0xff)
                        if (n == 0 || i + 2 + n > end) break
                        add(packet.copyOfRange(i + 2, i + 2 + n)); i += 2 + n
                    }
                }
                28 -> {       // one large unit across several packets
                    if (end < at + 2) continue
                    val fu = packet[at + 1].toInt()
                    if (fu and 0x80 != 0) part = java.io.ByteArrayOutputStream(end - at + 4096).also { it.write((packet[at].toInt() and 0xe0) or (fu and 0x1f)) }
                    part?.write(packet, at + 2, end - at - 2)
                    if (fu and 0x40 != 0) { part?.let { add(it.toByteArray()) }; part = null }
                }
                else -> throw IOException("Unsupported video packet type $type")
            }
            if (marker) flush()
        }
    }
}
