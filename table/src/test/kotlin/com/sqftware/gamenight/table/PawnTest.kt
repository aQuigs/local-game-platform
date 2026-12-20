package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class PawnTest {
    private val spots = listOf(listOf(-1, 5), listOf(7, -1))

    @Test
    fun aPawnGoesToASpotAndNoOtherDoes() {
        assertEquals(listOf(5, 7), spots.pawns.map { spots[it] }.filter { it > 0 })
        assertEquals(listOf(listOf(-1, 5), listOf(9, -1)), spots.with(Pawn(Seat(1), 0), 9))
    }

    @Test
    fun onlyThoseThatHadLeftAreSentBack() {
        assertEquals(listOf(Pawn(Seat(1), 0)), spots.sentBack(now = listOf(listOf(-1, 6), listOf(-1, -1)), start = -1))
    }
}
