package org.hook.sleeplab.analysis

import kotlin.test.Test
import kotlin.test.assertEquals

class DipsTest {
    private fun series(values: List<Int>) = Pair(LongArray(values.size) { it * 1000L }, values.toIntArray())

    @Test fun findsOneFallAndMeasuresIt() {
        val v = List(200) { 96 } + listOf(95, 94, 92, 91, 90, 89, 89, 90, 92, 94, 95, 96) + List(100) { 96 }
        val (t, s) = series(v)
        val d = findDips(t, s).single()
        assertEquals(89, d.low); assertEquals(7, d.drop)
        assertEquals(205_000, d.lowAt)
        assertEquals(true, d.start in 199_000..202_000)
        assertEquals(true, d.end in 209_000..212_000)
    }

    @Test fun ordinaryWobbleIsNotAFall() {
        val (t, s) = series(List(600) { 96 + (it % 3) - 1 })
        assertEquals(0, findDips(t, s).size)
    }

    @Test fun twoFallsAreCountedSeparatelyAndMissingReadingsAreSkipped() {
        val fall = listOf(94, 92, 90, 90, 90, 91, 93, 96)
        val v = List(150) { 97 } + fall + List(10) { -1 } + List(150) { 97 } + fall + List(50) { 97 }
        val (t, s) = series(v)
        assertEquals(2, findDips(t, s).size)
    }

    @Test fun aLowStartIsNotAFall() {
        val (t, s) = series(listOf(95, 95, 94, 92, 92) + List(300) { 92 })
        assertEquals(0, findDips(t, s).size)
    }

    @Test fun aBriefSingleLowReadingIsIgnored() {
        val (t, s) = series(List(200) { 96 } + listOf(92) + List(100) { 96 })
        assertEquals(0, findDips(t, s).size)
    }
}
