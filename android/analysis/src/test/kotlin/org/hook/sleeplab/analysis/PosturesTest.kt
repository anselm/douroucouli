package org.hook.sleeplab.analysis

import kotlin.test.Test
import kotlin.test.assertEquals

class PosturesTest {
    private val hour = 3_600_000L
    private fun dip(low: Long) = Dip(low - 20_000, low, low + 20_000, 90, 5)

    @Test fun chargesEachFallToThePostureHeldBeforeIt() {
        val changes = listOf(hour to "back", 3 * hour to "left")
        // A fall whose low is 30 s after turning left still belongs to "back" with a 75 s lead.
        val dips = listOf(dip(2 * hour), dip(3 * hour + 30_000), dip(4 * hour), dip(30 * 60_000))
        val r = fallsByPosture(changes, 0, 5 * hour, dips, 75_000).associateBy { it.posture }
        assertEquals(2 * hour, r["back"]!!.millis); assertEquals(2, r["back"]!!.falls); assertEquals(1.0, r["back"]!!.perHour)
        assertEquals(2 * hour, r["left"]!!.millis); assertEquals(1, r["left"]!!.falls); assertEquals(0.5, r["left"]!!.perHour)
        assertEquals(hour, r["unlabelled"]!!.millis); assertEquals(1, r["unlabelled"]!!.falls)
    }

    @Test fun givesNoRateForAShortSpell() {
        val r = fallsByPosture(listOf(0L to "back", 10 * 60_000L to "left"), 0, hour, listOf(dip(5 * 60_000)), 0).associateBy { it.posture }
        assertEquals(null, r["back"]!!.perHour); assertEquals(1, r["back"]!!.falls)
        assertEquals(0.0, r["left"]!!.perHour)
    }
}
