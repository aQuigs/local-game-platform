package com.sqftware.gamenight.table

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutlineTest {
    private val corner = Outline(listOf(Point(100, 900), Point(300, 900), Point(300, 800), Point(100, 800)))
    private val board = PrintedBoard.CHESS_FOR_THREE

    @Test
    fun aPointIsInAnOutlineOrSoFarFromItsNearestSide() {
        assertEquals(0f, corner.far(200f, 850f))
        assertEquals(50f, corner.far(200f, 950f), 0.01f)
        assertEquals("from its corner", 50f, corner.far(330f, 760f), 0.01f)
    }

    @Test
    fun whatIsAtTheFootOfABoardIsAtItsLeftAQuarterLater() {
        assertEquals(Point(0, 500), Point(500, 1_000).turned(1, sides = 4))
        assertEquals(Point(500, 0), Point(500, 1_000).turned(2, sides = 4))
        assertEquals(0f, corner.turned(1, sides = 4).far(150f, 200f))
        assertEquals(corner.corners, corner.turned(4, sides = 4).corners)
    }

    @Test
    fun aPartOfABoardHasAllThatItIsForAsLargeAsItCan() {
        val ends = listOf(bare(20, 100, 10, 10), bare(60, 150, 10, 10))
        val corners = listOf(bare(0, 0, 10, 10), bare(190, 190, 10, 10))

        assertEquals("in the middle", bare(5, 90, 80, 80), board.closeTo(ends))
        assertEquals("all of it", bare(0, 0, 200, 200), board.closeTo(corners))
        for (cells in listOf(ends, ends.take(1), corners.take(1), corners.drop(1), listOf(bare(30, 100, 110, 10)))) {
            val part = board.closeTo(cells)

            assertTrue("$part has $cells", cells.all { it in part })
            assertEquals("the shape of $part", board.rows / board.columns.toFloat(), part.rows / part.columns.toFloat(), 0.02f)
        }
    }
}
