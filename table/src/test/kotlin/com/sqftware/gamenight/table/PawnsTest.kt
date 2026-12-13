package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PawnsTest {
    private val pawns = Pawns(PrintedBoard.CHUTES, TokenSheet.CHUTESPAWNS, size = 16, spots = listOf(-3 to 1, 3 to 0, -1 to -3, 0 to 2))
    private val seats = List(4, ::Seat)

    /** Every cell that any point of the board, and some beside it, puts the pawn of [seat] in. */
    private fun everywhere(seat: Seat) = (-10..130).flatMap { across -> (-10..130).map { down -> pawns.place(seat, across.toDouble(), down.toDouble()) } }.toSet()

    @Test
    fun noTwoPawnsAreEverInTheVerySamePlace() {
        val places = seats.map(::everywhere)

        assertEquals(places.sumOf { it.size }, places.flatten().toSet().size)
        assertTrue(places.flatten().all { it.column >= 0 && it.column + it.columns <= PrintedBoard.CHUTES.columns && it.row >= 0 })
    }

    @Test
    fun aPawnStandsInTheMiddleOfItsPlaceByItsOwnSpot() {
        val feet = seats.map { pawns.place(it, 60.0, 80.0) }.map { it.column + it.columns / 2 to it.row + it.rows }

        assertEquals(listOf(57 to 81, 63 to 80, 59 to 77, 60 to 82), feet)
    }

    @Test
    fun aPawnIsInAnotherPileWhereverItGoes() {
        val (here, there) = listOf(60.0, 61.0).map { pawns.pile(Seat(1), pawns.place(Seat(1), it, 80.0), "square") }

        assertTrue(here.id != there.id)
        assertEquals(listOf(Token(1001, "Blue pawn")), here.pieces)
    }
}
