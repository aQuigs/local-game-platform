package com.sqftware.gamenight.games.open

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenPlayContractTest : CardGameContract<OpenState>(OpenPlay) {
    override fun pack(players: Int, rules: Rules) = pack(rules[OpenPlay.decks], rules[OpenPlay.jokers])

    @Test
    fun everySeatMayActUntilTheGameIsEnded() = everyMatch { match, told ->
        assertEquals(told, if (match.state.ended) emptySet() else match.seats.toSet(), match.toAct)
    }
}

/** The top of the deck is the last card written. */
class OpenPlayTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val dealt = OpenPlay.deal(listOf("7H KS", "2C", "").map(::cards), cards("3D 4D 5D 6D"))

    private fun OpenState.saying(seat: Seat, word: String) = OpenPlay.making(this, seat, Move.Say(word))

    private fun OpenState.moving(seat: Seat, text: String, from: PileId, to: PileId) = OpenPlay.making(this, seat, Move.Play(from, listOf(table[from].indexOf(card(text))), to))

    /** [text] lies in [pile], and [told] is what everyone was told of how it got there. */
    private fun OpenState.assertPile(text: String, pile: PileId, told: String, by: Seat = a) {
        assertEquals(cards(text), table[pile])
        assertEquals(List(3) { Notice(told, by) }, seats(3).map { OpenPlay.notice(this, it) })
    }

    @Test
    fun theWholePackStartsShuffledInTheDeck() {
        val start = OpenPlay.start(players = 3, Rules.DEFAULT, seed = 1)

        assertEquals(standardDeck().toSet(), start.table[OpenPlay.deck].toSet())
        assertNotEquals(standardDeck(), start.table[OpenPlay.deck])
    }

    @Test
    fun aSeatDrawsFromTheDeckOrTurnsItsTopCardOntoTheTable() {
        OpenPlay.making(dealt, b, Move.Flip(OpenPlay.deck, OpenPlay.hand(b))).assertPile("2C 6D", OpenPlay.hand(b), "draws a card", b)
        dealt.saying(a, "Turn a card").assertPile("6D", OpenPlay.middle, "turns 6♦")
    }

    @Test
    fun aCardGoesFromAHandToAnyPileOfTheTableOrTheSeatOrToAnotherHand() {
        fun to(pile: PileId) = dealt.moving(a, "7H", OpenPlay.hand(a), pile)

        to(OpenPlay.middle).assertPile("7H", OpenPlay.middle, "plays 7♥")
        to(OpenPlay.laid(a)).assertPile("7H", OpenPlay.laid(a), "lays 7♥")
        to(OpenPlay.kept(a)).assertPile("7H", OpenPlay.kept(a), "keeps a card")
        to(OpenPlay.deck).assertPile("3D 4D 5D 6D 7H", OpenPlay.deck, "puts a card on the deck")
        to(OpenPlay.hand(b)).assertPile("2C 7H", OpenPlay.hand(b), "gives a card away")
    }

    @Test
    fun aCardOnTheTableIsAnyonesToPickUpAndOneLaidOnlyItsOwners() {
        val shown = dealt.moving(a, "7H", OpenPlay.hand(a), OpenPlay.middle).moving(a, "KS", OpenPlay.hand(a), OpenPlay.laid(a))

        shown.moving(b, "7H", OpenPlay.middle, OpenPlay.hand(b)).assertPile("2C 7H", OpenPlay.hand(b), "picks up 7♥", b)
        shown.moving(a, "KS", OpenPlay.laid(a), OpenPlay.hand(a)).assertPile("KS", OpenPlay.hand(a), "picks up K♠")
        assertEquals(emptyList<Move>(), OpenPlay.legalMoves(shown, b).filter { it is Move.Play && it.from == OpenPlay.laid(a) })
    }

    @Test
    fun theWholeTableIsTakenToAHandOrKept() {
        val shown = dealt.saying(a, "Turn a card").saying(a, "Turn a card")

        OpenPlay.making(shown, c, Move.Take(OpenPlay.middle, OpenPlay.hand(c))).assertPile("6D 5D", OpenPlay.hand(c), "takes the table", c)
        shown.saying(c, "Keep table").assertPile("6D 5D", OpenPlay.kept(c), "keeps the table", c)
    }

    @Test
    fun cardsAreDealtInTurnFromTheSeatAfterTheDealerAsFarAsTheDeckGoes() {
        dealt.saying(a, "Deal 1 each").assertPile("2C 6D", OpenPlay.hand(b), "deals 1 each")

        val short = dealt.saying(a, "Deal 5 each")

        assertEquals(listOf("7H KS 4D", "2C 6D 3D", "5D").map(::cards), seats(3).map { short.table[OpenPlay.hand(it)] })
        assertEquals(setOf("Gather and shuffle", "End game"), OpenPlay.legalMoves(short, c).filterIsInstance<Move.Say>().map { it.word }.toSet())
        assertEquals(List(3) { 7 }, OpenPlay.start(3, Rules.DEFAULT, seed = 1).saying(a, "Deal 7 each").let { seven -> seats(3).map { seven.table[OpenPlay.hand(it)].size } })
    }

    @Test
    fun gatheringShufflesEveryCardBackIntoTheDeckAnotherWayEachTime() {
        val once = OpenPlay.start(3, Rules.DEFAULT, seed = 1).saying(a, "Deal 7 each").saying(b, "Turn a card").saying(c, "Gather and shuffle")
        val again = once.saying(c, "Gather and shuffle")

        assertEquals(listOf(52, 52), listOf(once, again).map { it.table[OpenPlay.deck].size })
        assertNotEquals(once.table[OpenPlay.deck], again.table[OpenPlay.deck])
    }

    @Test
    fun anyoneMayEndTheGameWhichNobodyWins() {
        val asked = dealt.saying(b, "End game")
        assertNull("it may have been a slip", OpenPlay.outcome(asked))
        assertEquals("the others play on", OpenPlay.legalMoves(dealt, a), OpenPlay.legalMoves(asked, a))
        assertEquals(dealt, asked.saying(b, "Keep playing"))

        val over = asked.saying(c, "End game").saying(b, "Yes, end it")
        assertEquals(outcomeOf(listOf(setOf(a, b, c))), OpenPlay.outcome(over))
        assertEquals("nobody is still asked", setOf(Notice("ends the game", b)), listOf(a, b, c).map { OpenPlay.view(over, it).notice }.toSet())
    }

    @Test
    fun aHandIsSeenByItsOwnerAloneAndACardKeptByNobody() {
        val state = dealt.moving(a, "7H", OpenPlay.hand(a), OpenPlay.kept(a))
        fun seen(by: Seat, pile: PileId) = OpenPlay.view(state, by).piles.single { it.id == pile }.pieces

        assertEquals(listOf(cards("KS"), listOf(null)), listOf(a, b).map { seen(it, OpenPlay.hand(a)) })
        assertEquals(listOf(listOf(null), listOf(null)), listOf(a, b).map { seen(it, OpenPlay.kept(a)) })
    }
}
