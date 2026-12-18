package org.hook.sleeplab.rtsp

/** Reads the picture size out of an H.264 sequence parameter set (the NAL unit, header byte included). */
object Sps {
    private class Bits(private val d: ByteArray) {
        var at = 0
        fun bit(): Int { val b = (d[at shr 3].toInt() shr (7 - (at and 7))) and 1; at++; return b }
        fun bits(n: Int): Int { var v = 0; repeat(n) { v = (v shl 1) or bit() }; return v }
        fun ue(): Int { var zeros = 0; while (bit() == 0) zeros++; return (1 shl zeros) - 1 + bits(zeros) }
        fun se(): Int { val k = ue(); return if (k and 1 == 1) (k + 1) / 2 else -(k / 2) }
    }

    /** Width and height in pixels, or null if the bytes do not parse. */
    fun size(sps: ByteArray): Pair<Int, Int>? = try {
        // Drop the emulation-prevention bytes: 00 00 03 stands for 00 00.
        val clean = ArrayList<Byte>(sps.size)
        var zeros = 0
        for (i in 1 until sps.size) {
            val b = sps[i]
            if (zeros >= 2 && b.toInt() == 3) { zeros = 0; continue }
            zeros = if (b.toInt() == 0) zeros + 1 else 0
            clean += b
        }
        val r = Bits(clean.toByteArray() + ByteArray(8))
        val profile = r.bits(8); r.bits(16); r.ue()
        var chroma = 1
        if (profile in setOf(100, 110, 122, 244, 44, 83, 86, 118, 128, 138, 139, 134, 135)) {
            chroma = r.ue()
            if (chroma == 3) r.bit()
            r.ue(); r.ue(); r.bit()
            if (r.bit() == 1) for (i in 0 until if (chroma != 3) 8 else 12) if (r.bit() == 1) {
                var last = 8; var next = 8
                repeat(if (i < 6) 16 else 64) { if (next != 0) next = (last + r.se() + 256) % 256; if (next != 0) last = next }
            }
        }
        r.ue()
        when (r.ue()) { 0 -> r.ue(); 1 -> { r.bit(); r.se(); r.se(); repeat(r.ue()) { r.se() } } }
        r.ue(); r.bit()
        val wide = r.ue() + 1
        val tall = r.ue() + 1
        val frames = r.bit()
        if (frames == 0) r.bit()
        r.bit()
        var l = 0; var rt = 0; var t = 0; var b = 0
        if (r.bit() == 1) { l = r.ue(); rt = r.ue(); t = r.ue(); b = r.ue() }
        val ux = if (chroma == 1 || chroma == 2) 2 else 1
        val uy = (if (chroma == 1) 2 else 1) * (2 - frames)
        Pair(wide * 16 - ux * (l + rt), (2 - frames) * tall * 16 - uy * (t + b))
    } catch (e: RuntimeException) { null }
}
