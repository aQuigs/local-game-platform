package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Test

class LessonTest {
    private fun pile(name: String, place: PilePlace = PilePlace.AtSeat) = PileView(PileId(name), name, PileLayout.STACK, emptyList(), place)

    @Test
    fun scenesForLaterAreWorkedOutOnceAndNotForTheWords() {
        var worked = 0
        val scene = Scene(TableView(emptyList()), "Marbles fall")
        val shows = Illustration(later { listOf(scene).also { worked++ } }, "The marbles drop.")

        assertEquals("Pull a stick. The marbles drop.", Lesson("Pull a stick.", shows = shows).told)
        assertEquals(0, worked)

        repeat(2) { assertEquals(listOf(scene), shows.scenes) }
        assertEquals(1, worked)
    }

    @Test
    fun aPartOfABoardOfSquaresIsABoardOfItsOwn() {
        val board = TableView(listOf(pile("in", PilePlace.Cell(3, 4)), pile("out", PilePlace.Cell(2, 4)), pile("beside")))

        assertEquals(TableView(listOf(pile("in", PilePlace.Cell(0, 1)))), board.part(3..5, 3..5))
    }

    @Test
    fun aPartOfAPrintedBoardIsACloseLookThatStaysOnTheBoard() {
        val piles = listOf(pile("in", bare(110, 90, 8, 8)), pile("out", bare(20, 20, 8, 8)), pile("beside"))
        val part = TableView(piles, board = PrintedBoard.CHESS_FOR_THREE).part(100..130, 85..110)

        assertEquals(TableView(piles.take(1), board = PrintedBoard.CHESS_FOR_THREE, closely = bare(100, 85, 31, 26)), part)
    }
}
