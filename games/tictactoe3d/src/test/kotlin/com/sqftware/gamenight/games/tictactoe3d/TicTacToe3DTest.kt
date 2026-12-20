package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TicTacToe3DTest : GameContract<TicTacToe3DState>(TicTacToe3D) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val start = TicTacToe3DState(ann)

    /** The space so named: its shelf, row and column, each from 1. */
    private fun space(name: String) = name.map { it - '1' }.let { (shelf, row, column) -> Space(shelf, row, column) }

    private fun spaces(names: String) = names.split(' ').map(::space)

    /** Marbles placed in these spaces in turn, the first of them Ann's. */
    private fun TicTacToe3DState.place(names: String) = spaces(names).fold(this) { state, space ->
        TicTacToe3D.making(state, state.turn, TicTacToe3D.legalMoves(state, state.turn).single { it is Move.Play && it.to == space.pile })
    }

    private fun TicTacToe3DState.marked(glow: Glow) = TicTacToe3D.view(this, ann).piles.filter { it.glow[0] == glow }.map { it.id.name }.toSet()

    private fun wonBy(seat: Seat) = outcomeOf(listOf(setOf(seat), setOf(seat.other)))

    @Test
    fun thereAreAsManyLinesAsInACubeOfThree() {
        assertEquals(49, lines.size)
        assertEquals(mapOf(4 to 12, 5 to 6, 7 to 8, 13 to 1), spaces.groupingBy { space -> lines.count { space in it } }.eachCount())
    }

    @Test
    fun onlyTheFirstMarbleCannotGoInTheCenter() {
        assertEquals((spaces - center).map { it.pile }, TicTacToe3D.legalMoves(start, ann).map { (it as Move.Play).to })
        assertEquals(bob, start.place("111 222").marbles[center])
    }

    @Test
    fun aLineCountsWhicheverWayItGoes() {
        val lines = listOf("211 212 213", "111 121 131", "113 122 131", "123 223 323", "111 212 313", "131 221 311", "111 222 333", "113 222 331")

        for (line in lines) {
            val (first, second, third) = line.split(' ').sortedBy { it == "222" }
            val made = start.place("$first 312 $second 132 $third")

            assertEquals(line, line.split(' ').toSet(), made.marked(Glow.WON))
            assertEquals(line, "makes a line", made.said?.text)
            assertEquals(line, listOf(1, 0), listOf(ann, bob).map { made.lines(it).size })
            assertNull(line, TicTacToe3D.outcome(made))
        }
    }

    @Test
    fun aMarbleThatFinishesSeveralLinesHasThemAllCounted() {
        val made = start.place("111 211 112 212 123 231 133 233 113")

        assertEquals("makes 2 lines", made.said?.text)
        assertEquals(setOf("111", "112", "113", "123", "133"), made.marked(Glow.WON))
        assertEquals(2, made.lines(ann).size)
    }

    @Test
    fun whoeverHasMadeTheMostLinesWinsOnceEverySpaceIsFull() {
        val names = spaces.map { it.pile.name }
        val almost = start.place(names.dropLast(1).joinToString(" "))
        val full = almost.place(names.last())

        assertNull(TicTacToe3D.outcome(almost))
        assertEquals(wonBy(ann), TicTacToe3D.outcome(full))
        assertEquals("wins, 12 to 6", full.said?.text)
        assertEquals(full.lines(ann).flatten().map { it.pile.name }.toSet(), full.marked(Glow.WON))
        assertEquals(listOf(0, 0), listOf(ann, bob).map(full::left))
    }

    @Test
    fun asManyLinesEachIsATie() {
        val full = start.place("123 311 213 211 331 222 112 223 132 321 111 333 121 113 131 221 232 122 231 212 313 133 322 332 233 312 323")

        assertEquals(outcomeOf(listOf(setOf(ann, bob))), TicTacToe3D.outcome(full))
        assertEquals("It's a tie, 4 to 4", full.said?.text)
    }

    @Test
    fun theFirstLineWinsWhereTheTableSaysSo() {
        val quick = TicTacToe3D.start(2, Rules.DEFAULT.with(TicTacToe3D.firstLineOption, true), seed = 1)
        val won = quick.place("111 211 112 212 113")

        assertEquals(wonBy(quick.red), TicTacToe3D.outcome(won))
        assertEquals("wins with three in a line", won.said?.text)
    }

    @Test
    fun aMarbleSitsInTheSpaceItWasPutInAndClearOfThoseAroundIt() {
        val places = TicTacToe3D.view(start, ann).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { pile.id.name to it } }.toMap()

        assertEquals(PrintedBoard.SHELVES.outlines.keys, places.keys)
        for ((name, cell) in places) {
            // Its lower half, since it stands up from the shelf
            val foot = with(PrintedBoard.SHELVES) { Pair((cell.column + cell.columns / 2f) / columns * 1_000, (cell.row + cell.rows * 0.75f - (rows - columns)) / columns * 1_000) }
            assertEquals(name, 0f, PrintedBoard.SHELVES.outlines.getValue(name).far(foot.first, foot.second))
            assertTrue("$name is on the board", cell.row >= 0 && cell.row + cell.rows <= PrintedBoard.SHELVES.rows)
        }
    }

    @Test
    fun linesAreBlockedAndMissed() {
        // Bob takes the third of a row of Ann's and then makes one of his own, though Ann could have made one through all three shelves
        val names = "111 211 112 113 331 212 233 213"
        val moves = spaces(names).mapIndexed { turn, space -> Seat(turn % 2).let { it to Move.Play(TicTacToe3D.supply(it), listOf(if (it == ann) 13 - turn / 2 else 12 - turn / 2), space.pile) } }
        val results = TicTacToe3D.results(start.copy(endsAtLine = true), players = 2, *moves.toTypedArray())

        assertEquals(listOf(null, 1), results.line("Most lines at once"))
        assertEquals(listOf(0, 1), results.line("Lines blocked"))
        assertEquals(listOf(1, 0), results.line("Lines missed"))
    }
}
