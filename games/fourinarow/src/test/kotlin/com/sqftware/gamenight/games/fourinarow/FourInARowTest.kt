package com.sqftware.gamenight.games.fourinarow

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FourInARowTest : GameContract<FourInARowState>(FourInARow) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val start = FourInARowState(ann)

    /** Discs dropped down these columns in turn, the first of them Ann's. */
    private fun FourInARowState.drop(columns: String) = columns.filter { it.isDigit() }.fold(this) { state, column ->
        FourInARow.making(state, state.turn, FourInARow.legalMoves(state, state.turn).single { it is Move.Play && it.to == FourInARow.pile(column - '1') })
    }

    private fun FourInARowState.marked(glow: Glow) = FourInARow.view(this, ann).piles.flatMap { pile -> pile.glow.filterValues { it == glow }.keys.map { "${pile.id.name.last()}${it + 1}" } }.toSet()

    private fun wonBy(seat: Seat) = outcomeOf(listOf(setOf(seat), setOf(seat.other)))

    @Test
    fun eitherSeatMayGoFirst() {
        val starts = (1L..20L).map { FourInARow.start(2, Rules.DEFAULT, it) }

        assertTrue(starts.all { it.turn == it.red })
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.red })
    }

    @Test
    fun aDiscLandsOnThoseInItsColumnUntilThatIsFull() {
        val full = start.drop("111111")

        assertEquals(listOf(ann, bob, ann, bob, ann, bob), full.columns.first())
        assertEquals((1..6).map { FourInARow.pile(it) }, FourInARow.legalMoves(full, full.turn).map { (it as Move.Play).to })
        assertEquals(18, FourInARow.view(full, ann).piles.single { it.id == PileId("discs", ann) }.pieces.size)
        assertEquals(setOf("16"), full.marked(Glow.MOVED))
    }

    @Test
    fun fourInALineWinsWhicheverWayItGoes() {
        val lines = mapOf(
            "1 1 2 2 3 3 4" to setOf("11", "21", "31", "41"),
            "1 2 1 2 1 2 1" to setOf("11", "12", "13", "14"),
            "1 2 2 3 3 4 3 4 4 6 4" to setOf("11", "22", "33", "44"),
            "7 6 6 5 5 4 5 4 4 2 4" to setOf("71", "62", "53", "44"),
        )

        for ((columns, line) in lines) {
            val won = start.drop(columns)

            assertEquals(columns, wonBy(ann), FourInARow.outcome(won))
            assertEquals(columns, line, won.marked(Glow.WON))
            assertNull(columns, FourInARow.outcome(start.drop(columns.dropLast(1))))
        }
    }

    @Test
    fun aDiscThatFinishesTwoLinesOrALongerOneShowsThemAll() {
        val longer = start.drop("1 1 2 2 4 4 5 5 3")
        assertEquals(setOf("11", "21", "31", "41", "51"), longer.marked(Glow.WON))
        assertEquals("wins with more than four in a row", longer.said?.text)

        val two = start.drop("1 7 2 7 3 7 7 5 5 6 1 6 6 1 4")
        assertEquals(setOf("11", "21", "31", "41", "52", "63", "74"), two.marked(Glow.WON))
        assertEquals("wins with four in a row", two.said?.text)
    }

    @Test
    fun aFullBoardWithNoLineIsATie() {
        val full = start.drop("121212 212121 343434 434343 565656 656565 777777")

        assertEquals(outcomeOf(listOf(setOf(ann, bob))), FourInARow.outcome(full))
    }

    @Test
    fun winsAreMissedAndBlocked() {
        // Each has three in a column, and passes up the fourth once
        val columns = listOf(1, 2, 1, 2, 1, 2, 7, 1, 7, 2)
        val moves = columns.mapIndexed { turn, column -> Seat(turn % 2).let { it to Move.Play(FourInARow.discs(it), listOf(20 - turn / 2), FourInARow.pile(column - 1)) } }
        val results = FourInARow.results(start, players = 2, *moves.toTypedArray())

        assertEquals(listOf(1, 1), results.line("Threes made"))
        assertEquals(listOf(0, 1), results.line("Wins blocked"))
        assertEquals(listOf(1, 1), results.line("Wins missed"))
    }
}
