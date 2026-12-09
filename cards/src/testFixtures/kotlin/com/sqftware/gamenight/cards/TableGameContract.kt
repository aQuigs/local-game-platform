package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.GameContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What every game on a table must hold to on top of [GameContract], checked at every step of every random game. */
abstract class TableGameContract<S>(private val game: TableGame<S>) : GameContract<S, CardMove, TableView>(game) {
    @Test
    fun seatsSeeDifferentCardsOnlyInAGameThatHasHands() {
        val differ = playthroughs().any { it.matches.any { match -> match.seats.distinctBy { seat -> match.snapshot(seat).view.piles }.size > 1 } }

        assertEquals("${game.name} has hands", game.hasHands, differ)
    }

    @Test
    fun aGameWithNoChoicesNeverOffersASeatTwoMoves() {
        if (game.hasChoices) return

        everyMatch { match, told -> match.seats.forEach { assertTrue("$told, $it", match.snapshot(it).moves.size <= 1) } }
    }

    @Test
    fun seatsReachForOnePileAtOnceOnlyInAGameOfHandsOrWithoutTurns() {
        if (game.hasHands || !game.takesTurns) return

        everyMatch { match, told ->
            val reached = match.seats.flatMap { seat -> match.snapshot(seat).moves.filterIsInstance<CardMove.Take>().map { it.from }.distinct() }
            assertEquals(told, reached.distinct(), reached)
        }
    }

    /** A table screen draws such a pile with the one it lies on, so over any other it would not be drawn at all. */
    @Test
    fun aPileOverAnotherLiesAloneOnOneThatLiesAtTheSameSeat() = everyMatch { match, told ->
        val piles = match.snapshot(match.seats.first()).view.piles
        val over = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { pile to it.pile } }

        for ((pile, under) in over) {
            val lies = piles.any { it.id == under && it.id.seat == pile.id.seat && it.place == PilePlace.AtSeat && it.layout in setOf(PileLayout.STACK, PileLayout.ROW) }
            assertTrue("$told: ${pile.id} over $under", lies)
        }
        assertEquals(told, over.size, over.distinctBy { (_, under) -> under }.size)
    }

    /** As for a pile over another. */
    @Test
    fun aPileAroundAnotherIsARowAloneInItsDirectionFromASquaredUpPileOfTheSameOwner() = everyMatch { match, told ->
        val piles = match.snapshot(match.seats.first()).view.piles
        val around = piles.mapNotNull { pile -> (pile.place as? PilePlace.Around)?.let { pile to it } }

        for ((pile, place) in around) {
            val lies = piles.any { it.id == place.pile && it.id.seat == pile.id.seat && it.place == PilePlace.AtSeat && it.layout == PileLayout.STACK }
            assertTrue("$told: ${pile.id} around ${place.pile}", lies && pile.layout == PileLayout.ROW)
        }
        assertEquals(told, around.size, around.distinctBy { (_, place) -> place }.size)
    }

    @Test
    fun everyMoveOfferedNamesPilesAndCardsOnTheTable() = everyMatch { match, told ->
        for (seen in match.seats.map(match::snapshot)) {
            val shown = seen.view.piles.associate { it.id to it.cards }

            fun PileId.holds(positions: List<Int>) = shown[this]?.let { cards -> positions.all { it in cards.indices } } == true

            val amiss = seen.moves.filterNot { move ->
                when (move) {
                    is CardMove.Flip -> move.from in shown && move.to in shown
                    is CardMove.Play -> move.from.holds(move.positions) && move.to in shown
                    is CardMove.Take -> move.from in shown && move.to in shown
                    is CardMove.Swap -> move.from.holds(listOf(move.position)) && move.with.holds(listOf(move.other))
                    is CardMove.Say -> true
                    is CardMove.Roll -> move.pile.holds(move.kept)
                    is CardMove.Score -> seen.view.sheet?.lines.orEmpty().any { it.label == move.line }
                }
            }
            assertEquals(told, emptyList<CardMove>(), amiss)
        }
    }
}
