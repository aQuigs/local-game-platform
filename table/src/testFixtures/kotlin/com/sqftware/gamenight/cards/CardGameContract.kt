package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.tables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

abstract class CardGameContract<S>(private val game: CardGame<S>) : DeckGameContract<S, Card>(game) {
    override fun pack(players: Int, rules: Rules): List<Card> = standardDeck()

    override fun checks(playthrough: Playthrough<S>) = super.checks(playthrough) + if (game.category == GameCategory.GAMBLING) listOf(cardsAreDealtOneAtATime()) else emptyList()

    /** As a dealer does, for everyone to see each land: no step adds more than one to what lies side by side. */
    private fun cardsAreDealtOneAtATime(): MatchCheck<S> {
        var before: Map<PileId, Int>? = null

        return { match, told ->
            val now = game.table(match.state).viewFor(Seat(0)).filter { it.layout != PileLayout.STACK }.associate { it.id to it.pieces.size }
            val dealt = before?.let { last -> now.entries.sumOf { (pile, size) -> (size - (last[pile] ?: 0)).coerceAtLeast(0) } } ?: 0

            assertTrue("$told: $dealt cards dealt at once", dealt <= 1)
            before = now
        }
    }
}

/** What every card game must hold to on top of [GameContract], checked at every step of every random game. */
abstract class DeckGameContract<S, C : Piece>(private val game: DeckGame<S, C>) : GameContract<S>(game) {
    /** The cards the game is played with. A game that uses two decks, or strips one down, says so here. */
    protected abstract fun pack(players: Int, rules: Rules): List<C>

    /** The cards a game has added to its [pack] by [state], as a deck shuffled in where none is left to draw. */
    protected open fun added(state: S): List<C> = emptyList()

    /** A [pile] as it lies on the table, where a view lays it elsewhere. */
    protected open fun asOnTable(pile: PileView): PileView = pile

    /** Whether nobody is shown [pile] by [state], cards or not, as a deck that is put out before anyone may draw from it. */
    protected open fun isOutOfSight(state: S, pile: PileId): Boolean = false

    override fun checks(playthrough: Playthrough<S>) =
        super.checks(playthrough) + theTableAlwaysHoldsExactly(pack(playthrough.players, playthrough.rules)) + ::aViewShowsEveryPileWithCardsAndOnlyTheFacesItsPileAllows

    fun theTableAlwaysHoldsExactly(pack: List<C>): MatchCheck<S> = { match, told ->
        assertEquals(told, (pack + added(match.state)).groupingBy { it }.eachCount(), game.table(match.state).cards.groupingBy { it }.eachCount())
    }

    @Test
    fun everyCardIsPictured() {
        val cards = playthroughs().flatMap { pack(it.players, it.rules) }.filterIsInstance<ColorCard>().distinct().toList()
        val drawn = if (cards.isEmpty()) emptyList() else cards + null

        assertEquals(emptyList<ColorCard?>(), drawn.filterNot { game.playedWith.pictures(it) })
    }

    protected fun Deck.pictures(card: ColorCard?) = "\"${signOf(card)}\"" in CardPictures.decks[this].orEmpty()

    @Test
    fun anotherSeedDealsOtherCards() {
        for (players in game.tables) {
            val deals = (1L..2L).map { game.table(Match.start(game, players, Rules.DEFAULT, it).state) }

            assertTrue("${game.name}, $players players: every seed dealt the same cards", deals.distinct().size > 1)
        }
    }

    /**
     * Holds a game that builds its own view to what its piles' faces allow. Which piles a game deals face down is the
     * game's own rule, and its own tests say what each seat should see.
     */
    fun aViewShowsEveryPileWithCardsAndOnlyTheFacesItsPileAllows(match: Match<S>, told: String) {
        for (seat in match.seats) {
            val lying = game.table(match.state).viewFor(seat, game.stakes(match.state))
            // What is not of its deck, as a board or cards of another, is for its view to say
            val shown = match.snapshot(seat).view.piles.filter { pile -> pile.deck == null && lying.any { it.kind == pile.kind } }.map(::asOnTable).map { pile -> pile.copy(pieces = pile.pieces.map(::unmarked), tally = "", tellsSize = false, faded = emptySet(), glow = emptyMap(), paid = 0, sources = emptyList(), tags = emptyMap()) }
            val due = lying.filter { pile -> pile.pieces.isNotEmpty() && !isOutOfSight(match.state, pile.id) || shown.any { it.id == pile.id } }

            assertEquals("$told, $seat", due, shown)
        }
    }
}
