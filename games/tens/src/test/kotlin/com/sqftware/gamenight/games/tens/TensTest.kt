package com.sqftware.gamenight.games.tens

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.tens.Tens.addingUpTo
import com.sqftware.gamenight.games.tens.Tens.deck
import com.sqftware.gamenight.games.tens.Tens.draw
import com.sqftware.gamenight.games.tens.Tens.hand
import com.sqftware.gamenight.games.tens.Tens.pass
import com.sqftware.gamenight.games.tens.Tens.stacks
import com.sqftware.gamenight.games.tens.Tens.worth
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.movesShown
import com.sqftware.gamenight.table.nextRound
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TensContractTest : CardGameContract<TensState>(Tens) {
    override fun pack(players: Int, rules: Rules): List<Card> = pack(decks = if (players > 4) 2 else 1).filter { it.rank !in setOf(Rank.JACK, Rank.QUEEN, Rank.KING) }

    @Test
    fun everyStackGoesDownFromA10InPlaysThatAddUpToTheTopCardAndEndWithTheirHighest() = everyMatch { match, told ->
        for (stack in match.state.stacks.map { match.state.table[it] }) {
            assertEquals(told, Rank.TEN, stack.first().rank)
            assertTrue("$told: $stack", stack.drop(1).comesOfPlaysOn(stack.first().worth))
        }
    }

    private fun List<Card>.comesOfPlaysOn(top: Int): Boolean = isEmpty() || indices.any { last ->
        val play = take(last + 1)

        play.sumOf { it.worth } == top && play.maxOf { it.worth } == play.last().worth && drop(last + 1).comesOfPlaysOn(play.last().worth)
    }
}

/** Seat a is to move, and the last seat has dealt. */
class TensTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private fun game(vararg hands: String, stacks: String = "10H", deck: String = "", rules: Rules = movesShown) = Tens.deal(hands.map(::cards), cards(stacks).map(::listOf), cards(deck), rules)

    private fun TensState.making(vararg moves: Move) = moves.fold(this) { state, move -> Tens.making(state, state.turn, move) }

    private fun TensState.play(text: String, stack: Int = 0) = Move.Play(hand(turn), cards(text).map { table[hand(turn)].indexOf(it) }.sorted(), stacks[stack])

    private fun TensState.playing(text: String, stack: Int = 0) = making(play(text, stack))

    /** The cards of each play that the seat in turn may make on a stack. */
    private fun TensState.plays(stack: Int = 0) = Tens.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.to == stacks[stack] }.map { play -> play.positions.map { table[hand(turn)][it] } }

    private fun TensState.points() = scores.values.toList()

    /** The first round that a dealt, as its pass ends it and that puts b out. */
    private fun puttingOutB(players: Int) = Tens.start(players, movesShown, seed = 1).run {
        copy(table = table.moveAll(deck, hand(b)), scores = scores + (setOf(b) to 95), dealer = a, turn = a, passes = players - 1).making(pass)
    }

    @Test
    fun everyoneIsDealtTenCardsOrNineWithFourOrSevenOrEightWithEight() {
        val dealt = Tens.players.associateWith { Tens.start(it, Rules.DEFAULT, seed = 1) }

        assertEquals(listOf(10, 10, 9, 10, 10, 9, 8), dealt.map { (players, state) -> seats(players).map { state.table[hand(it)].size }.distinct().single() })
        assertEquals(listOf(16, 6, 0, 22, 12, 9, 8), dealt.values.map { it.table[deck].size })
    }

    @Test
    fun every10StartsAStackAndTwoPacksHaveEight() {
        for ((players, tens) in listOf(4 to 4, 5 to 8)) {
            val dealt = Tens.start(players, Rules.DEFAULT, seed = 1)

            assertEquals(List(tens) { listOf(Rank.TEN) }, dealt.stacks.map { stack -> dealt.table[stack].map { it.rank } })
        }
    }

    @Test
    fun aPlayAddsUpToTheTopCardOfItsStack() {
        val game = game("AS 3S 6S 7S 9D", "2C", stacks = "10H 7H")

        assertEquals(listOf(cards("AS 3S 6S"), cards("AS 9D"), cards("3S 7S")), game.plays(stack = 0))
        assertEquals(listOf(cards("AS 6S"), cards("7S")), game.plays(stack = 1))
    }

    @Test
    fun theHighestCardPlayedIsTheOneToAddUpToNext() {
        val played = game("7S AS 3S", "2C 5C 9C").playing("7S 3S")

        assertEquals(cards("10H 3S 7S"), played.table[played.stacks.single()])
        assertEquals(b, played.turn)
        assertEquals(listOf(cards("2C 5C")), played.plays())
    }

    @Test
    fun everyWayToAddUpIsFoundOnce() {
        assertEquals(listOf(listOf(0, 1, 2), listOf(0, 3), listOf(1, 3), listOf(4)), cards("AS AC 2D 3D 4H").run { addingUpTo(4) })
        assertEquals(emptyList<List<Int>>(), cards("6S 7D").addingUpTo(5))
    }

    @Test
    fun aSeatDrawsWhileThereIsADeckAndMayPlayThatCardAtOnce() {
        val game = game("9S", "9C", deck = "2H AH")

        assertEquals(listOf(draw), Tens.legalMoves(game, a))

        val drawn = game.making(draw)

        assertEquals(a, drawn.turn)
        assertEquals(cards("AH 9S"), drawn.table[hand(a)])
        assertEquals(listOf(drawn.play("AH 9S"), endTurn), Tens.legalMoves(drawn, a))
        assertEquals(b, drawn.making(endTurn).turn)
    }

    @Test
    fun aSeatMayPassOnlyOnceTheDeckIsEmptyEvenIfItCouldPlay() {
        val game = game("AS 9S", "9C")

        assertEquals(listOf(game.play("AS 9S"), pass), Tens.legalMoves(game, a))
        assertEquals(b, game.making(pass).turn)
    }

    @Test
    fun whoeverRunsOutEndsTheRoundAndTheRestScoreWhatTheyHold() {
        val over = game("AS 9S", "2C 5C", "9D 8D").playing("AS 9S")

        assertTrue(over.isRoundOver)
        assertEquals(listOf(0, 7, 17), over.points())
        assertNull(Tens.outcome(over))
        assertEquals("every hand is shown", cards("8D 9D"), Tens.view(over, a).pile(hand(c))?.pieces)
    }

    @Test
    fun theRoundEndsOnceEveryonePassesInARowAndEveryoneScores() {
        val passing = game("AS 9S 9H", "8C", "7D").making(pass, pass)

        assertEquals(false, passing.isRoundOver)
        assertEquals(listOf(19, 8, 7), passing.making(pass).points())
        assertEquals(false, game("9S", "AC 9C 5C", "7D").making(pass).playing("AC 9C").making(pass, pass).isRoundOver)
    }

    @Test
    fun aSeatIsOutOnceItReachesTheLimitAndNotBefore() {
        val before = game("AS 9S", "9C", "9D").copy(scores = seats(3).zip(listOf(0, 90, 91)).associate { (seat, score) -> setOf(seat) to score })
        val over = before.playing("AS 9S")

        assertEquals(listOf(0, 99, 100), over.points())
        assertEquals(listOf(a, b), over.stillIn)
    }

    @Test
    fun allButThe10sGoBackToTheDeckBeforeTheNextDeal() {
        val gathered = Tens.play(puttingOutB(players = 3), a, nextRound)

        assertEquals(List(4) { listOf(Rank.TEN) }, gathered.stacks.map { stack -> gathered.table[stack].map { it.rank } })
        assertEquals(36, gathered.table[deck].size)
        assertEquals("nobody has a move until they are dealt", emptyList<Move>(), seats(3).flatMap { Tens.legalMoves(gathered, it) })
    }

    @Test
    fun twoPacksStayInPlayAsSeatsGoOut() {
        val next = Tens.making(puttingOutB(players = 5), a, nextRound)

        assertEquals(8, next.stacks.size)
        assertEquals(listOf(10, 0, 10, 10, 10), seats(5).map { next.table[hand(it)].size })
    }

    @Test
    fun theDealMovesToTheLeftPastWhoeverIsOut() {
        val over = puttingOutB(players = 3)
        val next = Tens.making(over, a, nextRound)

        assertEquals(mapOf(b to 1), over.outIn)
        assertEquals(listOf(c, a), listOf(next.dealer, next.turn))
        assertEquals(listOf(10, 0, 10), seats(3).map { next.table[hand(it)].size })
        assertNull("nothing lies there", Tens.view(next, a).pile(hand(b)))
    }

    @Test
    fun theLastSeatLeftWinsAndTheRestArePlacedByHowLongTheyLasted() {
        val before = game("AS 9S", "9C", "5C").copy(scores = seats(3).zip(listOf(99, 95, 120)).associate { (seat, score) -> setOf(seat) to score }, outIn = mapOf(c to 2), round = 3)
        val over = before.copy(table = before.table.moveAll(hand(c), deck)).playing("AS 9S")

        assertEquals(outcomeOf(listOf(setOf(a), setOf(b), setOf(c))), Tens.outcome(over))
        assertEquals(listOf("Out in round 3", "Score 104 (+9)"), Tens.facts(over, a).filter { b in it.seats }.map { it.words })
    }

    @Test
    fun ifEveryoneLeftGoesOutTogetherTheLowestScoreWins() {
        val over = game("9S 9H", "9C", rules = movesShown.with(Tens.limitOption, 50)).copy(scores = mapOf(setOf(a) to 45, setOf(b) to 49)).making(pass, pass)

        assertEquals(listOf(63, 58), over.points())
        assertEquals(outcomeOf(listOf(setOf(b), setOf(a)), tiebreaks = mapOf(0 to "lower score")), Tens.outcome(over))
    }

    @Test
    fun aWrongTrySaysWhatItAddsUpTo() {
        val match = Tens.matchFrom(game("4S 5S", "9C", rules = Rules.DEFAULT), players = 2)
        val tried = checkNotNull(match.play(a, Move.Play(hand(a), listOf(0, 1), PileId("pile0")), match.version))

        assertEquals(match.state, tried.state)
        assertEquals("That adds up to 9, not 10", tried.snapshot(a).view.notice?.text)
    }

    @Test
    fun theStatsCountWhatEachSeatDid() {
        val game = game("AS 2S 7S", "9C 8C", deck = "2H", rules = movesShown.with(Tens.limitOption, 50)).copy(scores = mapOf(setOf(a) to 0, setOf(b) to 40))
        val results = Tens.results(game, players = 2, a to game.play("AS 2S 7S"))

        assertEquals(listOf(1, 0), results.line("Rounds won"))
        assertEquals(listOf(3, null), results.line("Most cards at once"))
        assertEquals(listOf(null, 17), results.line("Worst round"))
        assertNull(results.line("Cards drawn"))
    }
}
