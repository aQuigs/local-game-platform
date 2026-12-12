package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.collects
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WarContractTest : CardGameContract<WarState>(War) {
    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[War.jokers])

    @Test
    fun aSeatAskedToTurnACardHasADeck() = everyMatch { match, told ->
        val turning = match.toAct.filter { seat -> War.legalMoves(match.state, seat).none { it.collects } }

        assertEquals(told, emptyList<Seat>(), turning.filter { match.state.table[War.deck(it)].isEmpty() })
    }
}

/** Decks are written bottom card first, so a seat turns the last card written. */
class WarTest {
    private val oneDown = Rules.DEFAULT.with(War.stakeOption, 1)

    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun turn(seat: Seat) = Move.Flip(War.deck(seat), War.faceUp(seat))

    private fun lay(seat: Seat) = Move.Flip(War.deck(seat), War.faceDown(seat), "Lay face down")

    private fun WarState.collecting(): WarState {
        val winner = checkNotNull(winner)
        val move = War.legalMoves(this, winner).single()
        assertTrue("$winner may $move", move.collects)

        return War.play(this, winner, move)
    }

    /** Each seat turns a card, in a war once it has laid its whole stake, and once a battle that has been won is collected. */
    // Not a vararg, which Kotlin does not allow of a value class
    private fun WarState.flip(one: Seat, two: Seat? = null, three: Seat? = null, four: Seat? = null, five: Seat? = null) = listOfNotNull(one, two, three, four, five).fold(this) { state, seat ->
        val staked = generateSequence(if (state.winner == null) state else state.collecting()) { now -> if (War.legalMoves(now, seat) == listOf(lay(seat))) War.play(now, seat, lay(seat)) else null }.last()
        assertEquals("what $seat may do", listOf(turn(seat)), War.legalMoves(staked, seat))

        War.play(staked, seat, turn(seat))
    }

    private fun WarState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    /** A seat's cards off the table, wherever the last restock left them. */
    private fun WarState.held(seat: Seat) = (table[War.deck(seat)] + table[War.winnings(seat)]).toSet()

    @Test
    fun everySeatMayTurnACardAtOnceAndWaitsOnceItHas() {
        val dealt = War.deal(listOf(cards("2C 9H"), cards("3C 5S")))

        val afterA = dealt.flip(a)

        assertEquals(emptyList<Move>(), War.legalMoves(afterA, a))
        assertEquals(1, War.legalMoves(afterA, b).size)
    }

    @Test
    fun theHigherCardWinsAndTheCardsLieOnTheTableUntilItsWinnerCollectsThem() {
        val won = War.deal(listOf(cards("2C 9H"), cards("3C 5S"))).flip(a, b)

        assertEquals(a, won.winner)
        won.assertPile("9H", War.faceUp(a))
        won.assertPile("5S", War.faceUp(b))
        won.assertPile("", War.winnings(a))
        assertEquals(listOf(Move.Say("Collect", listOf(War.faceUp(a), War.faceUp(b)))), War.legalMoves(won, a))
        assertEquals("only the winner may go on", emptyList<Move>(), War.legalMoves(won, b))

        val next = won.collecting()

        next.assertPile("9H 5S", War.winnings(a))
        next.assertPile("", War.faceUp(a))
        next.assertPile("", War.faceUp(b))
        assertNull(next.winner)
        assertNull(War.notice(next, a))
        assertEquals("then everyone turns a card again", listOf(listOf(turn(a)), listOf(turn(b))), listOf(a, b).map { War.legalMoves(next, it) })
    }

    @Test
    fun aTieIsAWarEachSeatStakesThenTurnsAndTheWinnerTakesEverything() {
        val tied = War.deal(listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b)
        assertNull(tied.winner)

        val won = tied.flip(b, a)

        assertEquals(a, won.winner)
        won.assertPile("7H KD", War.faceUp(a))
        won.assertPile("5D 4D 3D", War.faceDown(a))
        won.assertPile("7S QC", War.faceUp(b))
        won.assertPile("5S 4S 3S", War.faceDown(b))

        val next = won.flip(a)

        assertEquals(cards("7H KD 5D 4D 3D 7S QC 5S 4S 3S").toSet(), next.held(a))
        next.assertPile("2C", War.faceUp(a))
        next.assertPile("", War.faceDown(b))
    }

    @Test
    fun aStakeIsLaidOneCardAtATimeAndNothingIsTurnedUntilItAllIs() {
        val tied = War.deal(listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b)

        val staked = listOf("5D", "5D 4D", "5D 4D 3D").fold(tied) { state, laid ->
            assertEquals(listOf(lay(a)), War.legalMoves(state, a))

            War.play(state, a, lay(a)).also {
                it.assertPile(laid, War.faceDown(a))
                it.assertPile("7H", War.faceUp(a))
                assertEquals(Notice("War!"), War.notice(it, a))
                assertEquals("one seat's stake is not the other's", listOf(lay(b)), War.legalMoves(it, b))
            }
        }

        assertEquals(listOf(turn(a)), War.legalMoves(staked, a))
    }

    @Test
    fun aWarThatTiesIsAnotherWithAStakeOfItsOwn() {
        val won = War.deal(listOf(cards("2C KD 3D 8H 4D 7H"), cards("2S QC 3S 8S 4S 7S")), rules = oneDown).flip(a, b, a, b).flip(a, b)

        assertEquals(a, won.winner)
        won.assertPile("4D 3D", War.faceDown(a))
        won.assertPile("7H 8H KD", War.faceUp(a))
    }

    @Test
    fun theTableIsToldOfAWarAndOfHowEachBattleEnds() {
        val tied = War.deal(listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b)

        assertNull(War.notice(War.deal(listOf(cards("2C 9H"), cards("3C 5S"))), a))
        assertNull(War.notice(tied.flip(b).flip(a).flip(b), a))
        assertEquals(Notice("War!"), War.notice(tied, a))
        assertEquals(Notice("War!"), War.notice(tied.flip(b), a))
        assertEquals(Notice("wins the round", a), War.notice(tied.flip(b, a), a))

        val abandoned = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"), cards("2D 4D"))).flip(a, b, c, d)
        assertEquals(Notice("Nobody wins the round"), War.notice(abandoned, a))
    }

    @Test
    fun theLastWordIsWhoWonTheGameHoweverItsLastBattleWent() {
        val outright = War.deal(listOf(cards("2C 9H"), cards("5S"))).flip(a, b)
        val byTheSeatOutsideAnAbandonedWar = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"))).flip(a, b, c)

        assertEquals(Notice("wins the game", a), War.notice(outright, a))
        assertEquals(Notice("wins the game", c), War.notice(byTheSeatOutsideAnAbandonedWar, a))
    }

    @Test
    fun theLastWordOfATieAtTheTopNamesNobody() {
        val tied = War.deal(listOf(cards("7H"), cards("7S"))).flip(a, b)

        assertEquals(Notice("It's a tie for first place"), War.notice(tied, a))
    }

    @Test
    fun theStakeFollowsTheHouseRule() {
        val decks = listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))

        val won = War.deal(decks, rules = oneDown).flip(a, b, a, b)

        won.assertPile("5D", War.faceDown(a))
        won.assertPile("7H 4D", War.faceUp(a))
    }

    @Test
    fun aSeatShortOfCardsInAWarStakesWhatItCanAndTurnsItsLast() {
        val won = War.deal(listOf(cards("KD 3D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b, a, b)

        won.assertPile("3D", War.faceDown(a))
        won.assertPile("7H KD", War.faceUp(a))
        assertEquals(a, won.winner)
        assertNull(War.outcome(won))
    }

    @Test
    fun aSeatThatTiesWithItsLastCardDropsOutOfTheWarAndLosesIt() {
        val over = War.deal(listOf(cards("7H"), cards("2S 7S"))).flip(a, b)

        assertEquals(b, over.winner)
        assertEquals(Outcome(listOf(setOf(b), setOf(a))), War.outcome(over))
        assertEquals(emptyList<Move>(), War.legalMoves(over, b))
    }

    @Test
    fun aWarNobodyCanFinishIsAbandonedWithItsCardsLeftToSeeAndItsSeatsShareAPlace() {
        val over = War.deal(listOf(cards("7H"), cards("7S"))).flip(a, b)

        assertEquals(Ended.Abandoned, over.ended)
        over.assertPile("7H", War.faceUp(a))
        over.assertPile("7S", War.faceUp(b))
        assertEquals(Outcome(listOf(setOf(a, b))), War.outcome(over))
    }

    @Test
    fun aSeatOutsideAnAbandonedWarOutlastsTheSeatsInIt() {
        val over = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"))).flip(a, b, c)

        assertEquals(Ended.Abandoned, over.ended)
        assertEquals(Outcome(listOf(setOf(c), setOf(a, b))), War.outcome(over))
    }

    @Test
    fun theCardsOfAnAbandonedWarLeaveTheGameWhenTheNextCardIsTurned() {
        val abandoned = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"), cards("2D 4D"))).flip(a, b, c, d)
        assertEquals(Ended.Abandoned, abandoned.ended)
        assertEquals(emptyList<Move>(), War.legalMoves(abandoned, a))

        val next = abandoned.flip(c)

        assertEquals(cards("7H 7S 3C 4D").toSet(), next.table[War.removed].toSet())
        next.assertPile("2C", War.faceUp(c))
        assertNull(next.ended)
    }

    @Test
    fun aDeckThatRunsOutIsRestockedAtOnceFromTheSeatsWinnings() {
        val won = War.deal(listOf(cards("2C 9H"), cards("3C 4C 5S"))).flip(a, b)

        val lastCardTurned = won.flip(b, a)

        assertEquals(cards("9H 5S").toSet(), lastCardTurned.table[War.deck(a)].toSet())
        lastCardTurned.assertPile("", War.winnings(a))
        lastCardTurned.assertPile("2C", War.faceUp(a))
    }

    @Test
    fun aWinnerWithEveryCardOnTheTableTurnsFromWhatItCollects() {
        val won = War.deal(listOf(cards("9H"), cards("3C 5S"))).flip(a, b)
        won.assertPile("", War.deck(a))

        val next = won.flip(a)

        assertEquals(cards("9H 5S").toSet(), next.held(a) + next.table[War.faceUp(a)])
        assertEquals(1, next.table[War.faceUp(a)].size)
    }

    @Test
    fun everySeatSeesTheCardsPlayedAndOnlyTheBacksOfTheRest() {
        val state = War.deal(listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b, a)

        for (seat in listOf(a, b)) {
            val seen = War.view(state, seat).piles.associate { it.id to it.pieces }

            assertEquals(cards("7H KD"), seen[War.faceUp(a)])
            assertEquals(cards("7S"), seen[War.faceUp(b)])
            for (hidden in listOf(War.deck(a), War.deck(b), War.faceDown(a), War.removed)) {
                assertEquals("$hidden as $seat sees it", emptySet<Card?>(), seen.getValue(hidden).filterNotNull().toSet())
            }
            assertEquals(3, seen.getValue(War.faceDown(a)).size)
        }
    }

    @Test
    fun theStakesOfAWarAreTurnedUpOnceItEndsAndTheNextAreFaceDownAgain() {
        fun WarState.stakes() = War.view(this, a).piles.filter { it.id in listOf(War.faceDown(a), War.faceDown(b)) }
        val tied = War.deal(listOf(cards("2C KH 8H 9D 4D 7H"), cards("2S QS 8S 9S 4S 7S")), rules = oneDown).flip(a, b)
        val secondWar = tied.flip(a, b)
        val won = secondWar.flip(a, b)

        assertEquals(listOf(listOf(null), listOf(null)), secondWar.stakes().map { it.pieces })
        assertEquals(listOf(cards("4D 8H"), cards("4S 8S")), won.stakes().map { it.pieces })
        assertTrue(won.stakes().all { it.layout == PileLayout.ROW })

        val next = won.flip(a)
        assertEquals(listOf(Faces.DOWN, Faces.DOWN), next.stakes().map { next.table.faces(it.id) })
    }

    @Test
    fun theStakesOfAnAbandonedWarAreTurnedUpToo() {
        val abandoned = War.deal(listOf(cards("9D 4D 7H"), cards("9S 4S 7S"), cards("2C 3C"), cards("2D 5D")), rules = oneDown).flip(a, b, c, d).flip(a, b)

        assertEquals(Ended.Abandoned, abandoned.ended)
        assertEquals(cards("4D"), War.view(abandoned, c).piles.single { it.id == War.faceDown(a) }.pieces)
    }

    @Test
    fun theCardsOfABattleLieInTheMiddleOfTheTable() {
        val piles = War.view(War.start(players = 2, Rules.DEFAULT, seed = 1), a).piles

        assertEquals(listOf(a, b).flatMap { listOf(War.faceDown(it), War.faceUp(it)) }, piles.filter { it.place == PilePlace.InMiddle }.map { it.id })
    }

    @Test
    fun seatsTurningAtTheSameMomentAreAllPlayedAndASecondTapIsNot() {
        val start = Match.start(War, players = 4, Rules.DEFAULT, seed = 1)

        // Everyone answers the first snapshot, as when four phones are tapped together
        val allTurned = listOf(a, b, c, d).fold(start) { match, seat ->
            match.play(seat, turn(seat), seen = 0)!!
        }

        assertEquals(4, allTurned.version)
        // Nor is it once the battle has been collected and every deck is offered again
        val winner = checkNotNull(allTurned.state.winner)
        val collected = allTurned.play(winner, War.legalMoves(allTurned.state, winner).single(), allTurned.version)!!
        for (seat in listOf(a, d)) {
            assertNull(allTurned.play(seat, turn(seat), seen = 0))
            assertNull(collected.play(seat, turn(seat), seen = 0))
        }
    }

    @Test
    fun theWarWinnerTakesTheCardOfASeatThatStayedOutAndSeatsPlaceInTheOrderTheyGoOut() {
        val decks = listOf(cards("9D AD 3D 7H"), cards("8S KC 3S 7S"), cards("2C"))

        val warWon = War.deal(decks, rules = oneDown).flip(a, b, c, a, b)

        assertEquals(a, warWon.winner)
        assertEquals(listOf(setOf(c)), warWon.contenders.out)
        assertEquals(emptyList<Move>(), War.legalMoves(warWon, c))

        val over = warWon.flip(a, b)

        assertEquals(cards("7H AD 3D 7S KC 3S 2C").toSet(), over.held(a))
        assertEquals(Outcome(listOf(setOf(a), setOf(b), setOf(c))), War.outcome(over))
    }

    @Test
    fun aNewcomerIsToldHowManyCardsAWarLaysFaceDown() {
        for ((stake, laid) in listOf(1 to "a card", 2 to "two cards", 3 to "some cards")) {
            val told = War.howToPlay(Rules.DEFAULT.with(War.stakeOption, stake)).joinToString()
            assertTrue(told, "each lay $laid face down" in told)
        }
    }

    @Test
    fun anUnevenDealSetsTheSpareCardAside() {
        val three = War.start(players = 3, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(17, 17, 17), listOf(a, b, c).map { three.table[War.deck(it)].size })
        assertEquals(1, three.table[War.removed].size)
        assertEquals(52, three.table.cards.toSet().size)
    }

    @Test
    fun aJokerBeatsAnAce() {
        assertEquals(b, War.deal(listOf(cards("2C AH"), cards("3C *S"))).flip(a, b).winner)
    }

    @Test
    fun everyoneFightsInAWarWhereThatIsTheRule() {
        val decks = listOf("2C 9H KD", "3C 5S KS", "AC 8H 4D").map(::cards)
        val war = War.deal(decks, rules = oneDown.with(War.everyoneOption, true)).flip(a, b, c)

        assertEquals(setOf(a, b, c), war.toFlip)
        assertEquals("the lowest card may win it yet", c, war.flip(a, b, c).winner)
        assertEquals(setOf(a, b), War.deal(decks).flip(a, b, c).toFlip)
    }
}
