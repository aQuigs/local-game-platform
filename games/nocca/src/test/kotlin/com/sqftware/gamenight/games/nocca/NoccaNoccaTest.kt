package com.sqftware.gamenight.games.nocca

import com.sqftware.gamenight.table.Block
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.playingOn
import com.sqftware.gamenight.table.square
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoccaNoccaTest : GameContract<NoccaState>(NoccaNocca) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playingOn(random)

    /** Ann's turn, who is white and at the near side. Each square named has a tower, such as "c3:ab" for one of Bob's blocks on one of Ann's. */
    private fun turn(towers: String): NoccaState {
        val placed = towers.split(' ').associate { it.split(':').let { (name, blocks) -> square(name) to blocks.map { owner -> if (owner == 'a') ann else bob } } }

        return NoccaState(ann, Position(placed, ann), said = null)
    }

    private fun NoccaState.make(move: Move, seat: Seat = turn) = NoccaNocca.making(this, seat, move)

    /** Each pair of squares, as "c3 c4", in turn. */
    private fun NoccaState.go(vararg steps: String) = steps.fold(this) { state, step ->
        val (from, to) = step.split(' ')

        state.make(NoccaNocca.legalMoves(state, state.turn).single { it is Move.Play && it.from.name == from && it.to.name == to })
    }

    private fun NoccaState.steps(from: String) =
        NoccaNocca.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.from.name == from }.mapTo(mutableSetOf()) { it.to.name }

    private fun NoccaState.tower(name: String) = NoccaNocca.view(this, ann).piles.single { it.id.name == name }.pieces

    private fun NoccaState.glowing(glow: Glow) = NoccaNocca.view(this, ann).piles.filter { it.glow[0] == glow }.mapTo(mutableSetOf()) { it.id.name }

    private val draw = wonBy(setOf(ann, bob))

    @Test
    fun eachSeatHasFiveBlocksInTheRowNearestItAndItsGoalAtTheFarEnd() {
        val start = NoccaNocca.start(2, Rules.DEFAULT, seed = 1)

        for (seat in listOf(ann, bob)) {
            val cells = NoccaNocca.view(start, seat).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { it to pile.pieces } }
            val (squares, goals) = cells.partition { (cell, _) -> cell.columns == 1 }
            val (own, shade) = if (seat == start.white) PieceColor.WHITE to Shade.LIGHT else PieceColor.BLACK to Shade.DARK

            assertEquals((1..6).flatMap { row -> (0..4).map { it to row } }.toSet(), squares.mapTo(mutableSetOf()) { (cell, _) -> cell.column to cell.row })
            assertEquals(List(5) { listOf(Block(own)) }, squares.filter { (cell, _) -> cell.row == 6 }.map { it.second })
            assertEquals(10, squares.count { (_, pieces) -> pieces.isNotEmpty() })
            assertEquals(List(5) { shade }, squares.filter { (cell, _) -> cell.row == 6 }.map { it.first.shade })

            assertEquals(PilePlace.Cell(0, 0, shade, columns = 5), goals.single { (cell, _) -> cell.row == 0 }.first)
            assertEquals(setOf(0, 7), goals.mapTo(mutableSetOf()) { (cell, _) -> cell.row })
        }
    }

    @Test
    fun eitherSeatMayGoFirst() {
        val starts = (1L..20L).map { NoccaNocca.start(2, Rules.DEFAULT, it) }

        assertTrue(starts.all { it.turn == it.white })
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.white })
    }

    @Test
    fun aBlockGoesOneSquareAnyWayButIntoTheGoalBehindIt() {
        assertEquals(setOf("b3", "b4", "b5", "c3", "c5", "d3", "d4", "d5"), turn("c4:a a7:b").steps("c4"))
        assertEquals(setOf("a3", "b2", "b3"), turn("a2:a a7:b").steps("a2"))
    }

    @Test
    fun aBlockClimbsOntoAnyOtherUpToThreeHigh() {
        val start = turn("c4:a c5:b d5:aa b5:bbb")

        assertEquals(setOf("b3", "b4", "c3", "c5", "d3", "d4", "d5"), start.steps("c4"))
        assertEquals(listOf(PieceColor.BLACK, PieceColor.WHITE).map(::Block), start.go("c4 c5").tower("c5"))
        assertEquals(emptyList<Block>(), start.go("c4 c5").tower("c4"))
    }

    @Test
    fun onlyTheTopOfATowerMoves() {
        val start = turn("c4:ab a2:ba e7:b")

        assertEquals(emptySet<String>(), start.steps("c4"))
        assertEquals(setOf("a3", "b2", "b3"), start.steps("a2"))

        val freed = start.go("a2 a3", "c4 c5")
        assertEquals(listOf(Block(PieceColor.WHITE)), freed.tower("c4"))
        assertEquals(listOf(Block(PieceColor.BLACK)), freed.tower("a2"))
        assertEquals(8, freed.steps("c4").size)
    }

    @Test
    fun aBlockThatGetsToTheGoalPastTheFarRowWins() {
        for (from in listOf("a7", "c7", "e7")) {
            val won = turn("$from:a b4:b").go("$from c8")

            assertEquals(wonBy(setOf(ann)), NoccaNocca.outcome(won))
            assertEquals(Notice("gets through and wins", ann), NoccaNocca.view(won, bob).notice)
            assertEquals(listOf(Block(PieceColor.WHITE)), won.tower("c8"))
            assertEquals(setOf("c8"), won.glowing(Glow.WON))
        }
        assertEquals(wonBy(setOf(bob)), NoccaNocca.outcome(turn("c4:a a2:b").go("c4 c5", "a2 c1")))
    }

    @Test
    fun aSeatThatCannotMoveLoses() {
        val stuck = turn("b4:a a4:b").go("b4 a4")

        assertEquals(wonBy(setOf(ann)), NoccaNocca.outcome(stuck))
        assertEquals(Notice("traps every block and wins", ann), NoccaNocca.view(stuck, ann).notice)
    }

    @Test
    fun theSamePositionThreeTimesIsADraw() {
        val around = arrayOf("a2 a3", "e7 e6", "a3 a2", "e6 e7")
        val twice = turn("a2:a e7:b").go(*around)

        assertNull(NoccaNocca.outcome(twice))
        assertEquals(draw, NoccaNocca.outcome(twice.go(*around)))
    }

    @Test
    fun theLastMoveShows() = assertEquals(setOf("c4", "c5"), turn("c4:a a7:b").go("c4 c5").glowing(Glow.MOVED))

    @Test
    fun aSeatCanResignOrOfferADraw() {
        val start = turn("c4:a a7:b")

        assertEquals(wonBy(setOf(bob)), NoccaNocca.outcome(start.make(EarlyEnd.RESIGNING.ask).make(EarlyEnd.RESIGNING.yes)))
        assertEquals(draw, NoccaNocca.outcome(start.make(EarlyEnd.DRAW.ask).make(EarlyEnd.DRAW.yes, bob)))
    }
}
