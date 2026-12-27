package com.sqftware.gamenight.games.golf

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GolfContractTest : CardGameContract<GolfState>(Golf) {
    override fun pack(players: Int, rules: Rules) = pack(rules[Golf.decks], rules[Golf.jokers])

    override val seeds = 1L..3L

    /** Nine holes among many take long, so a house rule is played with as many as each number of decks is for. */
    override fun sizes(rules: Rules) = listOf(2, 5, 8, 10, 16)

    override fun checks(playthrough: Playthrough<GolfState>) = super.checks(playthrough) + ::everySpotHoldsOneCardAndThereIsAlwaysOneToDraw

    private fun everySpotHoldsOneCardAndThereIsAlwaysOneToDraw(match: Match<GolfState>, told: String) {
        val table = match.state.table

        assertTrue(told, match.seats.flatMap { Golf.spots(it, match.state.rules) }.all { table[it].size == 1 })
        if (match.state.turn != null && match.seats.all { table[Golf.drawn(it)].isEmpty() }) {
            assertTrue(told, table[Golf.deck].isNotEmpty() && table[Golf.discard].isNotEmpty())
        }
    }
}

/** A seat's cards are written a column at a time, each lower card first, and the deck in the order it is drawn. */
class GolfTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private val ofA = "3C 4C 5C 6C 7C 8C"
    private val ofB = "3D 4D 5D 6D 7D 8D"

    /** A hole just dealt. */
    private fun dealt(a: String = ofA, b: String = ofB, discard: String = "9S", deck: String = "AS 2S 3S 4S 5S 6S 7S 8S", players: Int = 2, rules: Rules = Rules.DEFAULT) =
        with(Golf) { laidOut(players, cards("$a $b $discard $deck").reversed(), rules).dealt() }

    private fun spots(seat: Seat) = Golf.spots(seat, Rules.DEFAULT)

    /** A hole under way, where both seats have turned over their first column. */
    private fun game(a: String = ofA, b: String = ofB, deck: String = "AS 2S 3S 4S 5S 6S 7S 8S", rules: Rules = Rules.DEFAULT) =
        listOf(this.a, this.b).fold(dealt(a, b, deck = deck, rules = rules)) { state, seat -> state.turning(seat, 0).turning(seat, 1) }

    private fun GolfState.offered(seat: Seat) = Golf.legalMoves(this, seat)

    private fun GolfState.making(seat: Seat, move: Move) = Golf.making(this, seat, move)

    private fun GolfState.turning(seat: Seat, spot: Int) = spots(seat)[spot].let { making(seat, Move.Flip(it, it)) }

    private fun GolfState.drawing(seat: Seat, from: PileId) = making(seat, Move.Flip(from, Golf.drawn(seat)))

    private fun GolfState.placing(seat: Seat, to: PileId) = making(seat, Move.Play(Golf.drawn(seat), listOf(0), to))

    /** A turn that swaps the top of the deck for the card at [spot]. */
    private fun GolfState.swapping(seat: Seat, spot: Int) = drawing(seat, Golf.deck).placing(seat, spots(seat)[spot])

    /** A turn that changes nothing but the discard pile. */
    private fun GolfState.discarding(seat: Seat) = drawing(seat, Golf.deck).placing(seat, Golf.discard)

    /** A hole that is over: seat a swapped for its last four cards, and seat b let its turns go by. */
    private fun played(a: String, b: String, deck: String, rules: Rules = Rules.DEFAULT) =
        (2..5).fold(game(a, b, deck, rules)) { state, spot -> state.swapping(this.a, spot).discarding(this.b) }

    /** Seat a's six cards as [seat] sees them. */
    private fun GolfState.seen(seat: Seat): List<Card?> = Golf.view(this, seat).piles.filter { it.id in spots(a) }.map { it.pieces.single() as Card? }

    @Test
    fun eachSeatTurnsOverAnyTwoOfItsCardsAtOnceAndThenPlayBegins() {
        val dealt = dealt()

        assertEquals(spots(a).map { Move.Flip(it, it) }, dealt.offered(a))
        assertEquals(Notice("Everyone turns over two cards"), Golf.notice(dealt, b))
        assertEquals("Turn over any two cards", Golf.view(dealt, a).ask)
        assertEquals(List(6) { null }, dealt.seen(a))

        val turned = dealt.turning(b, 5).turning(a, 0).turning(a, 3)

        assertEquals(listOf(card("3C"), null, null, card("6C"), null, null), turned.seen(b))
        assertEquals(emptyList<Move>(), turned.offered(a))
        assertEquals("on one phone, every seat reads what the first is told", Golf.notice(turned, b), Golf.notice(turned, a))
        assertNull(turned.turn)

        val begun = turned.turning(b, 0)

        assertEquals(a, begun.turn)
        assertNull(Golf.notice(begun, a))
        assertEquals("", Golf.view(begun, a).ask)
    }

    @Test
    fun theSeatInTurnDrawsFromTheDeckOrTheDiscardPileForAllToSee() {
        val start = game()
        val drew = start.drawing(a, Golf.deck)

        assertEquals(listOf(Golf.deck, Golf.discard).map { Move.Flip(it, Golf.drawn(a)) }, start.offered(a))
        assertEquals(emptyList<Move>(), start.offered(b))
        assertEquals(cards("AS"), Golf.view(drew, b).piles.single { it.id == Golf.drawn(a) }.pieces)
    }

    @Test
    fun aDrawnCardIsSwappedForAnyOfTheSixWhichIsDiscarded() {
        val swapped = game().swapping(a, 4)

        assertEquals(cards("AS"), swapped.table[spots(a)[4]])
        assertEquals(Faces.UP, swapped.table.faces(spots(a)[4]))
        assertEquals(cards("9S 7C"), swapped.table[Golf.discard])
        assertEquals(b, swapped.turn)
    }

    @Test
    fun onlyACardFromTheDeckMayBeDiscardedAgain() {
        val fromDeck = game().discarding(a)
        val fromDiscard = game().drawing(a, Golf.discard)

        assertEquals(cards("9S AS"), fromDeck.table[Golf.discard])
        assertEquals(b, fromDeck.turn)
        assertEquals(spots(a).map { Move.Play(Golf.drawn(a), listOf(0), it) }, fromDiscard.offered(a))
    }

    @Test
    fun aDeckThatRunsOutIsMadeAgainOfAllTheDiscardsButTheTopOne() {
        val restocked = game(deck = "AS 2S").discarding(a).discarding(b)

        assertEquals(cards("2S"), restocked.table[Golf.discard])
        assertEquals(cards("9S AS").toSet(), restocked.table[Golf.deck].toSet())
    }

    @Test
    fun onceASeatIsOutEveryOtherHasOneMoreTurnAndAllTheCardsAreTurnedUp() {
        val out = (2..4).fold(game()) { state, spot -> state.swapping(a, spot).discarding(b) }.swapping(a, 5)

        assertEquals(Notice("is out: one more turn for everyone else", a), Golf.notice(out, b))
        assertEquals(b, out.turn)

        val over = out.discarding(b)

        assertTrue(over.isHoleOver)
        assertTrue(spots(b).all { over.table.faces(it) == Faces.UP })
        assertEquals(listOf(Golf.nextHole), over.offered(a))
        assertEquals(listOf(Golf.nextHole), over.offered(b))
    }

    @Test
    fun withMorePlayersEachOfTheOthersHasThatOneTurn() {
        val c = Seat(2)
        val start = dealt(b = "$ofB 3H 4H 5H 6H 7H 8H", players = 3, deck = "AS 2S 3S 4S 5S 6S 7S 8S 10S JS QS KS AH")
        val turned = seats(3).fold(start) { state, seat -> state.turning(seat, 0).turning(seat, 1) }.discarding(a)
        val out = (2..4).fold(turned) { state, spot -> state.swapping(b, spot).discarding(c).discarding(a) }.swapping(b, 5)

        assertEquals(c, out.turn)
        assertTrue(out.discarding(c).discarding(a).isHoleOver)
    }

    @Test
    fun cardsScoreTheirNumberButTwosFaceCardsAndPairsInAColumn() {
        // Seat a keeps an ace and a 2, and draws 10 and jack, then queen and king: 1 - 2 + 10 + 10 + 10 + 0
        val over = played(a = "AC 2C 5C 6C 7C 8C", b = "3D 3C 9D 4D 2D 2H", deck = "10S 4S JS 5S QS 6S KS 7S 8S")

        // Seat b's pairs, of 2s too, score nothing: 0 + 9 + 4 + 0
        assertEquals(mapOf(a to 29, b to 13), over.scores)
        assertEquals(listOf(Fact("Hole", "1 of 9"), Fact("Score", "29", setOf(a)), Fact("This hole", "29", setOf(a))), Golf.facts(over, a).take(3))
        assertEquals(Notice("wins the hole", b), Golf.notice(over, a))
    }

    @Test
    fun aHoleNobodyWinsAloneIsTied() {
        val over = played(a = "3C 3D 5C 6C 7C 8C", b = "4C 4D 9D 9C 10D 10C", deck = "KS 4S KH 5S KD 6S KC 7S 8S")

        assertEquals(Notice("The hole is tied"), Golf.notice(over, a))
    }

    @Test
    fun duringAHoleTheCardsFaceUpSoFarAreToldBesideTheScore() {
        fun told(state: GolfState) = Golf.facts(state, b).single { a in it.seats }.words

        val dealt = dealt(a = "2C 4C 5C 6C 7C 8C", deck = "4S 5S").copy(scores = mapOf(a to 20, b to 5))
        val turned = dealt.turning(a, 0)
        val begun = turned.turning(a, 1).turning(b, 0).turning(b, 1)

        assertEquals("Score 20 (+0)", told(dealt))
        assertEquals("Score 20 (-2)", told(turned))
        assertEquals("Score 20 (+2)", told(begun))
        assertEquals("a pair of 4s", "Score 20 (+0)", told(begun.swapping(a, 0)))
    }

    @Test
    fun theNextHoleIsDealtFaceDownAndAnotherSeatStartsIt() {
        val next = played(ofA, ofB, deck = "AS 2S 3S 4S 5S 6S 7S 8S 9H").making(b, Golf.nextHole)

        assertTrue(Fact("Hole", "2 of 9") in Golf.facts(next, a))
        assertEquals(List(6) { null }, next.seen(a))
        assertEquals(1, next.table[Golf.discard].size)
        assertEquals(b, listOf(a, b).fold(next) { state, seat -> state.turning(seat, 0).turning(seat, 1) }.turn)
    }

    @Test
    fun theLowestScoreWinsAfterTheLastHole() {
        val over = played(ofA, ofB, deck = "KS 2S KH 4S KD 6S KC 8S 9H")
        val last = over.copy(hole = 3, rules = Rules.DEFAULT.with(Golf.holesOption, 3))

        assertNull(Golf.outcome(over))
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), Golf.outcome(last))
        assertEquals(Notice("wins the game", a), Golf.notice(last, b))
        assertEquals(emptyList<Move>(), last.offered(a))
    }

    @Test
    fun fourCardsLieInTwoColumns() {
        val rules = Rules.DEFAULT.with(Golf.cardsOption, 4)
        val dealt = Golf.start(players = 2, rules, seed = 1)

        assertEquals(4, dealt.offered(a).size)
        assertEquals(Golf.spots(a, rules).map { Move.Flip(it, it) }, dealt.offered(a))
    }

    @Test
    fun twosMayCountTwoAndJokersTakeAwayFiveEvenAsAPair() {
        fun scores(rules: Rules) = played(a = "AC 2C 5C 6C 7C 8C", b = "*H *S 9D 4D 2D 3H", deck = "10S 4S JS 5S QS 6S KS 7S 8S", rules).scores

        assertEquals(mapOf(a to 29, b to -10 + 9 + 4 - 2 + 3), scores(Rules.DEFAULT))
        assertEquals(mapOf(a to 33, b to -10 + 9 + 4 + 2 + 3), scores(Rules.DEFAULT.with(Golf.twos, false)))
    }
}
