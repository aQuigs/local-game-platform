package com.sqftware.gamenight.games.ultimate

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Mark
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sign
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UltimateTicTacToeTest : GameContract<UltimateState>(UltimateTicTacToe) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** A square of a board, each counted from 1 at the bottom left to 9 at the top right, as on a number pad. */
    private fun square(board: Int, within: Int) = Square((board - 1) % 3 * 3 + (within - 1) % 3, (board - 1) / 3 * 3 + (within - 1) / 3)

    private fun squares(written: String) = written.split(' ').filter { it.isNotEmpty() }.map { square(it[0].digitToInt(), it[1].digitToInt()) }

    /** Ann's turn, who is X. Each square is written as its board and then itself. */
    private fun turn(x: String = "", o: String = "", last: String? = null, won: Map<Int, Seat> = emptyMap()) = UltimateState(
        ann,
        squares(x).associateWith { ann } + squares(o).associateWith { bob },
        won.mapKeys { square(5, it.key).within },
        last = last?.let { squares(it).single() },
    )

    private fun UltimateState.mark(written: String) = UltimateTicTacToe.play(this, turn, UltimateTicTacToe.legalMoves(this, turn).single { (it as Move.Play).to == squares(written).single().pile })

    /** The boards that can be played in. */
    private fun UltimateState.boards() = UltimateTicTacToe.legalMoves(this, turn).mapTo(mutableSetOf()) { move -> (1..9).single { board -> (1..9).any { square(board, it).pile == (move as Move.Play).to } } }

    @Test
    fun theFirstGoesAnywhereAndEachMoveSaysWhichBoardTheNextIsIn() {
        val start = turn()
        assertEquals((1..9).toSet(), start.boards())

        val sent = start.mark("59")
        assertEquals(setOf(9), sent.boards())
        assertEquals(Notice("must play in the top right board", bob), sent.said)
        assertEquals(setOf(5), sent.mark("95").boards())
    }

    @Test
    fun whoeverIsSentToABoardThatIsWonOrFullGoesAnywhereElse() {
        val won = turn(last = "15", o = "15", won = mapOf(5 to ann))
        assertEquals((1..9).toSet() - 5, won.boards())

        val full = turn(x = "51 52 56 57 59", o = "53 54 55 58 15", last = "15")
        assertEquals((1..9).toSet() - 5, full.boards())
        assertEquals(Notice("can play anywhere", bob), turn(won = mapOf(5 to ann)).mark("15").said)
    }

    @Test
    fun threeInALineWinABoardWhichIsThenMarkedAsOne() {
        val three = turn(x = "11 12").mark("13")
        assertEquals(Notice("wins the bottom left board", ann), three.said)
        assertEquals(3, UltimateTicTacToe.view(three, bob).piles.count { Glow.WON in it.glow.values })

        val marked = checkNotNull(UltimateTicTacToe.onward(three))
        val large = UltimateTicTacToe.view(marked, bob).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.takeIf { it.columns == 3 }?.let { it to pile.pieces } }
        assertEquals(listOf(PilePlace.Cell(0, 6, large.single().first.shade, columns = 3, rows = 3) to listOf(Mark(Sign.X))), large)
        assertEquals(setOf(3), marked.boards())
        assertNull(UltimateTicTacToe.onward(marked))
    }

    @Test
    fun threeBoardsInALineWin() {
        val last = turn(x = "31 32", won = mapOf(1 to ann, 2 to ann)).mark("33")
        assertNull(UltimateTicTacToe.outcome(last))

        val over = checkNotNull(UltimateTicTacToe.onward(last))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), UltimateTicTacToe.outcome(over))
        assertEquals(3, UltimateTicTacToe.view(over, ann).piles.count { it.glow[0] == Glow.WON })
    }

    @Test
    fun withNowhereLeftToPlayItIsATie() {
        val won = mapOf(1 to ann, 2 to bob, 3 to ann, 4 to ann, 5 to bob, 6 to bob, 7 to bob, 8 to ann)
        val tied = turn(x = "91 92 96 97", o = "93 94 95 98", won = won).mark("99")

        assertEquals(outcomeOf(listOf(setOf(ann, bob))), UltimateTicTacToe.outcome(tied))
    }
}
