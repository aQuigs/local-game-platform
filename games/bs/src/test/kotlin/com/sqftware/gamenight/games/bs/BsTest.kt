package com.sqftware.gamenight.games.bs

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.settled
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BsContractTest : CardGameContract<BsState>(Bs) {
    /** Cards played at random are almost never what they are said to be, and a hand's last ones have to be. */
    override fun choose(snapshot: Snapshot, random: Random) = checkNotNull(snapshot.sensibleMove(random))

    override fun pack(players: Int, rules: Rules) = pack(rules[Bs.decks], rules[Bs.jokers])

    @Test
    fun theTableWaitsOnlyOnTheSeatWhoseTurnItIs() = everyMatch { match, told ->
        assertEquals(told, if (match.outcome == null && match.state.reveal != Reveal(caller = null)) setOf(match.state.turn) else emptySet(), match.toAct)
    }
}

class BsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val everyone = listOf(a, b, c)

    private fun game(vararg hands: String) = Bs.deal(hands.map(::cards))

    private fun BsState.playing(seat: Seat, text: String): BsState {
        val offer = Bs.legalMoves(this, seat).filterIsInstance<Move.Play>().single()

        return Bs.making(this, seat, offer.copy(positions = cards(text).map { table[Bs.hand(seat)].indexOf(it) }))
    }

    private fun BsState.calling(seat: Seat, ranks: String) = Bs.making(this, seat, Move.Say("BS on $ranks"))

    private fun BsState.calls() = everyone.map { seat -> Bs.legalMoves(this, seat).filterIsInstance<Move.Say>().map { it.word } }

    private fun BsState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    private fun BsState.assertTold(text: String, seat: Seat) = assertEquals(Notice(text, seat), Bs.notice(this, a))

    @Test
    fun theAceOfSpadesStartsWithAcesAndEachTurnIsOfTheNextRank() {
        val start = game("2C 3C", "AS 7C", "JC QC")
        assertEquals(b to Rank.ACE, start.turn to start.rank)
        assertEquals(listOf("", "Play aces", ""), everyone.map { Bs.view(start, it).ask })

        val next = start.playing(b, "AS")
        assertEquals(c to Rank.TWO, next.turn to next.rank)

        val last = next.copy(rank = Rank.KING).playing(c, "JC")
        assertEquals(a to Rank.ACE, last.turn to last.rank)
    }

    @Test
    fun nobodyHasTheSameRankAgainTheNextTimeAroundHoweverManyPlay() {
        for (players in Bs.players) {
            val around = generateSequence(Bs.start(players, Rules.DEFAULT.playedBy(Bs, players), seed = 1)) { state ->
                Bs.making(state, state.turn, Bs.legalMoves(state, state.turn).filterIsInstance<Move.Play>().single().copy(positions = listOf(0)))
            }.take(players + 1).toList()

            assertEquals(around.first().turn, around.last().turn)
            assertNotEquals("$players players", around.first().rank, around.last().rank)
        }
    }

    @Test
    fun aSeatPlaysAnyOneToFourOfItsCards() {
        val start = game("AS 2C 3C 4C 5C 6C", "7C 8C", "9C 10C")
        val offer = Bs.legalMoves(start, a).single() as Move.Play
        val played = listOf(emptyList(), listOf(5), listOf(0, 2, 3, 5), listOf(0, 1, 2, 3, 4), listOf(6), listOf(-1)).filter { offer.covers(offer.copy(positions = it)) }

        assertEquals(listOf(listOf(5), listOf(0, 2, 3, 5)), played)
        assertEquals("Play as aces", offer.word)
        assertEquals(emptyList<Move>(), Bs.legalMoves(start, b))
    }

    @Test
    fun theTableIsToldWhatCardsAreSaidToBeAndNotWhatTheyAre() {
        val played = game("AS 2C 3C 4C", "7C 8C", "9C 10C").playing(a, "2C 4C")

        played.assertPile("2C 4C", Bs.pile)
        played.assertTold("plays two aces", a)
        assertEquals(listOf(null, null), Bs.view(played, b).piles.single { it.id == Bs.pile }.pieces)
    }

    @Test
    fun aSeatCaughtLyingTakesThePileAndTheTurnGoesOn() {
        val called = game("AS 2C 4D 4C", "7C 8C", "JC 10C").playing(a, "AS").playing(b, "7C").playing(c, "JC").playing(a, "2C 4C").calling(c, "4s")

        called.assertPile("4D AS 7C JC 4C 2C", Bs.hand(a))
        called.assertPile("", Bs.pile)
        called.assertTold("is caught and takes the pile", a)
        assertEquals(b to Rank.FIVE, called.turn to called.rank)
    }

    @Test
    fun aSeatThatCallsARealPlayTakesThePile() {
        val called = game("AS AC 3C", "7C 8C", "9C 10C").playing(a, "AS AC").calling(c, "aces")

        called.assertPile("9C 10C AC AS", Bs.hand(c))
        called.assertTold("is wrong and takes the pile", c)
        assertEquals(b to Rank.TWO, called.turn to called.rank)
    }

    @Test
    fun onlyTheCardsThatWereCalledAreTurnedOverForEveryoneToSeeBeforeAnyoneTakesThem() {
        val played = game("AS 2C 4D 4C", "7C 8C", "JC 10C").playing(a, "AS").playing(b, "7C").playing(c, "JC").playing(a, "2C 4C")
        val called = Bs.play(played, c, Move.Say("BS on 4s"))

        called.assertTold("calls BS on two 4s!", c)
        for (seat in everyone) {
            val seen = Bs.view(called, seat).piles.associate { it.id to it.pieces }

            assertEquals(cards("4C 2C"), seen[Bs.shown])
            assertEquals(listOf(null, null, null), seen[Bs.pile])
        }
        assertTrue(listOf(played, Bs.settled(called)).none { state -> Bs.view(state, b).piles.any { it.id == Bs.shown } })
    }

    @Test
    fun theLastCardsOfAHandAreSeenBeforeTheyWin() {
        val last = Bs.play(game("AS AC", "7C 8C", "9C 10C"), a, Move.Play(Bs.hand(a), listOf(0, 1), Bs.pile, most = 4, word = "Play as aces"))

        last.assertTold("plays two aces", a)
        last.assertPile("AC AS", Bs.shown)
        assertNull(Bs.outcome(last))
    }

    @Test
    fun anyOtherSeatMayCallAPlayOnceAndOnlyUntilTheNext() {
        val played = game("AS 2C 3C", "7C 8C", "9C 10C").playing(a, "2C")

        assertEquals(listOf(emptyList(), listOf("BS on aces"), listOf("BS on aces")), played.calls())
        assertEquals(everyone.map { emptyList<String>() }, played.calling(c, "aces").calls())
        assertEquals(listOf(listOf("BS on 2s"), emptyList(), listOf("BS on 2s")), played.playing(b, "8C").calls())
    }

    @Test
    fun aCallThatComesTooLateIsNotOneOnTheNextPlay() {
        fun Match<BsState>.played(): Match<BsState> {
            val offer = snapshot(state.turn).moves.filterIsInstance<Move.Play>().single()

            return checkNotNull(play(state.turn, offer.copy(positions = listOf(0)), version))
        }

        val start = Match.start(Bs, players = 4, Rules.DEFAULT, seed = 1)
        // With neither play its own, the call is all it is ever offered
        val caller = start.seats.inTurnAfter(start.state.turn)[2]
        val once = start.played()
        val call = once.snapshot(caller).moves.single()

        assertNotNull(once.play(caller, call, once.version))
        assertNull(once.played().play(caller, call, once.version))
    }

    @Test
    fun theLastCardsOfAHandAreTurnedOverAndWinIfTheyAreReal() {
        val won = game("AS AC", "7C 8C", "9C 10C JC").playing(a, "AS AC")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b), setOf(c))), Bs.outcome(won))
        won.assertTold("wins the game", a)
        assertEquals(emptyList<Move>(), everyone.flatMap { Bs.legalMoves(won, it) })
    }

    @Test
    fun aSeatThatLiesAboutItsLastCardsTakesThePile() {
        val caught = game("AS 5C", "7C 8C", "9C 10C").playing(a, "AS 5C")

        assertNull(Bs.outcome(caught))
        caught.assertPile("5C AS", Bs.hand(a))
        caught.assertTold("is caught and takes the pile", a)
        assertEquals(everyone.map { emptyList<String>() }, caught.calls())
    }

    @Test
    fun aJokerIsAlwaysReal() {
        val called = game("AS *H 3C", "7C 8C", "9C 10C").playing(a, "AS *H").calling(c, "aces")

        called.assertTold("is wrong and takes the pile", c)
    }

    @Test
    fun twoDecksLetASeatPlayEight() {
        assertEquals(listOf(4, 8, 12), listOf(1, 2, 3).map { Bs.start(3, Rules.DEFAULT.with(Bs.decks, it), seed = 1).most })
    }

    @Test
    fun eachCallIsToldAsItsCallersAndEachLieAsItsPlayers() {
        fun play(seat: Seat, at: Int, ranks: String) = seat to Move.Play(Bs.hand(seat), listOf(at), Bs.pile, word = "Play as $ranks")
        fun call(seat: Seat, ranks: String) = seat to Move.Say("BS on $ranks")

        // a lies and is caught by c, and then is wrong to call b's 2
        val told = Bs.results(game("AS 5C", "2C 8C", "3C"), players = 3, play(a, 1, "aces"), call(c, "aces"), play(b, 0, "2s"), call(a, "2s"), play(c, 0, "3s"))

        assertEquals(listOf(1, 0, 0), told.line("Lies told"))
        assertEquals(listOf(1, 0, 0), told.line("Times caught"))
        assertEquals(listOf(0, 0, 1), told.line("BS called right"))
        assertEquals(listOf(1, 0, 0), told.line("BS called wrong"))
        assertEquals(listOf(2, 0, 0), told.line("Cards picked up"))
        assertEquals(listOf("2 piles taken"), told.totals.map { "$it" })
    }
}
