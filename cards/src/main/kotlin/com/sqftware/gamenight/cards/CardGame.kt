package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat

/**
 * What a player does with the cards, said the same way in every card game, so one table screen can offer any game's moves
 * and a game adds no screen of its own. A game that needs a kind of move not yet here adds it here.
 *
 * A move is the player's gesture, not everything that follows from it: the rules may move more cards as a result, as War
 * lays a stake before the card it turns. A screen shows what happened from the views before and after.
 */
sealed interface CardMove {
    /** Turns a card from the top of [from] onto [to]. It names no card, since nobody sees the top of a face-down pile. */
    data class Flip(val from: PileId, val to: PileId) : CardMove
}

/** A game played with cards on a [Table]. It says where the cards lie, and what each seat sees follows from that. */
interface CardGame<S> : Game<S, CardMove, TableView> {
    fun table(state: S): Table

    /** What the table should be told about the state it is in, if anything. */
    fun notice(state: S): Notice? = null

    override fun view(state: S, seat: Seat): TableView = TableView(table(state).viewFor(seat), notice(state))
}
