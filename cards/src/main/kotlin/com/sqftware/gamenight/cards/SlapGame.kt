package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.RuleOption
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.inTurnAfter

/** The cards of a [SlapGame], and what its seats do with them. */
data class SlapTable(
    val table: Table,
    val contenders: Contenders,
    /** Who turns the next card, or null while the pile waits to be slapped or taken. A seat has cards whenever it is its turn. */
    val turn: Seat?,
    val notice: Notice? = null,
    /** How many cards a wrong slap costs. */
    val penalty: Int = 1,
) {
    val pile: List<Card> get() = table[SlapGame.pile]

    /** The seats with no cards, which may still slap. */
    val cardless: Set<Seat> get() = contenders.stillIn.filterNotTo(mutableSetOf(), ::hasCards)

    fun hasCards(seat: Seat) = table[SlapGame.deck(seat)].isNotEmpty()

    /** Turns a card of [seat]'s onto the pile. The next seat with cards is then in turn, which is [seat] again if no other has any. */
    fun flipped(seat: Seat): SlapTable = copy(table = table.moveTop(SlapGame.deck(seat), 1, SlapGame.pile), notice = null).passedFrom(seat)

    /** [seat] puts the pile under its deck and is in turn. */
    fun taken(seat: Seat, said: String) =
        copy(table = table.moveAllUnder(SlapGame.pile, SlapGame.deck(seat)), turn = seat, notice = Notice(said, seat))

    /**
     * [seat] slapped what it should not have, and its top cards go under the pile. One with no card to lose is out, or it
     * could slap at everything.
     */
    fun slappedWrong(seat: Seat): SlapTable {
        if (!hasCards(seat)) {
            return dropping(setOf(seat)).copy(notice = Notice("slaps wrong with no cards and is out", seat))
        }

        val deck = SlapGame.deck(seat)
        val lost = table[deck].indices.reversed().take(penalty)
        val said = if (lost.size == 1) "a card" else "${lost.size} cards"
        val paid = copy(table = table.moveUnder(deck, lost, SlapGame.pile), notice = Notice("slaps wrong and loses $said", seat))

        return if (seat == turn && !paid.hasCards(seat)) paid.passedFrom(seat) else paid
    }

    fun dropping(seats: Set<Seat>) = copy(contenders = contenders.without(seats))

    private fun passedFrom(seat: Seat) = copy(turn = contenders.stillIn.inTurnAfter(seat).firstOrNull(::hasCards))
}

/**
 * A game in which seats turn cards in turn from decks they may not look at onto one pile, which any seat may slap at any
 * moment: the first slap to arrive counts. A slap is [CardMove.Take], and is always offered, so that a seat's moves stay
 * the same, and its slap good, whatever the others do. What makes a slap right is each game's own.
 */
abstract class SlapGame<S> : CardGame<S> {
    final override val hasHands = false
    final override val takesTurns = false

    /** The house rule on what a wrong slap costs, for the game whose keys start with [game]. */
    protected fun penaltyOption(game: String) = RuleOption.Pick("$game.penalty", "Cards a wrong slap costs", choices = listOf(1, 2, 3), default = 1)

    protected fun howPenaltyIsPaid(cards: Int) = "your top ${if (cards == 1) "card goes" else "$cards cards go"} to the bottom of the pile."

    protected abstract fun slaps(state: S): SlapTable

    override fun table(state: S): Table = slaps(state).table

    override fun notice(state: S, seat: Seat): Notice? = outcome(state)?.lastWord() ?: slaps(state).notice

    override fun outcome(state: S): Outcome? = slaps(state).contenders.outcome

    override fun legalMoves(state: S, seat: Seat): List<CardMove> = when {
        outcome(state) != null || seat !in slaps(state).contenders.stillIn -> emptyList()
        else -> listOfNotNull(CardMove.Flip(deck(seat), pile).takeIf { seat == slaps(state).turn }, CardMove.Take(pile, deck(seat), "Slap"))
    }

    /** A slap is at the card on top, which a card lost to a wrong slap goes under. */
    override fun prompt(state: S, move: CardMove): Any? = if (move is CardMove.Take) slaps(state).pile.lastOrNull() else null

    final override fun isContested(state: S) = slaps(state).pile.isNotEmpty() && isSlappable(state)

    /** Whose move it is, apart from slaps: nobody's in particular while the pile is only there to be slapped. */
    protected open fun inTurn(state: S): Seat? = slaps(state).turn

    override fun waitingOn(state: S, able: Set<Seat>): Set<Seat> = able.filterTo(mutableSetOf()) { it == inTurn(state) }.ifEmpty { able }

    override fun play(state: S, seat: Seat, move: CardMove): S = when (move) {
        is CardMove.Flip -> flipped(state, seat)
        // Nothing lies there for a moment after a right slap, so the slaps it beat cost nothing
        is CardMove.Take -> if (slaps(state).pile.isEmpty()) state else slapped(state, seat)
        is CardMove.Play, is CardMove.Say, is CardMove.Swap -> throw IllegalArgumentException("$name has no $move")
    }

    /** Whether a slap is right. The pile has cards in it. */
    protected abstract fun isSlappable(state: S): Boolean

    protected abstract fun flipped(state: S, seat: Seat): S

    /** The pile has cards in it. */
    protected abstract fun slapped(state: S, seat: Seat): S

    companion object {
        val pile = PileId("pile")

        fun deck(seat: Seat) = PileId("deck", seat)

        /** A table laid with decks as given, bottom card first, and the first seat to turn a card. */
        fun deal(decks: List<List<Card>>, pile: List<Card> = emptyList(), penalty: Int = 1): SlapTable {
            val contenders = Contenders(decks.size)
            val piles = contenders.seats.associate { deck(it) to Pile(decks[it.index], Faces.DOWN, "Deck") } +
                (SlapGame.pile to Pile(pile, Faces.UP, "Pile", PileLayout.HEAP))

            return SlapTable(Table(piles), contenders, turn = contenders.seats.first(), penalty = penalty)
        }
    }
}
