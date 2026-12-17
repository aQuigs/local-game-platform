package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Checker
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
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.playingOn
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.square
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckersTest : GameContract<CheckersState>(Checkers) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private val optional = Rules.DEFAULT.with(Checkers.jumpOption, false)

    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.playingOn(random)

    /** Ann's turn, who is black. Each square named holds a man, or in capitals a king. */
    private fun turn(black: String, red: String, rules: Rules = Rules.DEFAULT): CheckersState {
        fun placed(squares: String, color: PieceColor) = squares.split(' ').associate { square(it) to Checker(color, crowned = it[0].isUpperCase()) }

        return CheckersState(ann, rules, placed(black, PieceColor.BLACK) + placed(red, PieceColor.RED), said = null)
    }

    private fun CheckersState.make(move: Move, seat: Seat = turn) = Checkers.making(this, seat, move)

    private fun CheckersState.go(from: String, to: String) =
        make(Checkers.legalMoves(this, turn).single { it is Move.Play && it.from.name == from && it.to.name == to })

    /** Where each checker of the seat whose turn it is may hop to. */
    private fun CheckersState.hops(): Set<String> = Checkers.legalMoves(this, turn).filterIsInstance<Move.Play>().mapTo(mutableSetOf()) { "${it.from.name} ${it.to.name}" }

    private fun CheckersState.says() = Checkers.legalMoves(this, turn).filterIsInstance<Move.Say>()

    private fun CheckersState.glowing(glow: Glow) = Checkers.view(this, bob).piles.filter { it.glow[0] == glow }.mapTo(mutableSetOf()) { it.id.name }

    private fun wonBy(seat: Seat) = outcomeOf(listOf(setOf(seat), setOf(seat.other)))

    private val draw = wonBy(setOf(ann, bob))

    @Test
    fun eachSeatHasTwelveMenNearestItOnTheDarkSquaresWithALightOneAtItsRight() {
        val start = Checkers.start(2, Rules.DEFAULT, seed = 1)

        for ((seat, color) in listOf(start.black to PieceColor.BLACK, start.black.other to PieceColor.RED)) {
            val cells = Checkers.view(start, seat).piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { it to pile.pieces } }

            assertEquals(64, cells.size)
            assertEquals(12, cells.count { (cell, pieces) -> cell.row >= 5 && cell.shade == Shade.DARK && pieces == listOf(Checker(color)) })
            assertEquals(24, cells.count { (_, pieces) -> pieces.isNotEmpty() })
            assertEquals(Shade.LIGHT, cells.single { (cell, _) -> cell.column == 7 && cell.row == 7 }.first.shade)
        }
    }

    @Test
    fun blackGoesFirstAndEitherSeatMayBeBlack() {
        val starts = (1L..20L).map { Checkers.start(2, Rules.DEFAULT, it) }

        assertTrue(starts.all { it.turn == it.black })
        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.black })
    }

    @Test
    fun aManGoesForwardAndAKingBothWays() {
        assertEquals(setOf("c3 b4", "c3 d4"), turn("c3", "h8").hops())
        assertEquals(setOf("c3 b4", "c3 d4", "c3 b2", "c3 d2"), turn("C3", "h8").hops())
        assertEquals(setOf("f6 e5", "f6 g5"), turn("a1", "f6").copy(turn = bob).hops())
    }

    @Test
    fun aJumpTakesWhatItGoesOver() {
        val after = turn("c3 a1", "d4 h8").go("c3", "e5")

        assertEquals(listOf(listOf(Checker(PieceColor.RED)), emptyList()), after.taken)
        assertEquals(setOf("a1", "e5", "h8").mapTo(mutableSetOf(), ::square), after.position.keys)
        assertEquals(bob, after.turn)
    }

    @Test
    fun noneJumpsItsOwnNorOneWithAnotherBehindIt() {
        assertEquals(setOf("c3 b4", "d4 c5", "d4 e5"), turn("c3 d4", "h8").hops())
        assertEquals(setOf("c3 b4"), turn("c3", "d4 e5").hops())
    }

    @Test
    fun aManJumpsOnlyForward() {
        assertEquals(setOf("c3 b4", "c3 d4"), turn("c3", "b2 h8").hops())
        assertEquals(setOf("e5 c3"), turn("E5", "d4 h8").hops())
    }

    @Test
    fun aJumpHasToBeMadeUnlessTheTableSaysOtherwise() {
        assertEquals(setOf("c3 e5"), turn("c3 g1", "d4 h8").hops())
        assertEquals(setOf("c3 e5", "c3 b4", "g1 f2", "g1 h2"), turn("c3 g1", "d4 h8", optional).hops())
    }

    @Test
    fun aSeatThatHasToJumpIsTold() {
        assertEquals(Notice("has to jump", bob), turn("c3", "e5 h8", movesShown).go("c3", "d4").said)
        assertNull(turn("c3", "e5 h8", optional).go("c3", "d4").said)
    }

    @Test
    fun oneThatCanJumpAgainDoesSoBeforeTheTurnPasses() {
        val once = turn("c1 a1", "d2 f4 h8").go("c1", "e3")
        assertEquals(setOf("e3 g5"), once.hops())
        assertEquals(emptyList<Move>(), once.says())

        val twice = once.go("e3", "g5")
        assertEquals(2, twice.taken[ann.index].size)
        assertEquals(bob, twice.turn)
        assertEquals(setOf("c1", "e3", "g5"), twice.glowing(Glow.MOVED))
    }

    @Test
    fun whereJumpsAreOptionalSoIsTheNextOne() {
        val once = turn("c1 a1", "d2 f4 h8", optional).go("c1", "e3")

        assertEquals(setOf("e3 g5"), once.hops())
        assertEquals(listOf(Checkers.stop), once.says())
        assertEquals(bob, once.make(Checkers.stop).turn)
    }

    @Test
    fun aManAtTheFarSideIsKingedByItsPlayerAndTheTurnPasses() {
        val there = turn("c7", "h2").go("c7", "d8")
        assertEquals(listOf(Checkers.king(square("d8"))), Checkers.legalMoves(there, ann))

        val kinged = there.make(Checkers.king(square("d8")))
        assertEquals(Checker(PieceColor.BLACK, crowned = true), kinged.position[square("d8")])
        assertEquals(bob, kinged.turn)
    }

    @Test
    fun aManThatJumpsToTheFarSideStopsThere() {
        // As a king it could jump e7 next
        val there = turn("b6", "c7 e7 h2").go("b6", "d8")

        assertEquals(listOf(Checkers.king(square("d8"))), Checkers.legalMoves(there, ann))
        assertEquals(bob, there.make(Checkers.king(square("d8"))).turn)
    }

    @Test
    fun aKingThatComesToTheFarSideIsNotKingedAgain() {
        assertEquals(bob, turn("C7", "h2").go("c7", "d8").turn)
    }

    @Test
    fun whoeverHasNoCheckersOrNoMoveLoses() {
        assertEquals(wonBy(ann), Checkers.outcome(turn("c3", "d4").go("c3", "e5")))

        // Red's one man is at the edge, with one in its way that it has no room to jump
        assertEquals(wonBy(ann), Checkers.outcome(turn("g3 f2 a1", "h4").go("a1", "b2")))
    }

    @Test
    fun theWinnersCheckersGlow() {
        assertEquals(setOf("e5", "a1"), turn("c3 a1", "d4").go("c3", "e5").glowing(Glow.WON))
    }

    @Test
    fun fortyMovesEachWithKingsAloneIsADraw() {
        val drawn = turn("C3", "F6").copy(quiet = 79).go("c3", "b4")
        assertEquals(draw, Checkers.outcome(drawn))
        assertEquals(emptySet<String>(), drawn.glowing(Glow.WON))

        assertEquals(0, turn("C3 a3", "F6").copy(quiet = 79).go("a3", "b4").quiet)
        assertEquals(0, turn("C3", "d4 h8").copy(quiet = 79).go("c3", "e5").quiet)
    }

    @Test
    fun theSamePositionThreeTimesIsADraw() {
        fun CheckersState.around() = go("c3", "b4").go("f6", "g7").go("b4", "c3").go("g7", "f6")
        val twice = turn("C3", "F6").around()

        assertNull(Checkers.outcome(twice))
        assertEquals(draw, Checkers.outcome(twice.around()))
    }

    @Test
    fun aDrawIsTheOtherSeatsToAcceptAndIsAskedForOnceATurn() {
        val asked = turn("c3", "h8").make(EarlyEnd.DRAW.ask)
        assertEquals(Notice("offers a draw", ann), asked.said)
        assertEquals(emptyList<Move>(), Checkers.legalMoves(asked, ann))

        assertEquals(draw, Checkers.outcome(asked.make(EarlyEnd.DRAW.yes, bob)))

        val declined = asked.make(EarlyEnd.DRAW.no, bob)
        assertEquals(listOf(EarlyEnd.RESIGNING.ask), declined.says())
        assertEquals(setOf("c3 b4", "c3 d4"), declined.hops())
    }

    @Test
    fun aSeatResignsOnlyOnceItSaysItIsSure() {
        val asked = turn("c3", "h8").make(EarlyEnd.RESIGNING.ask)
        assertNull(Checkers.outcome(asked))
        assertEquals(emptyList<Move>(), Checkers.legalMoves(asked, bob))

        assertEquals(setOf("c3 b4", "c3 d4"), asked.make(EarlyEnd.RESIGNING.no).hops())

        val resigned = asked.make(EarlyEnd.RESIGNING.yes)
        assertEquals(wonBy(bob), Checkers.outcome(resigned))
        assertEquals(List(2) { Notice("resigns", ann) }, listOf(ann, bob).map { Checkers.view(resigned, it).notice })
    }

    @Test
    fun everyJumpOfATurnCounts() {
        fun going(from: String, to: String) = ann to Move.Play(square(from).pile, listOf(0), square(to).pile)

        val results = Checkers.results(turn("c3", "d4 F6"), players = 2, going("c3", "e5"), going("e5", "g7"))

        assertEquals(listOf(2, 0), results.line("Checkers taken"))
        assertEquals(listOf(2, null), results.line("Most in one turn"))
        assertEquals(listOf(1, 0), results.line("Kings taken"))
    }
}
