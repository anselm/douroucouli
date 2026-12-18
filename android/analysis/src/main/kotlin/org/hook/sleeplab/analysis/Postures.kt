package org.hook.sleeplab.analysis

/** Time spent in one posture and the falls charged to it. */
class PostureRate(val posture: String, val millis: Long, val falls: Int) {
    /** Falls an hour, or null when there is under [MIN_MILLIS] in this posture: too little to give a rate. */
    val perHour: Double? get() = if (millis < MIN_MILLIS) null else falls * 3_600_000.0 / millis
    companion object { const val MIN_MILLIS = 20 * 60 * 1000L; const val UNLABELLED = "unlabelled" }
}

/**
 * Falls by posture. [changes] are the moments the posture changed, ascending, each holding
 * until the next. A fall is charged to the posture held [leadMillis] before its low point,
 * because the finger reports late. Time before the first change is "unlabelled".
 */
fun fallsByPosture(changes: List<Pair<Long, String>>, start: Long, end: Long, dips: List<Dip>, leadMillis: Long): List<PostureRate> {
    fun at(t: Long) = changes.lastOrNull { it.first <= t }?.second ?: PostureRate.UNLABELLED
    val time = LinkedHashMap<String, Long>(); val falls = HashMap<String, Int>()
    val edges = (listOf(start) + changes.map { it.first }.filter { it in (start + 1) until end } + listOf(end))
    for (i in 0 until edges.size - 1) time.merge(at(edges[i]), edges[i + 1] - edges[i], Long::plus)
    for (d in dips) falls.merge(at((d.lowAt - leadMillis).coerceAtLeast(start)), 1, Int::plus)
    return time.entries.map { PostureRate(it.key, it.value, falls[it.key] ?: 0) }.sortedByDescending { it.millis }
}
