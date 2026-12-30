package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.seenAt
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.turns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TicTacToe3DTest : GameContract<TicTacToe3DState>(TicTacToe3D) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val start = TicTacToe3DState(ann)
    private val start4D = TicTacToe3DState(ann, isIn4D = true)
    private val in4D = Rules.DEFAULT.with(TicTacToe3D.fourthOption, true)

    /** The space so named: its shelf, row and column, each from 1. */
    private fun space(name: String) = name.map { it - '1' }.let { (shelf, row, column) -> Space(shelf, row, column) }

    private fun spaces(names: String) = names.split(' ').map(::space)

    /** Marbles placed in these spaces in turn, the first of them Ann's. */
    private fun TicTacToe3DState.place(names: String) = spaces(names).fold(this) { state, space ->
        TicTacToe3D.making(state, state.turn, TicTacToe3D.legalMoves(state, state.turn).single { it is Move.Play && it.to == space.pile })
    }

    /** What there is to know of the game once marbles were placed in these spaces in turn, the first of them Ann's. */
    private fun TicTacToe3DState.results(names: String): Results {
        val moves = spaces(names).mapIndexed { turn, space -> Seat(turn % players).let { it to Move.Play(TicTacToe3D.supply(it), listOf(left(it) - 1 - turn / players), space.pile) } }

        return TicTacToe3D.results(this, players, *moves.toTypedArray())
    }

    private fun TicTacToe3DState.marked(glow: Glow) = TicTacToe3D.view(this, ann).piles.filter { it.glow[0] == glow }.map { it.id.name }.toSet()

    /** Ann makes this [line], with Bob's marbles in these spaces meanwhile. */
    private fun assertCounts(line: String, from: TicTacToe3DState, vararg bobs: String) {
        val (first, second, third) = line.split(' ').sortedBy { it == "222" }
        val made = from.place("$first ${bobs[0]} $second ${bobs[1]} $third")

        assertEquals(line, line.split(' ').toSet(), made.marked(Glow.WON))
        assertEquals(line, "makes a line", made.said?.text)
        assertEquals(line, listOf(1, 0), listOf(ann, bob).map { made.lines(it).size })
        assertNull(line, TicTacToe3D.outcome(made))
    }

    private fun wonBy(seat: Seat) = outcomeOf(listOf(setOf(seat), setOf(seat.other)))

    private fun Shelves.spacesByLines() = spaces.groupingBy { space -> lines.count { space in it } }.eachCount()

    @Test
    fun thereAreAsManyLinesAsInACubeOfThree() {
        assertEquals(49, Shelves.ONE_SET.lines.size)
        assertEquals(mapOf(4 to 12, 5 to 6, 7 to 8, 13 to 1), Shelves.ONE_SET.spacesByLines())
    }

    @Test
    fun in4DThereAreAllTheLinesButThe40ThroughTheVeryMiddle() {
        assertEquals((5 * 5 * 5 * 5 - 3 * 3 * 3 * 3) / 2 - 40, Shelves.THREE_SETS.lines.size)
        assertEquals(mapOf(14 to 16, 7 to 32, 6 to 24, 13 to 8), Shelves.THREE_SETS.spacesByLines())
    }

    @Test
    fun onlyTheFirstMarbleCannotGoInTheCenter() {
        val center = Shelves.ONE_SET.center

        assertEquals((Shelves.ONE_SET.spaces - center).map { it.pile }, TicTacToe3D.legalMoves(start, ann).map { (it as Move.Play).to })
        assertEquals(bob, start.place("111 222").marbles[center])
    }

    @Test
    fun in4DNoMarbleEverGoesInTheVeryMiddle() {
        val center = Shelves.THREE_SETS.center

        assertEquals("Middle set, middle shelf, middle center", Shelves.THREE_SETS.title(center))
        for ((state, open) in listOf(start4D to 80, start4D.place("111 933") to 78)) {
            val goals = TicTacToe3D.legalMoves(state, state.turn).map { (it as Move.Play).to }

            assertEquals(open, goals.size)
            assertFalse(center.pile in goals)
        }
        assertEquals(listOf(40, 40), listOf(ann, bob).map(start4D::left))
    }

    @Test
    fun in4DALineAlsoRunsThroughAllThreeSets() {
        for (line in listOf("111 112 113", "411 512 613", "122 422 722", "131 422 713", "113 513 913", "313 523 733")) assertCounts(line, start4D, "911", "832")
    }

    /** So that they can be seen, as How to play says. */
    @Test
    fun in4DThreeMarblesLieStraightWithEvenGapsWhereTheyAreALineAndNowhereElse() {
        val seen = Shelves.THREE_SETS.spaces.associateWith { space -> PrintedBoard.SHELF_SETS.outlines.getValue(space.pile.name).corners.run { Vector(map { it.x }.average(), map { it.y }.average()) } }
        val straight = seen.flatMap { (from, start) ->
            seen.minus(from).flatMap { (to, end) -> seen.filterValues { (it - (start + end) * 0.5).length < 10 }.keys.map { setOf(from, it, to) } }
        }

        assertEquals(Shelves.THREE_SETS.lines, straight.toSet())
    }

    @Test
    fun in4DEveryLineIsStillOneHoweverAPlayerTurnsTheBoard() {
        val shelves = Shelves.THREE_SETS
        fun Set<Space>.turned(vararg turns: String) = map { space(shelves.print.seenAt(it.pile.name, turns.asList())) }.toSet()

        for (turn in shelves.print.turns.keys) {
            assertEquals(turn, shelves.lines, shelves.lines.map { it.turned(turn) }.toSet())
            assertEquals("$turn, all the way", shelves.lines.toList(), shelves.lines.map { it.turned(turn, turn, turn, turn) })
        }

        val acrossSets = spaces("111 411 711").toSet()
        assertEquals(spaces("111 112 113").toSet(), acrossSets.turned("Left"))
        assertEquals(spaces("111 211 311").toSet(), acrossSets.turned("Up"))
        assertEquals(spaces("111 121 131").toSet(), acrossSets.turned("Back"))
        assertEquals("one turn after another", spaces("731 831 931").toSet(), acrossSets.turned("Up", "Back", "Up", "Up"))

        for ((turn, back) in listOf("Left" to "Right", "Up" to "Down", "Front" to "Back")) {
            assertEquals("$turn, then $back", shelves.lines.toList(), shelves.lines.map { it.turned(turn, back) })
            assertNotEquals("$turn is not $back", acrossSets.turned(turn), acrossSets.turned(back))
        }
    }

    @Test
    fun in4DTheMostLinesWinWhateverTheTableSaysOfTheFirst() {
        val begun = TicTacToe3D.start(2, in4D.with(TicTacToe3D.firstLineOption, true), seed = 1).place("111 911 112 832 113")

        assertEquals(1, begun.lines(begun.red).size)
        assertNull(TicTacToe3D.outcome(begun))
    }

    /** Which a game saved before there was 4D is checked against. */
    @Test
    fun itsTextIsAsItWasBefore4D() = assertEquals(
        "TicTacToe3DState(red=Seat(index=0), endsAtLine=false, marbles={Space(shelf=0, row=0, column=0)=Seat(index=0)}, winners=[], said=null)",
        start.place("111").toString(),
    )

    @Test
    fun aLineCountsWhicheverWayItGoes() {
        val lines = listOf("211 212 213", "111 121 131", "113 122 131", "123 223 323", "111 212 313", "131 221 311", "111 222 333", "113 222 331")

        for (line in lines) assertCounts(line, start, "312", "132")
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
        val names = Shelves.ONE_SET.spaces.map { it.pile.name }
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
    fun threeOrFourPlayInTurnWithAColorEach() {
        fun turns(players: Int) = listOf("111", "112", "211", "212").runningFold(TicTacToe3DState(bob, isIn4D = true, players = players)) { state, space -> state.place(space) }.map { it.turn.index }
        fun colors(players: Int) = TicTacToe3D.view(TicTacToe3DState(bob, isIn4D = true, players = players), ann).facts.take(players).map { it.label }

        assertEquals(listOf(1, 2, 0, 1, 2), turns(3))
        assertEquals(listOf(1, 2, 3, 0, 1), turns(4))
        assertEquals(listOf("Yellow", "Red", "Blue"), colors(3))
        assertEquals(listOf("Green", "Red", "Blue", "Yellow"), colors(4))
    }

    @Test
    fun theMarblesAreSharedOutInTurn() {
        fun shares(players: Int, isIn4D: Boolean) = seats(players).map(TicTacToe3DState(ann, isIn4D = isIn4D, players = players)::left)

        assertEquals(listOf(14, 13), shares(2, isIn4D = false))
        assertEquals(listOf(9, 9, 9), shares(3, isIn4D = false))
        assertEquals(listOf(27, 27, 26), shares(3, isIn4D = true))
        assertEquals(listOf(20, 20, 20, 20), shares(4, isIn4D = true))
    }

    @Test
    fun onlyFourAlwaysPlayIn4D() {
        fun isIn4D(players: Int, rules: Rules = Rules.DEFAULT) = TicTacToe3D.start(players, rules.playedBy(TicTacToe3D, players), seed = 1).isIn4D

        assertEquals(listOf(false, false, true), (2..4).map { isIn4D(it) })
        assertEquals(listOf(true, true, true), (2..4).map { isIn4D(it, in4D) })
    }

    @Test
    fun threeArePlacedByTheirLines() {
        // In order, but for the first and the fifth, or each would fill a side of its own
        val full = start.copy(players = 3).place("122 112 113 121 111 123 131 132 133 211 212 213 221 222 223 231 232 233 311 312 313 321 322 323 331 332 333")

        assertEquals("wins, 8 to 6 to 5", full.said?.text)
        assertEquals(outcomeOf(listOf(setOf(Seat(2)), setOf(bob), setOf(ann))), TicTacToe3D.outcome(full))
    }

    @Test
    fun threeTieWhereNobodyHasALineBeforeEverySpaceIsFull() {
        val full = start.copy(players = 3, endsAtLine = true).place("333 233 133 112 331 121 122 111 313 113 231 211 222 132 322 213 321 232 123 223 212 312 323 311 221 332 131")

        assertEquals(listOf(0, 0, 0), seats(3).map { full.lines(it).size })
        assertEquals("It's a tie", full.said?.text)
        assertEquals(outcomeOf(listOf(seats(3).toSet())), TicTacToe3D.outcome(full))
    }

    @Test
    fun aMarbleBlocksTheLinesOfAnyoneElse() {
        // Cy takes the space that both Ann and Bob need, before Ann makes a line elsewhere
        val results = start.copy(players = 3, endsAtLine = true).results("111 123 321 112 133 113 211 322 213 311")

        assertEquals(listOf(0, 0, 2), results.line("Lines blocked"))
    }

    @Test
    fun aMarbleSitsInTheSpaceItWasPutInAndClearOfThoseAroundIt() {
        for (state in listOf(start, start4D)) {
            val board = state.shelves.print
            val places = TicTacToe3D.view(state, ann).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { pile.id.name to it } }.toMap()

            assertEquals(board.outlines.keys, places.keys)
            for ((name, cell) in places) {
                // Its lower half, since it stands up from the shelf
                val foot = with(board) { Pair((cell.column + cell.columns / 2f) / columns * 1_000, (cell.row + cell.rows * 0.75f - (rows - columns)) / columns * 1_000) }
                assertEquals(name, 0f, board.outlines.getValue(name).far(foot.first, foot.second))
                assertTrue("$name is on the board", cell.row >= 0 && cell.row + cell.rows <= board.rows)
            }
        }
    }

    @Test
    fun linesAreBlockedAndMissed() {
        // Bob takes the third of a row of Ann's and then makes one of his own, though Ann could have made one through all three shelves
        val results = start.copy(endsAtLine = true).results("111 211 112 113 331 212 233 213")

        assertEquals(listOf(null, 1), results.line("Most lines at once"))
        assertEquals(listOf(0, 1), results.line("Lines blocked"))
        assertEquals(listOf(1, 0), results.line("Lines missed"))
    }
}
