package org.hook.sleeplab.ring

/**
 * One reply to the LIVE command. SpO₂ and pulse were checked against the app's
 * display; perfusion and battery are plausible; state, finger and the waveform
 * are inferred. `unknown` is kept whole because motion is probably in it.
 */
class LiveReading(
    val seconds: Long,          // seconds into the ring's current measurement
    val state: Int,
    val fingerOn: Boolean,
    val spo2: Int?,             // percent
    val perfusion: Double?,     // percent
    val pulse: Int?,            // beats per minute
    val battery: Int,           // NOT battery: read 68, 98, then 0 for a whole night. Meaning unknown; name kept for the file format
    val unknown: ByteArray,
    val wave: ByteArray,        // pulse waveform; BEAT marks a heartbeat
) {
    /** Probably movement: 0 when the hand is still, rising to 3 in the captures so far. Unconfirmed. */
    val motion: Int get() = unknown[0].toInt() and 0xff

    companion object {
        const val BEAT = 0x9c
        private const val WAVE_AT = 24

        fun parse(p: ByteArray): LiveReading? {
            if (p.size < WAVE_AT) return null
            fun u(i: Int) = p[i].toInt() and 0xff
            val pulse = u(8) or (u(9) shl 8)
            return LiveReading(
                seconds = u(0).toLong() or (u(1).toLong() shl 8) or (u(2).toLong() shl 16) or (u(3).toLong() shl 24),
                state = u(4),
                fingerOn = u(5) != 0,
                spo2 = u(6).takeIf { it in 1..100 },
                perfusion = u(7).takeIf { it != 0xff }?.let { it / 10.0 },
                pulse = pulse.takeIf { it in 1..399 },
                battery = u(10),
                unknown = p.copyOfRange(11, WAVE_AT),
                wave = p.copyOfRange(WAVE_AT, p.size),
            )
        }
    }
}
