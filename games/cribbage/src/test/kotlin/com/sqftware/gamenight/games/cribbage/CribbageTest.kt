package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.cribbage.Cribbage.crib
import com.sqftware.gamenight.games.cribbage.Cribbage.cut
import com.sqftware.gamenight.games.cribbage.Cribbage.deck
import com.sqftware.gamenight.games.cribbage.Cribbage.go
import com.sqftware.gamenight.games.cribbage.Cribbage.hand
import com.sqftware.gamenight.games.cribbage.Cribbage.nothing
import com.sqftware.gamenight.games.cribbage.Cribbage.played
import com.sqftware.gamenight.games.cribbage.Cribbage.starter
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Pegboard.Companion.peg
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.partners
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CribbageContractTest : CardGameContract<CribbageState>(Cribbage) {
    @Test
    fun theCountNeverGoesOver31() = everyMatch { match, told -> assertTrue(told, match.state.table[played].sumOf { it.worth } <= 31) }
}

/** Seat a deals, so b plays first. */
class CribbageTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private fun CribbageState.give(text: String, to: PileId) = cards(text).fold(this) { state, card -> state.copy(table = state.table.move(deck, listOf(state.table[deck].indexOf(card)), to)) }

    /** The deck with the cards of [text] on top, the last of them topmost. */
    private fun CribbageState.onTop(text: String) = give(text, starter).run { copy(table = table.moveAll(starter, deck)) }

    /** Each seat holds one of [hands], with [top] about to be turned up. */
    private fun dealt(vararg hands: String, top: String = "KS", laid: String = "", scores: List<Int>? = null): CribbageState {
        val fresh = Cribbage.start(hands.size, Rules.DEFAULT, seed = 1)
        val held = hands.foldIndexed(fresh) { index, state, text -> state.give(text, hand(Seat(index))) }.give(laid, crib).onTop(top)

        return held.copy(
            step = Step.STARTER,
            turn = b,
            kept = seats(hands.size).associateWith { held.table[hand(it)] },
            board = if (scores == null) held.board else held.board.copy(pegs = held.scores.keys.zip(scores) { side, score -> side to listOf(0, score) }.toMap()),
        )
    }

    private fun CribbageState.making(seat: Seat, move: Move) = Cribbage.making(this, seat, move)

    private fun CribbageState.offered(seat: Seat) = Cribbage.legalMoves(this, seat)

    private fun CribbageState.turningUp() = making(b, Move.Flip(deck, starter, "Cut"))

    private fun CribbageState.playing(seat: Seat, text: String) = making(seat, Move.Play(hand(seat), listOf(table[hand(seat)].indexOf(card(text))), played))

    private fun CribbageState.pegging() = checkNotNull(due).let { making(it.seat, if (it.points == 0) nothing else peg(it.points)) }

    private val CribbageState.score get() = scores.values.toList()

    @Test
    fun whoeverCutsTheLowestCardDealsAndAnAceIsLowest() {
        fun cutting(cards: String) = Cribbage.start(players = 2, Rules.DEFAULT, seed = 1).onTop(cards).making(a, Move.Flip(deck, cut(a), "Cut")).making(b, Move.Flip(deck, cut(b), "Cut"))

        val ace = cutting("AD KC")

        assertEquals(listOf(emptyList(), listOf(Cribbage.deal)), seats(2).map { ace.offered(it) })
        assertEquals(Step.CUT, cutting("KD KC").step)
    }

    @Test
    fun aHandIsSixCardsForTwoPlayersAndFiveForMoreAndEachKeepsFour() {
        for ((players, held) in mapOf(2 to 6, 3 to 5, 4 to 5)) {
            val dealt = Cribbage.start(players, Rules.DEFAULT, seed = 1).copy(step = Step.DEAL).making(a, Cribbage.deal)
            val laid = seats(players).fold(dealt) { state, seat -> state.making(seat, state.offered(seat).first()) }

            assertEquals(List(players) { held }, seats(players).map { dealt.table[hand(it)].size })
            assertEquals(List(players + 1) { 4 }, (seats(players).map(::hand) + crib).map { laid.table[it].size })
            assertEquals(Step.STARTER, laid.step)
        }
    }

    @Test
    fun aJackTurnedUpIsTwoForTheDealer() {
        val turned = dealt("2C 3C 4C 5C", "6D 7D 8D 9D", top = "JS", scores = listOf(10, 0)).turningUp()

        assertEquals(listOf(listOf(peg(2)), emptyList()), seats(2).map { turned.offered(it) })
        // The peg behind has jumped the one ahead
        assertEquals(listOf(12, 10), turned.pegging().board.pegs.getValue(setOf(a)))
    }

    @Test
    fun whoeverCannotPlaySaysGoAndWhoeverPlayedLastPegsOne() {
        val stuck = dealt("KC KD 9C 8C", "QC QD 10D 2D").turningUp().playing(b, "QC").playing(a, "KC").playing(b, "10D")

        assertEquals(listOf(go), stuck.offered(a))

        val over = stuck.making(a, go)

        // With only a 2 and a queen left at 30, b need not say it too
        assertEquals(Notice("gets 1 for the last card", b), over.said)
        assertEquals(listOf(peg(1)), over.offered(b))

        val next = over.pegging()

        assertEquals(emptyList<Card>(), next.table[played])
        assertEquals(a, next.turn)
    }

    @Test
    fun whileTheOtherPlaysToTheCountASeatSetsAsideAnyCardOfItsHand() {
        val dealt = dealt("KC KD 9C 8C", "QC QD 10D 2D")
        val playing = dealt.turningUp()

        assertEquals(emptyList<Move>(), Cribbage.premoves(dealt, a))
        assertEquals(emptyList<Move>(), Cribbage.premoves(playing, b))
        assertEquals(playing.playing(b, "QC").offered(a), Cribbage.premoves(playing, a).map { it.first })
    }

    @Test
    fun aSeatKeepsItsCardSetAsideWhileTheOtherPegsForTheCardBeforeIt() {
        val fifteen = dealt("5C KD 9C 8C", "QC QD 10D 2D").turningUp().playing(b, "10D").playing(a, "5C")

        assertEquals(fifteen.pegging().offered(b), Cribbage.premoves(fifteen, b).map { it.first })
    }

    @Test
    fun whyASeatScoredIsSaidUntilTheNextCard() {
        val pegged = dealt("KC KD 9C 8C", "5C QD 10D 2D").turningUp().playing(b, "5C").playing(a, "KC").pegging()

        assertEquals(Notice("gets 2 for fifteen", a), Cribbage.notice(pegged, b))
        assertNull(Cribbage.notice(pegged.playing(b, "2D"), a))
    }

    @Test
    fun hitting31PegsTwoAndNoneForTheLastCard() {
        val hit = dealt("KC 9D 8C 7C", "QC 2D JC 10D").turningUp().playing(b, "QC").playing(a, "KC").playing(b, "2D").playing(a, "9D")

        assertEquals(Notice("gets 2 for 31", a), hit.said)
        assertEquals(b, hit.pegging().turn)
    }

    @Test
    fun theHandsAreCountedFromTheDealersLeftAndThenTheCrib() {
        var state = dealt("2C 3C 9H KD", "4D 4S 10D JH", laid = "5D 5H 6C 7S", top = "QS").turningUp()
        while (state.step == Step.PLAY) {
            val seat = seats(2).first { state.offered(it).isNotEmpty() }
            state = state.making(seat, state.offered(seat).first())
        }

        val dealer = state.pegging()
        val crib = dealer.pegging()
        val next = crib.pegging()

        assertEquals(listOf(b, a, a), listOf(state, dealer, crib).map { it.due?.seat })
        assertTrue(crib.said?.text.orEmpty().startsWith("counts the crib: "))
        assertEquals(Step.DEAL to b, next.step to next.dealer)
    }

    @Test
    fun theGameEndsAsSoonAsAnyoneReachesTheEndAndALoserUnder91IsSkunked() {
        fun won(loser: Int) = dealt("2C 3C 4C 5C", "6D 7D 8D 9D", top = "JS", scores = listOf(120, loser)).turningUp().pegging()

        assertEquals(listOf(121, 91), won(91).score)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Cribbage.outcome(won(91)))
        assertEquals(listOf(true, false), listOf(90, 91).map { "skunk" in Cribbage.notice(won(it), a)!!.text })
    }

    @Test
    fun fourPlayAsPartnersWhoShareAScore() {
        val four = dealt("2C 3C 4C 5C", "6D 7D 8D 9D", "2H 3H 4H 5H", "6S 7S 8S 9S", top = "JD").turningUp().pegging()

        assertEquals(partners.zip(listOf(2, 0)).toMap(), four.scores)
    }

    @Test
    fun theHandsAndTheCribAreToldApartOnceTheyAreCounted() {
        // a, who deals, reaches the end with the crib
        val start = dealt("2C 3C 9H KD", "4D 4S 10D JH", laid = "5D 5H 6C 7S", top = "QS", scores = listOf(108, 0))
        var state = start
        val moves = buildList {
            while (Cribbage.outcome(state) == null) {
                val (seat, move) = seats(2).firstNotNullOf { seat -> state.offered(seat).firstOrNull()?.let { seat to it } }

                add(seat to move)
                state = state.making(seat, move)
            }
        }
        val told = Cribbage.results(start, players = 2, *moves.toTypedArray())

        assertEquals(listOf(4, 5), told.line("Points in hands"))
        assertEquals(listOf(12, 0), told.line("Points in cribs"))
        assertEquals(listOf(4, 5), told.line("Best hand"))
        assertEquals(state.scores.getValue(setOf(b)) - 5, told.line("Pegged in play")?.get(1))
    }
}
