package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class PegboardTest {
    private val a = Seat(0)
    private val board = Pegboard(61, players = 2)

    @Test
    fun thePegBehindJumpsTheOneAheadAndStopsAtTheLastHole() {
        val pegged = board.pegging(a, 8).pegging(a, 2)

        assertEquals(listOf(listOf(8, 10), listOf(-1, 0)), pegged.pegs.values.toList())
        assertEquals(listOf(10, 0), pegged.scores.values.toList())
        assertEquals(61, pegged.pegging(a, 60).scores[setOf(a)])
        assertEquals(pegged, pegged.pegging(a, 0))
    }

    @Test
    fun aGameOfAnyLengthEndsInTheLastHole() = assertEquals(listOf(Peg.LAST, Peg.LAST), listOf(61, 121).map { target -> Pegboard(target, players = 2).pegging(a, target).view().pieces.maxOf { (it as Peg).hole } })
}
