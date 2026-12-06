package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Wire
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a player does with the cards, said the same way in every card game, so one table screen can offer any game's moves
 * and a game adds no screen of its own. A game that needs a kind of move not yet here adds it here.
 *
 * A move is the player's gesture, not everything that follows from it: the rules may move more cards as a result, as War
 * lays a stake before the card it turns. A screen shows what happened from the views before and after.
 */
@Serializable
sealed interface CardMove {
    /** Turns a card from the top of [from] onto [to]. It names no card, since nobody sees the top of a face-down pile. */
    @Serializable
    @SerialName("flip")
    data class Flip(val from: PileId, val to: PileId) : CardMove

    /**
     * Plays the cards at [positions] in [from], counted from the bottom, onto [to]. A card nobody sees is played the same
     * way, since its place is all that names it. The positions rise, so that each choice of cards is one move and not
     * one for every order it could be named in.
     */
    @Serializable
    @SerialName("play")
    data class Play(val from: PileId, val positions: List<Int>, val to: PileId) : CardMove {
        init {
            require(positions.zipWithNext().all { (lower, higher) -> lower < higher }) { "$positions do not rise" }
        }
    }

    /** Takes every card of [from] into [to]. */
    @Serializable
    @SerialName("take")
    data class Take(val from: PileId, val to: PileId) : CardMove
}

/**
 * How any card game's moves and views are written to reach a guest's device. Its version is raised with a new kind of
 * [CardMove] or [PileLayout], or any other change to them that `CardWireTest` shows up.
 */
val CardWire = Wire(version = 2, CardMove.serializer(), TableView.serializer())

/** A game played with cards on a [Table]. It says where the cards lie, and what each seat sees follows from that. */
interface CardGame<S> : Game<S, CardMove, TableView> {
    fun table(state: S): Table

    /** What the table should be told about the state it is in, if anything. */
    fun notice(state: S): Notice? = null

    /** What [seat] is told: what the whole table is, unless the game has something to say to that seat alone. */
    fun notice(state: S, seat: Seat): Notice? = notice(state)

    override fun view(state: S, seat: Seat): TableView = TableView(table(state).viewFor(seat), notice(state, seat))
}
