package com.sqftware.gamenight.games.concentration

import com.sqftware.gamenight.cards.CardGameContract
import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.games.concentration.Concentration.spot
import com.sqftware.gamenight.games.concentration.Concentration.taken
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.settled
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConcentrationContractTest : CardGameContract<ConcentrationState>(Concentration) {
    override fun pack(players: Int, rules: Rules) = pack(jokers = rules[Concentration.jokers])
}

/** Cards are laid out from the far left of the top row, the first written first. */
class ConcentrationTest {
    private val ann = Seat(0)
    private val bob = Seat(1)

    private fun laid(text: String, players: Int = 2, rules: Rules = Rules.DEFAULT) = Concentration.laidOut(cards(text), players, rules)

    private fun flip(at: Int) = Move.Flip(spot(at), spot(at))

    private fun ConcentrationState.turning(vararg at: Int) = at.fold(this) { state, each -> Concentration.play(state, state.turn, flip(each)) }

    private fun ConcentrationState.taking(at: Int) = Concentration.play(this, turn, Move.Take(spot(at), taken))

    private val ConcentrationState.told get() = Concentration.notice(this, ann)?.run { text to seat }

    private fun ConcentrationState.seen(seat: Seat) = Concentration.view(this, seat).piles.filter { it.place is PilePlace.Cell }.map { it.pieces.singleOrNull() }

    @Test
    fun thePackLiesFaceDownInRowsOfEightWithTheShortLastOneInTheMiddle() {
        val cells = Concentration.view(Concentration.start(2, Rules.DEFAULT, seed = 1), ann).piles.mapNotNull { it.place as? PilePlace.Cell }

        assertEquals(52, cells.size)
        assertEquals(List(6) { 8 } + 4, cells.groupBy { it.row }.values.map { it.size })
        assertEquals(listOf(2, 3, 4, 5), cells.filter { it.row == 6 }.map { it.column })
        assertEquals(List(52) { null }, Concentration.start(2, Rules.DEFAULT, seed = 1).seen(bob))
    }

    @Test
    fun aPairStaysUpForAllToSeeUntilItsFinderTakesItAsideAndGoesAgain() {
        val found = laid("7H 7S KD 2C").turning(0, 1)

        assertEquals("finds a pair of 7s" to ann, found.told)
        assertEquals(cards("7H 7S") + null + null, found.seen(bob))
        assertEquals(listOf(0, 1).map { Move.Take(spot(it), taken) }, Concentration.legalMoves(found, ann))
        assertEquals(emptyList<Move>(), Concentration.legalMoves(found, bob))
        assertEquals("Take the pair", Concentration.view(found, ann).ask)
        assertFalse("can be taken at once", Concentration.view(found, ann).holdsTaps)

        val took = found.taking(1)

        assertEquals(cards("7H 7S"), took.table[taken])
        assertEquals(listOf(Fact("Pairs", "1", setOf(ann)), Fact("Pairs", "0", setOf(bob))), Concentration.facts(took, bob))
        assertEquals(listOf(2, 3).map(::flip), Concentration.legalMoves(took, ann))
    }

    @Test
    fun aMissIsLeftUpForAGoodLookThenTurnedBackWhereItLayAndTheTurnPasses() {
        val missed = laid("7H 7S KD 2C").turning(0, 2)

        assertEquals("misses" to ann, missed.told)
        assertEquals(listOf(card("7H"), null, card("KD"), null), missed.seen(bob))
        assertEquals(2.5.seconds, Concentration.pause(missed))
        assertNotNull(Concentration.onward(missed))
        assertEquals("", Concentration.view(missed, ann).ask)

        val back = Concentration.settled(missed)

        assertEquals(List(4) { null }, back.seen(ann))
        assertEquals(cards("7H 7S KD 2C"), (0..3).map { back.table[spot(it)].single() })
        assertEquals(bob, back.turn)
        assertEquals(List(4) { flip(it) }, Concentration.legalMoves(back, bob))
        assertTrue("a card to turn up is held back a moment", Concentration.view(back, bob).holdsTaps)
    }

    @Test
    fun underSameColorOnlyTwoOfOneColorArePairs() {
        val rules = Rules.DEFAULT.with(Concentration.sameColor, true)

        assertTrue(laid("7H 7S 7D 7C").turning(0, 1).isPair)
        assertTrue(laid("7H 7S 7D 7C", rules = rules).turning(0, 1).isMiss)
        assertTrue(laid("7H 7S 7D 7C", rules = rules).turning(0, 2).isPair)
    }

    @Test
    fun theTwoJokersAreAPairEvenUnderSameColor() {
        val found = laid("*H *S", rules = Rules.DEFAULT.with(Concentration.jokers, true).with(Concentration.sameColor, true)).turning(0, 1)

        assertTrue(found.isPair)
        assertEquals("finds a pair of jokers" to ann, found.told)
    }

    @Test
    fun withoutGoAgainATakenPairEndsTheTurn() {
        val took = laid("7H 7S KD KC", rules = Rules.DEFAULT.with(Concentration.goAgain, false)).turning(0, 1).taking(0)

        assertEquals(bob, took.turn)
        assertEquals(listOf(1, 0), took.pairs)
    }

    @Test
    fun theLastPairEndsItAndTheMostPairsWinWithATieShared() {
        val swept = laid("7H 7S KD KC").turning(0, 1).taking(0).turning(2, 3).taking(3)

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Concentration.outcome(swept))
        assertEquals("wins the game" to ann, swept.told)

        val shared = laid("7H 7S KD KC", rules = Rules.DEFAULT.with(Concentration.goAgain, false)).turning(0, 1).taking(0).turning(2, 3).taking(2)

        assertEquals(outcomeOf(listOf(setOf(ann, bob))), Concentration.outcome(shared))
        assertEquals("It's a tie for first place" to null, shared.told)
    }

    @Test
    fun aPlayerAloneCountsTheirMissesAsEachIsSeen() {
        val seen = laid("7H KD 7S KC", players = 1).turning(0, 1)

        assertEquals(listOf(Fact("Misses", "1", setOf(ann))), Concentration.facts(seen, ann))

        val missed = Concentration.settled(seen)

        assertEquals(ann, missed.turn)
        assertEquals(1, missed.misses)

        val done = missed.turning(0, 2).taking(0).turning(1, 3).taking(1)

        assertEquals(outcomeOf(listOf(setOf(ann))), Concentration.outcome(done))
        assertEquals("You end with 1 miss" to null, done.told)
    }

    @Test
    fun theStatsCountMissesPairsFoundInARowAndThoseFoundFromMemory() {
        // Ann misses, and Bob finds the 7 and the king she turned up, then the 2s by luck
        val moves = listOf(ann to flip(0), ann to flip(1), bob to flip(2), bob to flip(0), bob to Move.Take(spot(0), taken)) +
            listOf(bob to flip(3), bob to flip(1), bob to Move.Take(spot(1), taken), bob to flip(4), bob to flip(5), bob to Move.Take(spot(4), taken))
        val results = Concentration.results(laid("7H KD 7S KC 2H 2S"), 2, *moves.toTypedArray())

        assertEquals(listOf(1, 0), results.line("Misses"))
        assertEquals(listOf(0, 3), results.line("Most pairs in a row"))
        assertEquals(listOf(0, 2), results.line("Pairs from memory"))
    }
}
