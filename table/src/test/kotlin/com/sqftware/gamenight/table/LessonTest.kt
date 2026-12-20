package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class LessonTest {
    private fun pile(name: String, place: PilePlace = PilePlace.AtSeat) = PileView(PileId(name), name, PileLayout.STACK, emptyList(), place)

    @Test
    fun aPartOfABoardOfSquaresIsABoardOfItsOwn() {
        val board = TableView(listOf(pile("in", PilePlace.Cell(3, 4)), pile("out", PilePlace.Cell(2, 4)), pile("beside")))

        assertEquals(TableView(listOf(pile("in", PilePlace.Cell(0, 1)))), board.part(3..5, 3..5))
    }

    @Test
    fun aPartOfAPrintedBoardIsACloseLookThatStaysOnTheBoard() {
        val piles = listOf(pile("in", bare(110, 90, 8, 8)), pile("out", bare(20, 20, 8, 8)), pile("beside"))
        val part = TableView(piles, board = PrintedBoard.ROAD).part(100..130, 85..110)

        assertEquals(TableView(piles.take(1), board = PrintedBoard.ROAD, closely = bare(100, 85, 20, 15)), part)
    }
}
