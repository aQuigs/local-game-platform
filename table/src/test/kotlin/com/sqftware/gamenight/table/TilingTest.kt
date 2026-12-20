package com.sqftware.gamenight.table

import com.sqftware.gamenight.table.Polyomino.I1
import com.sqftware.gamenight.table.Polyomino.I2
import com.sqftware.gamenight.table.Polyomino.I5
import com.sqftware.gamenight.table.Polyomino.L4
import com.sqftware.gamenight.table.Polyomino.V3
import com.sqftware.gamenight.table.Polyomino.W
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilingTest {
    private fun Laid.drawn() = List(rows) { row -> List(columns) { if (Square(x + it, y + row) in squares) '#' else '.' }.joinToString("") }

    @Test
    fun aSetHasEveryShapeOfOneToFiveSquaresOnceIn91Ways() {
        assertEquals(mapOf(1 to 1, 2 to 1, 3 to 2, 4 to 5, 5 to 12), Polyomino.entries.groupingBy { it.size }.eachCount())
        assertEquals("no two are the same shape", 91, Polyomino.entries.flatMap { shape -> shape.ways.map { shape.squares(it).toSet() } }.distinct().size)

        val ways = "I1 1, I2 2, I3 2, V3 4, I4 2, O4 1, T4 4, S4 4, L4 8, F 8, I5 2, L5 8, N 8, P 8, T5 4, U 4, V5 4, W 4, X 1, Y 8, Z5 4"
        assertEquals(ways.split(", ").associate { it.substringBefore(' ') to it.substringAfter(' ').toInt() }, Polyomino.entries.associate { it.name to it.ways.size })
    }

    @Test
    fun noTwoShapesTouchInEitherTray() {
        for (place in listOf(Polyomino::wide, Polyomino::tall)) {
            val covered = Polyomino.entries.associateWith { shape -> shape.squares(0).map { it.column + place(shape).first to it.row + place(shape).second } }

            for ((one, its) in covered) for ((other, others) in covered) {
                if (one != other) assertTrue("$one and $other", its.all { (x, y) -> others.all { (across, down) -> maxOf(abs(x - across), abs(y - down)) > 1.05f } })
            }
        }
    }

    @Test
    fun aPieceTurnsClockwiseAndFlipsFromLeftToRight() {
        val piece = Laid(0, L4, x = 5, y = 5)

        assertEquals(listOf("#.", "#.", "##"), piece.drawn())
        assertEquals(listOf("###", "#.."), piece.turned().drawn())
        assertEquals(listOf(".#", ".#", "##"), piece.flipped().drawn())
        assertEquals("as it lies, whichever way that is", listOf("###", "..#"), piece.turned().flipped().drawn())
    }

    @Test
    fun turnedAllTheWayAroundOrFlippedTwiceAPieceIsBackWhereItWas() {
        for (shape in Polyomino.entries) for (lie in 0..7) {
            val piece = Laid(0, shape, lie, 5, 5)

            assertEquals(piece, generateSequence(piece) { it.turned() }.elementAt(4))
            assertEquals(piece, piece.flipped().flipped())
        }
        assertEquals("about its middle", Laid(0, I5, 1, 7, 3), Laid(0, I5, 0, 5, 5).turned())
    }

    @Test
    fun aPieceHeldPastAnEdgeIsBroughtBackOnTheBoard() {
        assertEquals(Laid(0, I5, 0, 3, 7), Laid(0, I5, 0, 6, 9).on(8))
        assertEquals(Laid(0, I5, 1, 0, 0), Laid(0, I5, 1, -2, -1).on(8))
    }

    @Test
    fun aPieceIsPlacedWhereItCoversAStartAndNothingTaken() {
        val room = listOf("###.", "##*.", "*...", "....")

        assertEquals(setOf(Square(2, 1), Square(0, 2)), I1.placed(0, room).map { it.squares.single() }.toSet())
        assertEquals(setOf("2,1 3,1", "2,1 2,2", "0,2 1,2", "0,2 0,3"), I2.placed(0, room).map { piece -> piece.squares.joinToString(" ") { "${it.column},${it.row}" } }.toSet())
        assertFalse(W.placed(0, listOf("*#", "##")).any())
    }

    @Test
    fun aSeatsNextSetIsTheOneItLaysFromSoonest() {
        val sets = listOf(0, 1, 0, 1).map { TileSet(Dye.BLUE, Seat(it), listOf(I1)) }
        val board = Tiling(4, sets, turn = 1)

        assertEquals(listOf(2, 1), seats(2).map { board.next(setOf(it)) })
        assertEquals("but for one that is out", 0, board.copy(sets = sets.mapIndexed { at, set -> set.copy(isOut = at == 2) }).next(setOf(Seat(0))))
        assertEquals(null, board.copy(turn = null).next(setOf(Seat(0))))
    }
}
