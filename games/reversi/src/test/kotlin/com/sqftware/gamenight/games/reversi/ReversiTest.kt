package com.sqftware.gamenight.games.reversi

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReversiTest : GameContract<ReversiState>(Reversi) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    private fun squares(names: String) = names.split(' ').filter { it.isNotEmpty() }.map(::square)

    /** Ann's turn, who is black. */
    private fun turn(black: String, white: String) = ReversiState(ann, squares(black).associateWith { ann } + squares(white).associateWith { bob }, said = null)

    /** Ann's turn at Rolit, who is red, with the balls of each color in turn. */
    private fun balls(vararg balls: String, players: Int = 4) = ReversiState(ann, balls.flatMapIndexed { seat, names -> squares(names).map { it to Seat(seat) } }.toMap(), said = null, players = players)

    /** Ann's turn at Rolit, with only a1 free and a color for each row. */
    private fun nearlyFull(rows: List<Seat>) = ReversiState(ann, board.squares.associateWith { rows[it.row] } - Square(0, 0), said = null, players = 4)

    private fun ReversiState.open() = Reversi.legalMoves(this, turn).filterIsInstance<Move.Play>().mapTo(mutableSetOf()) { it.to.name }

    private fun ReversiState.flips() = Reversi.legalMoves(this, turn).filterIsInstance<Move.Flip>().mapTo(mutableSetOf()) { it.to.name }

    private fun ReversiState.moveTo(name: String) = Reversi.legalMoves(this, turn).single { it is Move.Play && it.to.name == name }

    private fun ReversiState.place(name: String) = Reversi.play(this, turn, moveTo(name))

    private fun ReversiState.flip(vararg names: String) = names.fold(this) { state, name -> Reversi.play(state, state.turn, Reversi.flip(square(name))) }

    /** With everything rolled that a ball there catches. */
    private fun ReversiState.roll(name: String) = generateSequence(place(name)) { state -> state.flips().firstOrNull()?.let { Reversi.play(state, state.turn, Reversi.flip(square(it), isRolit = true)) } }.last()

    private fun ReversiState.left() = seats(players).map { seat -> Reversi.view(this, ann).piles.single { it.id == Reversi.supply(seat) }.pieces.size }

    private fun ReversiState.of(seat: Seat) = discs.filterValues { it == seat }.keys.mapTo(mutableSetOf()) { it.name }

    @Test
    fun blackGoesFirstWithFourPlacesToGo() {
        val starts = (1L..20L).map { Reversi.start(2, Rules.DEFAULT, it) }

        assertEquals(setOf(ann, bob), starts.mapTo(mutableSetOf()) { it.black })
        for (start in starts) {
            assertEquals(start.black, start.turn)
            assertEquals(setOf("d4", "e5"), start.of(start.black))
            assertEquals(setOf("c5", "d6", "e3", "f4"), start.open())
        }
    }

    @Test
    fun aDiscPlacedIsFollowedByFlippingWhatItCaught() {
        val placed = turn("d4 e5", "d5 e4").place("d6")
        assertEquals(setOf("d5"), placed.flips())
        assertEquals(ann, placed.turn)

        val flipped = placed.flip("d5")
        assertEquals(setOf("d4", "d5", "d6", "e5"), flipped.of(ann))
        assertEquals(bob, flipped.turn)
    }

    @Test
    fun everyLineCaughtIsFlippedOneByOneByAnyOfItsDiscs() {
        val placed = turn("a1 a4 d1 h8", "b1 c1 a2 a3 c4 b4 b3 e1").place("d4")
        assertEquals(setOf("c4", "b4"), placed.flips())

        val corner = turn("d1 a4 d4", "b1 c1 a2 a3 b2 c3 h1").place("a1")
        assertEquals(setOf("b1", "c1", "a2", "a3", "b2", "c3"), corner.flips())

        val one = corner.flip("c1")
        assertEquals(ann, one.turn)
        assertEquals(setOf("a2", "a3", "b2", "c3"), one.flips())
        assertTrue(one.flip("a2", "b2").of(ann).containsAll(setOf("a1", "b1", "c1", "a2", "a3", "b2", "c3")))
    }

    @Test
    fun aLineWithAGapOrWithNoneOfItsOwnAtTheEndIsNotCaught() {
        assertEquals(setOf("c1"), turn("a1 h8", "b1 d1 e1 h1").open())
    }

    @Test
    fun aSeatThatCannotMoveIsPassedOverOnceEveryoneHasSeen() {
        val stuck = turn("a1 a8", "b1 b8").place("c1").flip("b1")

        assertEquals(Notice("can't move", bob), stuck.said)
        assertEquals(emptyList<Move>(), Reversi.legalMoves(stuck, bob))
        assertEquals(ann, checkNotNull(Reversi.onward(stuck)).turn)
    }

    @Test
    fun whenNeitherCanMoveTheMostDiscsWin() {
        val over = turn("a1", "b1").place("c1").flip("b1")
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Reversi.outcome(over))
        assertEquals(Notice("wins, 3 to 0", ann), over.said)
        assertEquals(setOf("a1", "b1", "c1"), Reversi.view(over, bob).piles.filter { it.glow[0] == Glow.WON }.mapTo(mutableSetOf()) { it.id.name })

        val tied = turn("a1", "b1 g8 h6 h8").place("c1").flip("b1")
        assertNotNull(Reversi.outcome(tied))
        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Reversi.outcome(tied))
    }

    @Test
    fun theDiscsLeftAreSharedOutSoThatWhoeverGoesNextHasOne() {
        val placed = turn("d4 e5", "d5 e4").place("d6")
        assertEquals(listOf(29, 30), placed.left())
        assertEquals(listOf(29, 30), placed.flip("d5").left())

        val nearlyFull = turn("a1 a8", "b1 b8").run { copy(discs = discs + (3..7).flatMap { column -> (0..7).map { Square(column, it) } }.associateWith { ann }) }
        assertEquals(nearlyFull.left().sum(), 64 - nearlyFull.discs.size)
    }

    @Test
    fun everyoneIsToldThereAreDiscsToFlip() {
        val corner = turn("d1 a4 d4", "b1 c1 a2 a3 b2 c3 h1").place("a1")
        assertEquals(List(2) { Notice("has 6 discs to flip", ann) }, listOf(ann, bob).map { Reversi.view(corner, it).notice })

        assertEquals(Notice("has 4 discs to flip", ann), corner.flip("c1").said)
        assertNull(turn("d4 e5", "d5 e4").place("d6").flip("d5").said)
    }

    @Test
    fun aTurnIsSkippedWhereNothingCanBeCaughtAndNotByAWrongTry() {
        fun ReversiState.trying(name: String) = ann to Reversi.tries(this, ann).map { it.move }.single { it is Move.Play && it.to.name == name }

        val first = turn("a1 a8", "b1 b8")
        val second = checkNotNull(Reversi.onward(first.place("c1").flip("b1")))
        val results = Reversi.results(
            first, players = 2,
            first.trying("d5"), first.trying("c1"), ann to Reversi.flip(square("b1")),
            second.trying("d5"), second.trying("c8"), ann to Reversi.flip(square("b8")),
        )

        assertEquals(listOf(0, 1), results.line("Turns skipped"))
        assertEquals(listOf(2, 0), results.line("Pieces caught"))
    }

    @Test
    fun aSeatMayResignInItsTurnButNotAmidItsFlips() {
        val start = turn(black = "d4", white = "e4")

        assertEquals(listOf(ann), Reversi.matchFrom(start, players = 2).mayResign)
        assertEquals(emptyList<Seat>(), Reversi.matchFrom(start.place("f4"), players = 2).mayResign)
    }

    @Test
    fun oneBallOfEachColorStartsInTheMiddleWhoeverPlays() {
        for (players in 3..4) {
            for (seed in 1L..20L) {
                val start = Reversi.start(players, Rules.DEFAULT, seed)
                val colors = Reversi.view(start, start.black).piles.filter { square -> square.place is PilePlace.Cell && square.pieces.isNotEmpty() }.associate { it.id.name to (it.pieces.single() as Token).name }

                assertEquals(mapOf("e4" to "red", "d4" to "yellow", "d5" to "green", "e5" to "blue"), colors)
                assertEquals(start.black, start.turn)
            }
        }
    }

    @Test
    fun aBallMustCatchOthersIfItCanWhateverTheirColors() {
        assertEquals(setOf("c4", "c6", "e6"), balls("e4", "d4", "d5", "e5").open())

        val both = balls("a1", "b1", "c1").roll("d1")
        assertEquals(setOf("a1", "b1", "c1", "d1"), both.of(ann))
        assertEquals(bob, both.turn)
    }

    @Test
    fun aBallThatCanCatchNoneGoesBesideAnyOtherSoNobodyIsPassedOver() {
        val apart = balls("a1", "h8")
        assertEquals(setOf("a2", "b1", "b2", "g7", "g8", "h7"), apart.open())

        val states = listOf("b2", "c3", "b1", "a2").runningFold(apart) { state, name -> state.roll(name) }
        assertEquals(listOf(ann, bob, cat, dan, ann), states.map { it.turn })
        assertNull(Reversi.outcome(states.last()))
    }

    @Test
    fun theMostBallsWinOnceTheBoardIsFull() {
        val over = nearlyFull(listOf(bob, bob, bob, bob, cat, cat, dan, dan)).roll("a1")
        assertEquals(outcomeOf(listOf(setOf(bob), setOf(cat, dan), setOf(ann))), Reversi.outcome(over))
        assertEquals(Notice("wins, 31 to 16 to 16 to 1", bob), over.said)

        val tied = nearlyFull(listOf(dan, bob, bob, bob, cat, cat, cat, dan)).roll("a1")
        assertEquals(outcomeOf(listOf(setOf(bob, cat), setOf(dan), setOf(ann))), Reversi.outcome(tied))
        assertEquals(Notice("It's a tie, 24 to 24 to 15 to 1"), tied.said)
    }

    @Test
    fun theFourthColorOfThreePlayersIsNobodys() {
        val start = Reversi.start(3, Rules.DEFAULT, seed = 1)
        val turns = generateSequence(start) { state -> state.roll(state.open().first()) }.map { it.turn }.take(4).toList()

        assertEquals(listOf(start.black, start.black.after(3), start.black.after(3, steps = 2), start.black), turns)
        assertEquals(3, Reversi.view(start, ann).facts.size)
    }

    @Test
    fun theBallsLeftAreSharedOutInTurn() {
        val start = balls("e4", "d4", "d5", "e5")

        assertEquals(listOf(15, 15, 15, 15), start.left())
        assertEquals(listOf(14, 15, 15, 15), start.roll("c4").left())
        assertEquals(listOf(20, 20, 20), start.copy(players = 3).left())
    }

    @Test
    fun everyoneSitsAtTheSideOfTheirColor() {
        val start = balls("e4", "d4", "d5", "e5")
        val near = seats(4).map { seat -> Reversi.view(start, seat).piles.single { (it.place as? PilePlace.Cell)?.run { column to row } == 4 to 4 }.pieces.single() as Token }

        assertEquals("the ball nearest on the right", listOf("red", "yellow", "green", "blue"), near.map { it.name })
    }

    @Test
    fun aTurnThatCatchesNoneCountsToo() {
        val last = nearlyFull(listOf(bob, bob, bob, bob, cat, cat, dan, dan))
        val results = Reversi.results(last, players = 4, ann to last.moveTo("a1"))

        assertEquals("1 turn", results.totals.single { it.one == "turn" }.toString())
    }
}
