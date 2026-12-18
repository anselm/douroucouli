package org.hook.sleeplab.analysis

/** A fall in oxygen: when it began, when it was lowest, when it recovered, and by how much. */
class Dip(val start: Long, val lowAt: Long, val end: Long, val low: Int, val drop: Int)

/**
 * Finds falls in SpO₂ of at least [minDrop] points below the highest value of the
 * preceding [baselineMillis], lasting at least [minMillis]. A fall ends when the value
 * comes back to within one point of that baseline, or after [maxMillis]. Nothing is
 * called a fall until there are [settleMillis] of readings to compare it with.
 *
 * This is a plain description of the trace, in the manner of the "3% desaturation"
 * counts that oximeter reports use. It is not a diagnosis and scores nothing.
 * [times] are milliseconds, ascending; [spo2] uses -1 where there was no reading.
 */
fun findDips(
    times: LongArray, spo2: IntArray,
    minDrop: Int = 3, baselineMillis: Long = 120_000, minMillis: Long = 5_000, maxMillis: Long = 180_000, settleMillis: Long = 30_000,
): List<Dip> {
    val out = ArrayList<Dip>()
    var from = 0                      // first index inside the baseline window
    var i = 0
    while (i < times.size) {
        val v = spo2[i]
        if (v < 0) { i++; continue }
        while (times[i] - times[from] > baselineMillis) from++
        var base = -1
        for (k in from until i) if (spo2[k] > base) base = spo2[k]
        if (base < 0 || v > base - minDrop) { i++; continue }

        // Walk back to where the fall began: the last reading at or above one below the baseline.
        var s = i
        while (s > from && (spo2[s - 1] < 0 || spo2[s - 1] < base - 1)) s--
        if (times[s] - times[from] < settleMillis) { i++; continue }     // too little before it to call it a fall
        var low = v; var lowAt = i; var e = i
        while (e + 1 < times.size && times[e + 1] - times[s] <= maxMillis) {
            e++
            val x = spo2[e]
            if (x < 0) continue
            if (x < low) { low = x; lowAt = e }
            if (x >= base - 1) break
        }
        if (times[e] - times[s] >= minMillis) out += Dip(times[s], times[lowAt], times[e], low, base - low)
        i = e + 1
        from = i.coerceAtMost(times.size - 1)     // the next baseline starts after this fall
    }
    return out
}
