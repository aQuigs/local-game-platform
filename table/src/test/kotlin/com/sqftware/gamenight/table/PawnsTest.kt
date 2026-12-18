package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PawnsTest {
    private val pawns = Pawns(PrintedBoard.CHUTES, TokenSheet.CHUTESPAWNS, size = 15, spots = listOf(-3 to 1, 3 to 0, -1 to -3, 0 to 2))

    private val PilePlace.Cell.foot get() = column + columns / 2 to row + rows

    @Test
    fun aPawnAloneStandsRightThereAndThoseThatShareAPlaceEachStandAtTheirSpot() {
        assertEquals(listOf(60 to 80, 30 to 40), pawns.places(listOf(60.0 to 80.0, 30.0 to 40.0)).map { it.foot })
        assertEquals(listOf(57 to 81, 63 to 80, 59 to 77, 60 to 82), pawns.places(List(4) { 60.0 to 80.0 }).map { it.foot })
    }

    @Test
    fun noTwoPawnsAreEverInTheVerySamePlace() {
        // Red and blue each share a point, three cells apart, which their spots take to the same cell
        val places = pawns.places(listOf(66.0 to 79.0, 60.0 to 80.0, 66.0 to 79.0, 60.0 to 80.0))

        assertEquals(4, places.toSet().size)
        assertEquals(listOf(63 to 80, 64 to 80), places.take(2).map { it.foot })
    }

    @Test
    fun aPawnIsNeverOffTheBoard() {
        val corners = listOf(-10.0 to -10.0, 130.0 to 0.0).map(pawns::place)

        assertEquals(listOf(0 to 0, PrintedBoard.CHUTES.columns - 15 to 0), corners.map { it.column to it.row })
        assertTrue(corners.all { it.columns == 15 && it.rows == 15 })
    }

    @Test
    fun aPawnIsInAnotherPileWhereverItGoes() {
        val (here, there) = listOf(60.0, 61.0).map { across -> pawns.piles(listOf(0.0 to 0.0, across to 80.0)) { "square" }[1] }

        assertTrue(here.id != there.id)
        assertEquals(listOf(Token(1001, "Blue pawn")), here.pieces)
    }
}
