package com.sqftware.gamenight.games.goldenballs

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoldenBallsTest : GameContract<GoldenState>(GoldenBalls) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)
    private val dan = Seat(3)

    private fun start(players: Int = 4) = GoldenBalls.start(players, Rules.DEFAULT, seed = 1)

    private fun GoldenState.played(seat: Seat, move: Move) = GoldenBalls.play(this, seat, move)

    private fun GoldenState.next() = checkNotNull(GoldenBalls.onward(this))

    private fun GoldenState.onward(to: Phase): GoldenState = if (phase == to) this else next().onward(to)

    private fun GoldenState.opened() = left.flatMap { seat -> (0 until front).map { seat to it } }.fold(this) { state, (seat, index) -> state.played(seat, GoldenBalls.open(seat, index)) }

    /** With the vote of each seat still in, in turn. */
    private fun GoldenState.voted(at: List<Seat>) = left.zip(at).fold(this) { state, (seat, whom) -> state.played(seat, Move.Point(whom)) }

    private fun GoldenState.read() = (0..votes.size).fold(this) { state, _ -> state.next() }

    /** With this one voted out, and their balls binned. */
    private fun GoldenState.without(loser: Seat): GoldenState {
        val others = left.first { it != loser }

        return opened().voted(left.map { if (it == loser) others else loser }).read().next().played(loser, GoldenBalls.bin)
    }

    private fun GoldenState.piece(name: String, seat: Seat? = null, seenBy: Seat = ann) = pile(name, seat, seenBy).pieces.single()

    private fun GoldenState.pile(name: String, seat: Seat?, seenBy: Seat) = GoldenBalls.view(this, seenBy).piles.single { it.id.name == name && it.id.seat == seat }

    private fun final(vararg table: Int) = GoldenState(seed = 1, players = 3, bank = emptyList(), out = listOf(cat), phase = Phase.TABLE, table = table.toList())

    private fun GoldenState.taking(vararg places: Int) = places.fold(this) { state, place -> state.played(state.turn, GoldenBalls.legalMoves(state, state.turn).single { (it as Move.Take).from == GoldenBalls.onTable(place) }) }

    /** On the way from $100, of which nothing is left to take, to what the two chose. */
    private fun splitting(vararg steals: Boolean) = listOf(ann, bob).zip(steals.toList())
        .fold(final(0, 100).copy(phase = Phase.CHOOSING, taken = listOf(0, 1))) { state, (seat, isStealing) ->
            state.played(seat, with(GoldenBalls) { state.choose(seat, isStealing) })
        }

    /** With every vote and choice so far another, and everyone's back row the other way around. */
    private fun GoldenState.otherwise() = copy(
        hands = hands.mapValues { (_, balls) -> balls.take(front) + balls.drop(front).reversed() },
        votes = votes.mapValues { (seat, at) -> (tied.ifEmpty { left } - setOf(seat, at)).firstOrNull() ?: at },
        steals = steals.mapValues { !it.value },
    )

    @Test
    fun whatIsSecretChangesNothingThatShowsWithoutAPeek() = everyMatch { match, told ->
        if (match.state.phase in setOf(Phase.OPENING, Phase.VOTING, Phase.CHOOSING)) assertAlikeWithoutAPeek(match, match.state.otherwise(), told)
    }

    @Test
    fun whoeverIsOutCannotHoldUpTheRest() {
        val state = start().opened().voted(listOf(bob, cat, bob, bob)).read().next()

        assertEquals(state.played(bob, GoldenBalls.bin), GoldenBalls.timeUp(state))
        assertFalse(GoldenBalls.showsTimer(state))
    }

    @Test
    fun theVotesAfterATieAreReadInAnotherOrder() {
        val tie = start().opened().voted(listOf(bob, ann, ann, bob))

        assertNotEquals(tie.seed, tie.read().seed)
    }

    @Test
    fun theLastRoundsHaveAsManyBallsAsTheShowWhateverTheNumberOfPlayers() {
        for (players in GoldenBalls.players) {
            val rounds = generateSequence(start(players)) { state -> state.without(state.left.last()).takeIf { it.phase != Phase.TABLE } }.toList()
            val last = rounds.last().without(rounds.last().left.last())

            assertEquals(listOf(12, 15, 16, 15).takeLast(players - 2), rounds.map { state -> state.hands.values.sumOf { it.size } })
            assertEquals(11, last.table.size)
            assertEquals(4, start(players).hands.values.flatten().count { it == KILLER })
        }
    }

    @Test
    fun theBankHasAHundredDifferentSums() = assertEquals(100, GoldenBalls.bank.distinct().size)

    @Test
    fun theBallsOfTheOthersGoBackInWithOneMoreKiller() {
        val before = start()
        val after = before.without(dan)
        val kept = (before.hands - dan).values.flatten()

        assertEquals(listOf(dan), after.out)
        assertEquals(kept.count { it == KILLER } + 1, after.hands.values.flatten().count { it == KILLER })
        assertTrue(after.hands.values.flatten().containsAll(kept))
    }

    @Test
    fun onlyTheirOwnerAndWhoeverIsOutCanPeekAtTheBackRow() {
        val state = start().without(dan).opened()
        val back = state.front

        fun secret(seenBy: Seat) = state.pile("ball$back", ann, seenBy).secret
        assertEquals(1, secret(ann).size)
        assertEquals(secret(ann), secret(dan))
        assertEquals(emptyList<Any>(), secret(bob))
        assertEquals(Panel(PanelMake.BALL), state.piece("ball$back", ann))
    }

    @Test
    fun aVoteCanBeChangedUntilTheLastIsIn() {
        val voting = start().opened().played(ann, Move.Point(bob)).played(ann, Move.Point(cat))

        assertEquals(mapOf(ann to cat), voting.votes)
        assertEquals(setOf(bob, cat, dan), GoldenBalls.waitingOn(voting, seats(4).toSet()))
        assertEquals("only Ann is told so", 2, seats(4).map { GoldenBalls.view(voting, it).notice }.distinct().size)
        assertEquals(emptyList<Move>(), seats(4).flatMap { GoldenBalls.legalMoves(voting.played(bob, Move.Point(cat)).played(cat, Move.Point(ann)).played(dan, Move.Point(ann)), it) })
    }

    @Test
    fun whoeverHasTheMostVotesIsOutAndEveryBallIsOpened() {
        val out = start().opened().voted(listOf(bob, cat, bob, bob)).read()
        assertEquals(bob, out.loser)
        assertEquals("not before everyone has seen them", Phase.BARED, out.phase)
        assertEquals(listOf<Move>(GoldenBalls.bin), GoldenBalls.legalMoves(out.next(), bob))
        assertTrue(GoldenBalls.view(out, ann).piles.none { Panel(PanelMake.BALL) in it.pieces })
    }

    @Test
    fun aTieIsVotedOnAgainAndThenDrawnFor() {
        val again = start().opened().voted(listOf(bob, ann, ann, bob)).read()
        assertEquals(setOf(ann, bob), again.tied)
        assertEquals(listOf<Move>(Move.Point(ann), Move.Point(bob)), GoldenBalls.legalMoves(again, cat))

        val drawing = again.voted(listOf(bob, ann, ann, bob)).read()
        assertEquals(Phase.DRAWING, drawing.phase)

        val balls = drawing.next().run { listOf(ann, bob).map { piece("ball0", it) } }
        assertEquals(setOf(Panel(PanelMake.RED_BALL, "KILLER"), Panel(PanelMake.YELLOW_BALL)), balls.toSet())
        assertTrue(drawing.onward(Phase.BINNING).loser in setOf(ann, bob))
    }

    @Test
    fun whoeverBroughtMoreMoneyStarts() {
        val state = start(3).copy(hands = mapOf(ann to listOf(10, 20, 30, 40, 50), bob to listOf(10, 20, 30, 40, 5_000), cat to List(5) { KILLER }))

        assertEquals(bob, state.without(cat).turn)
    }

    @Test
    fun aKillerThatIsWonDividesTheTotalByTen() {
        val state = final(KILLER, KILLER, 5_000, 70, KILLER, 20_000, 1, 2, 3, 4, 5)

        assertEquals(listOf(0, 0, 70, 7), listOf(state, state.taking(5, 0), state.taking(5, 0, 2, 3), state.taking(5, 0, 2, 3, 6, 1)).map { it.total })
    }

    @Test
    fun theyTakeTurnsToBinOneAndWinOneUntilTheLastIsBinned() {
        val state = final(*IntArray(11) { it + 1 })
        assertEquals(listOf(ann, ann, bob, bob, ann), listOf(state, state.taking(0), state.taking(0, 1), state.taking(0, 1, 2), state.taking(0, 1, 2, 3)).map { it.turn })

        val over = state.taking(0, 1, 2, 3, 4, 5, 6, 7, 8, 9).next()
        assertEquals(Phase.CHOOSING, over.phase)
        assertEquals(2 + 4 + 6 + 8 + 10, over.total)
    }

    @Test
    fun whatIsChosenIsSeenOnlyOnceBothHave() {
        val one = splitting(true)
        assertEquals(emptyList<Move>(), GoldenBalls.legalMoves(one, ann))
        for (other in listOf(bob, cat)) {
            assertTrue(GoldenBalls.view(one, other).facts.none { it.isSecret })
            assertTrue(GoldenBalls.view(one, other).piles.none { it.id.seat == ann && it.secret.isNotEmpty() })
        }

        val both = splitting(true, false).onward(Phase.OPENED)
        assertEquals(listOf("STEAL"), GoldenBalls.view(both, bob).piles.filter { it.id.seat == ann }.flatMap { it.pieces }.filterIsInstance<Panel>().filter { it.make == PanelMake.RED_BALL }.map { it.words })
    }

    @Test
    fun twoSplitsShareAWinOneStealTakesItAndTwoStealsLeaveNoWinner() {
        val ends = listOf(booleanArrayOf(false, false), booleanArrayOf(false, true), booleanArrayOf(true, true)).map { GoldenBalls.outcome(splitting(*it).onward(Phase.DONE)) }

        assertEquals(listOf(listOf(setOf(ann, bob), setOf(cat)), listOf(setOf(bob), setOf(ann), setOf(cat)), listOf(setOf(ann, bob, cat))).map { outcomeOf(it) }, ends)
    }
}
