package org.hook.sleeplab.ring

/** CRC-8, polynomial 0x07, as the ring uses to close every frame. */
fun crc8(bytes: ByteArray, from: Int = 0, to: Int = bytes.size): Int {
    var c = 0
    for (i in from until to) {
        c = c xor (bytes[i].toInt() and 0xff)
        repeat(8) { c = if (c and 0x80 != 0) ((c shl 1) xor 0x07) and 0xff else (c shl 1) and 0xff }
    }
    return c
}

/** Commands seen in the ViHealth capture of 2026-12-17. Only LIVE is understood well. */
object Command {
    const val STATE = 0x00
    const val LIVE = 0x04
    const val SET_CLOCK = 0xc0   // never sent by us: the phone's clock is not the reference
    const val INFO = 0xe1
}

/** A complete reply from the ring. */
class Reply(val command: Int, val sequence: Int, val payload: ByteArray)

/** Frame layout, both directions: a5 cmd ~cmd dir seq lenLo lenHi payload crc8. */
object Frame {
    const val START = 0xa5
    const val HEADER = 7

    fun request(command: Int, sequence: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val f = ByteArray(HEADER + payload.size + 1)
        f[0] = START.toByte()
        f[1] = command.toByte()
        f[2] = command.inv().toByte()
        f[3] = 0
        f[4] = sequence.toByte()
        f[5] = payload.size.toByte()
        f[6] = (payload.size shr 8).toByte()
        payload.copyInto(f, HEADER)
        f[f.size - 1] = crc8(f, 0, f.size - 1).toByte()
        return f
    }
}

/**
 * Joins Bluetooth notifications back into frames. A long reply arrives as several
 * notifications, only the first of which has a header. Bytes that cannot begin a
 * valid frame are skipped, so one damaged packet does not jam the stream.
 */
class FrameAssembler(private val maxPayload: Int = 4096) {
    private var buf = ByteArray(0)

    fun reset() { buf = ByteArray(0) }

    fun feed(bytes: ByteArray): List<Reply> {
        buf += bytes
        val out = ArrayList<Reply>()
        var at = 0
        while (true) {
            while (at < buf.size && (buf[at].toInt() and 0xff) != Frame.START) at++
            if (buf.size - at < Frame.HEADER + 1) break
            val cmd = buf[at + 1].toInt() and 0xff
            val n = (buf[at + 5].toInt() and 0xff) or ((buf[at + 6].toInt() and 0xff) shl 8)
            if ((buf[at + 2].toInt() and 0xff) != (cmd.inv() and 0xff) || n > maxPayload) { at++; continue }
            val end = at + Frame.HEADER + n
            if (buf.size < end + 1) break
            if (crc8(buf, at, end) != (buf[end].toInt() and 0xff)) { at++; continue }
            out += Reply(cmd, buf[at + 4].toInt() and 0xff, buf.copyOfRange(at + Frame.HEADER, end))
            at = end + 1
        }
        buf = buf.copyOfRange(at, buf.size)
        return out
    }
}
