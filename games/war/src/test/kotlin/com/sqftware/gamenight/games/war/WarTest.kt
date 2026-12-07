package com.sqftware.gamenight.games.war

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.platform.Match
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Played
import com.sqftware.gamenight.platform.Refusal
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WarContractTest : CardGameContract<WarState>(War) {
    @Test
    fun aSeatAskedToTurnACardHasADeckUnlessItJustWonWithEveryCardItHad() {
        for (playthrough in playthroughs()) {
            for (match in playthrough.matches) {
                val withoutADeck = match.toAct.filter { match.state.table[War.deck(it)].isEmpty() }

                assertEquals("${playthrough.description}, version ${match.version}", listOfNotNull(match.state.winner).filter { it in withoutADeck }, withoutADeck)
            }
        }
    }
}

/** Decks are written bottom card first, so a seat turns the last card written. */
class WarTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)
    private val d = Seat(3)

    private fun WarState.flip(vararg seats: Seat) = seats.fold(this) { state, seat ->
        val flip = CardMove.Flip(War.deck(seat), War.faceUp(seat))
        assertEquals("what $seat may do", listOf(flip), War.legalMoves(state, seat))

        War.play(state, seat, flip)
    }

    private fun WarState.assertPile(expected: String, pile: PileId) = assertEquals(cards(expected), table[pile])

    /** A seat's cards off the table, wherever the last restock left them. */
    private fun WarState.held(seat: Seat) = (table[War.deck(seat)] + table[War.winnings(seat)]).toSet()

    @Test
    fun everySeatMayTurnACardAtOnceAndWaitsOnceItHas() {
        val dealt = War.deal(listOf(cards("2C 9H"), cards("3C 5S")))

        val afterA = dealt.flip(a)

        assertEquals(emptyList<CardMove>(), War.legalMoves(afterA, a))
        assertEquals(1, War.legalMoves(afterA, b).size)
    }

    @Test
    fun theHigherCardWinsAndTheCardsLieOnTheTableUntilTheNextIsTurned() {
        val won = War.deal(listOf(cards("2C 9H"), cards("3C 5S"))).flip(a, b)

        assertEquals(a, won.winner)
        won.assertPile("9H", War.faceUp(a))
        won.assertPile("5S", War.faceUp(b))
        won.assertPile("", War.winnings(a))

        val next = won.flip(b)

        next.assertPile("9H 5S", War.winnings(a))
        next.assertPile("", War.faceUp(a))
        next.assertPile("3C", War.faceUp(b))
        assertNull(next.winner)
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
    fun theTableIsToldOfAWarAndOfHowEachBattleEnds() {
        val tied = War.deal(listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))).flip(a, b)

        assertNull(War.notice(War.deal(listOf(cards("2C 9H"), cards("3C 5S")))))
        assertNull(War.notice(tied.flip(b).flip(a).flip(b)))
        assertEquals(Notice("War!"), War.notice(tied))
        assertEquals(Notice("War!"), War.notice(tied.flip(b)))
        assertEquals(Notice("takes the cards", a), War.notice(tied.flip(b, a)))

        val abandoned = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"), cards("2D 4D"))).flip(a, b, c, d)
        assertEquals(Notice("Nobody wins these cards"), War.notice(abandoned))
    }

    @Test
    fun theLastWordIsWhoWonTheGameHoweverItsLastBattleWent() {
        val outright = War.deal(listOf(cards("2C 9H"), cards("5S"))).flip(a, b)
        val byTheSeatOutsideAnAbandonedWar = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C"))).flip(a, b, c)
        val onCardsThoughItLostTheLastRound = War.deal(listOf(cards("2C 9H"), cards("3C 4D 4S 4H 5S")), rounds = 1).flip(a, b)

        assertEquals(Notice("wins the game", a), War.notice(outright))
        assertEquals(Notice("wins the game", c), War.notice(byTheSeatOutsideAnAbandonedWar))
        assertEquals(Notice("takes the cards", a), War.notice(onCardsThoughItLostTheLastRound.copy(roundsLeft = 1)))
        assertEquals(Notice("wins the game", b), War.notice(onCardsThoughItLostTheLastRound))
    }

    @Test
    fun theLastWordOfATieAtTheTopNamesNobody() {
        val everyone = War.deal(listOf(cards("7H"), cards("7S"))).flip(a, b)
        val twoOfThree = War.deal(listOf(cards("2C 2D 9H"), cards("3C 4D 5D 5H 8S 6S"), cards("3D 4S")), rounds = 1).flip(a, b, c)

        for (tied in listOf(everyone, twoOfThree)) {
            assertEquals(2, War.outcome(tied)!!.places.first().size)
            assertEquals(Notice("It's a tie for first place"), War.notice(tied))
        }
    }

    @Test
    fun theStakeFollowsTheHouseRule() {
        val decks = listOf(cards("2C KD 3D 4D 5D 7H"), cards("2S QC 3S 4S 5S 7S"))

        val won = War.deal(decks, stake = 1).flip(a, b, a, b)

        won.assertPile("5D", War.faceDown(a))
        won.assertPile("7H 4D", War.faceUp(a))
        assertEquals(1, War.start(players = 2, Rules.DEFAULT.with(War.stakeOption, 1), seed = 1).stake)
        assertEquals(3, War.start(players = 2, Rules.DEFAULT, seed = 1).stake)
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
        assertEquals(emptyList<CardMove>(), War.legalMoves(over, b))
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
        assertEquals(emptyList<CardMove>(), War.legalMoves(abandoned, a))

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
            val seen = War.view(state, seat).piles.associate { it.id to it.cards }

            assertEquals(cards("7H KD"), seen[War.faceUp(a)])
            assertEquals(cards("7S"), seen[War.faceUp(b)])
            for (hidden in listOf(War.deck(a), War.deck(b), War.faceDown(a), War.winnings(a), War.removed)) {
                assertEquals("$hidden as $seat sees it", emptySet<Card?>(), seen.getValue(hidden).filterNotNull().toSet())
            }
            assertEquals(3, seen.getValue(War.faceDown(a)).size)
        }
    }

    @Test
    fun seatsTurningAtTheSameMomentAreAllPlayedAndASecondTapIsNot() {
        val start = Match.start(War, players = 4, Rules.DEFAULT, seed = 1)
        fun flip(seat: Seat) = CardMove.Flip(War.deck(seat), War.faceUp(seat))

        // Everyone answers the first snapshot, as when four phones are tapped together
        val allTurned = listOf(a, b, c, d).fold(start) { match, seat ->
            (match.play(seat, flip(seat), seen = 0) as Played.Accepted).match
        }

        assertEquals(4, allTurned.version)
        // The battle is decided and every deck is offered again, so a second tap from any seat would clear a result
        // its player has not seen: the first seat's, or the last's, whose own tap decided it
        for (seat in listOf(a, d)) {
            assertEquals(Played.Refused(Refusal.STALE), allTurned.play(seat, flip(seat), seen = 0))
        }
    }

    @Test
    fun theWarWinnerTakesTheCardOfASeatThatStayedOutAndSeatsPlaceInTheOrderTheyGoOut() {
        val decks = listOf(cards("9D AD 3D 7H"), cards("8S KC 3S 7S"), cards("2C"))

        val warWon = War.deal(decks, stake = 1).flip(a, b, c, a, b)

        assertEquals(a, warWon.winner)
        assertEquals(listOf(setOf(c)), warWon.out)
        assertEquals(emptyList<CardMove>(), War.legalMoves(warWon, c))

        val over = warWon.flip(a, b)

        assertEquals(cards("7H AD 3D 7S KC 3S 2C").toSet(), over.held(a))
        assertEquals(Outcome(listOf(setOf(a), setOf(b), setOf(c))), War.outcome(over))
    }

    @Test
    fun withNoLimitOnItsRoundsAGameGoesOn() {
        val decks = listOf(cards("2C 3D 9H"), cards("3C 4D 5S"))

        assertNull(War.outcome(War.deal(decks).flip(a, b, a, b)))
        assertNull(War.start(players = 2, Rules.DEFAULT, seed = 1).roundsLeft)
        assertEquals(30, War.start(players = 2, Rules.DEFAULT.with(War.roundsOption, Rounds(30)), seed = 1).roundsLeft)
        assertEquals(listOf("All", "30", "60", "100"), War.roundsOption.choices.map { it.toString() })
    }

    @Test
    fun whenItsRoundsRunOutTheMostCardsWinsCountingThoseJustWon() {
        // Before the last card is turned b holds more, and what it loses to a lies on the table
        val lastRound = War.deal(listOf(cards("2C 2D 9H"), cards("3C 4D 4S 5S")), rounds = 1).flip(a)
        assertNull(War.outcome(lastRound))

        val over = lastRound.flip(b)

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), War.outcome(over))
        assertEquals(emptyList<CardMove>(), War.legalMoves(over, a) + War.legalMoves(over, b))
    }

    @Test
    fun aWarIsPartOfTheRoundThatCameToIt() {
        val decks = listOf(cards("2C 3H KD 5D 7H"), cards("2S 4H QC 5S 7S"))

        val warWon = War.deal(decks, stake = 1, rounds = 2).flip(a, b, a, b)

        assertEquals(1, warWon.roundsLeft)
        assertNull(War.outcome(warWon))
    }

    @Test
    fun seatsWithAsManyCardsWhenTheRoundsRunOutShareAPlaceAboveThoseAlreadyOut() {
        val round = War.deal(listOf(cards("2C 2D 9H"), cards("3C 4D 5S"), cards("3D 4C 6S"), cards("2H")), rounds = 1)

        assertEquals(Outcome(listOf(setOf(a), setOf(b, c), setOf(d))), War.outcome(round.flip(a, b, c, d)))
    }

    @Test
    fun theCardsOfAWarAbandonedInTheLastRoundCountForNobody() {
        val over = War.deal(listOf(cards("7H"), cards("7S"), cards("2C 3C 5C"), cards("2D 4D")), rounds = 1).flip(a, b, c, d)

        assertEquals(Ended.Abandoned, over.ended)
        assertEquals(Outcome(listOf(setOf(c), setOf(d), setOf(a, b))), War.outcome(over))
    }

    @Test
    fun aGameWonBeforeItsRoundsRunOutEndsThere() {
        val over = War.deal(listOf(cards("2C 9H"), cards("5S")), rounds = 5).flip(a, b)

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), War.outcome(over))
    }

    @Test
    fun aNewcomerIsToldHowToPlay() {
        val told = listOf(
            "Win all the cards. Everyone starts with an equal share of the pack, face down.",
            "Each round, everyone turns over their top card. The highest card takes them all, and aces are high. " +
                "When your deck runs out, the cards you have won become your new deck.",
            "If the highest cards tie, it's war! The tied players each lay some cards face down and turn over one more. " +
                "The highest of those takes everything on the table.",
            "Run out of cards and you're out. The last player with cards wins.",
        )

        assertEquals(told, War.howToPlay(Rules.DEFAULT))
    }

    @Test
    fun aNewcomerIsToldOfTheHouseRules() {
        fun told(rules: Rules) = War.howToPlay(rules).joinToString(" ")

        val limited = told(Rules.DEFAULT.with(War.roundsOption, Rounds(60)))
        assertTrue(limited, "Win the most cards. " in limited && "you're out. After 60 rounds, the player with the most cards wins." in limited)
        assertTrue(limited, "all the cards" !in limited && "last player" !in limited)

        for ((stake, laid) in listOf(1 to "lay a card face down", 2 to "lay two cards face down")) {
            val staked = told(Rules.DEFAULT.with(War.stakeOption, stake))
            assertTrue(staked, laid in staked)
        }
    }

    @Test
    fun anUnevenDealSetsTheSpareCardAside() {
        val three = War.start(players = 3, Rules.DEFAULT, seed = 1)

        assertEquals(listOf(17, 17, 17), listOf(a, b, c).map { three.table[War.deck(it)].size })
        assertEquals(1, three.table[War.removed].size)
        assertEquals(52, three.table.cards.toSet().size)
    }
}
