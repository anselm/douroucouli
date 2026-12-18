package org.hook.sleeplab.analysis

import kotlin.test.Test
import kotlin.test.assertEquals

class MovesTest {
    @Test fun groupsNearbyMovementAndSplitsDistantMovement() {
        val t = LongArray(400) { it * 1000L }
        val m = IntArray(400)
        m[10] = 3; m[40] = 9; m[200] = 1; m[399] = 4
        val moves = findMoves(t, m)
        assertEquals(listOf(10_000L, 200_000L, 399_000L), moves.map { it.start })
        assertEquals(40_000L, moves[0].end); assertEquals(9, moves[0].peak)
        assertEquals(0, findMoves(t, IntArray(400)).size)
    }
}
