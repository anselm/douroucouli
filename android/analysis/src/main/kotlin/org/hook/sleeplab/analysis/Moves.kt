package org.hook.sleeplab.analysis

/** A spell of movement reported by the ring: readings above zero no more than a gap apart. */
class Move(val start: Long, val end: Long, val peak: Int)

/**
 * Groups the ring's movement readings into spells. A turn in bed usually shows as one spell,
 * so these are the moments worth looking at when labelling posture. [motion] below 1 is stillness.
 */
fun findMoves(times: LongArray, motion: IntArray, gapMillis: Long = 60_000): List<Move> {
    val out = ArrayList<Move>()
    var start = -1L; var end = -1L; var peak = 0
    for (i in times.indices) {
        if (motion[i] < 1) continue
        if (start >= 0 && times[i] - end > gapMillis) { out.add(Move(start, end, peak)); start = -1 }
        if (start < 0) { start = times[i]; peak = 0 }
        end = times[i]; peak = maxOf(peak, motion[i])
    }
    if (start >= 0) out.add(Move(start, end, peak))
    return out
}
