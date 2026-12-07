package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.GameContract
import com.sqftware.gamenight.platform.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What every card game must hold to on top of [GameContract], checked at every step of every random game. */
abstract class CardGameContract<S>(private val game: CardGame<S>) : GameContract<S, CardMove, TableView>(game) {
    /** The cards the game is played with. A game that uses two packs, or strips one down, says so here. */
    protected open val pack: List<Card> = standardDeck()

    @Test
    fun theTableAlwaysHoldsExactlyThePack() {
        val whole = pack.sortedBy { it.toString() }

        for (playthrough in playthroughs()) {
            for (match in playthrough.matches) {
                val now = game.table(match.state).cards.sortedBy { it.toString() }
                assertEquals("${playthrough.description}, version ${match.version}", whole, now)
            }
        }
    }

    @Test
    fun anotherSeedDealsOtherCards() {
        for (players in game.players) {
            val deals = seeds.map { game.table(game.start(players, Rules.DEFAULT, it)) }

            assertTrue("${game.name}, $players players: every seed dealt the same cards", deals.distinct().size > 1)
        }
    }

    /**
     * Holds a game that builds its own view to what its piles' faces allow. Which piles a game deals face down is the
     * game's own rule, and its own tests say what each seat should see.
     */
    @Test
    fun aViewShowsEveryPileAndOnlyTheFacesItsPileAllows() {
        for (playthrough in playthroughs()) {
            for (match in playthrough.matches) {
                val table = game.table(match.state)

                for (seat in match.seats) {
                    val expected = table.viewFor(seat)
                    assertEquals("${playthrough.description}, version ${match.version}, $seat", expected, match.snapshot(seat).view.piles)
                }
            }
        }
    }

    @Test
    fun seatsSeeDifferentCardsOnlyInAGameThatHasHands() {
        val differ = playthroughs().any { it.matches.any { match -> match.seats.distinctBy { seat -> match.snapshot(seat).view.piles }.size > 1 } }

        assertEquals("${game.name} has hands", game.hasHands, differ)
    }

    /** A table screen draws such a pile with the one it lies on, so over any other it would not be drawn at all. */
    @Test
    fun aPileOverAnotherLiesAloneOnOneThatLiesAtTheSameSeat() {
        for (playthrough in playthroughs()) {
            for (match in playthrough.matches) {
                val told = "${playthrough.description}, version ${match.version}"
                val piles = match.snapshot(match.seats.first()).view.piles
                val over = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { pile to it.pile } }

                for ((pile, under) in over) {
                    val lies = piles.any { it.id == under && it.id.seat == pile.id.seat && it.place == PilePlace.AtSeat && it.layout in setOf(PileLayout.STACK, PileLayout.ROW) }
                    assertTrue("$told: ${pile.id} over $under", lies)
                }
                assertEquals(told, over.size, over.distinctBy { (_, under) -> under }.size)
            }
        }
    }

    @Test
    fun everyMoveOfferedNamesPilesAndCardsOnTheTable() {
        for (playthrough in playthroughs()) {
            for (match in playthrough.matches) {
                val table = game.table(match.state)

                for (move in match.seats.flatMap { match.snapshot(it).moves }) {
                    val told = "${playthrough.description}, version ${match.version}: $move"
                    val piles = when (move) {
                        is CardMove.Flip -> listOf(move.from, move.to)
                        is CardMove.Play -> listOf(move.from, move.to)
                        is CardMove.Take -> listOf(move.from, move.to)
                    }

                    assertTrue(told, table.ids.containsAll(piles))
                    if (move is CardMove.Play) {
                        assertTrue(told, move.positions.all { it in table[move.from].indices })
                    }
                }
            }
        }
    }
}
