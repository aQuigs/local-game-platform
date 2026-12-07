package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Wire
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a player does with the cards, said the same way in every card game, so that one table screen can offer any game's
 * moves. It is the player's gesture: the rules may move more cards as a result, as War lays a stake before the card it turns.
 */
@Serializable
sealed interface CardMove {
    /** Turns a card from the top of [from] onto [to]. It names no card, since nobody sees the top of a face-down pile. */
    @Serializable
    @SerialName("flip")
    data class Flip(val from: PileId, val to: PileId) : CardMove

    /** [positions] count from the bottom, and rise, so that each choice of cards is one move and not one for every order it could be named in. */
    @Serializable
    @SerialName("play")
    data class Play(val from: PileId, val positions: List<Int>, val to: PileId) : CardMove {
        init {
            require(positions.zipWithNext().all { (lower, higher) -> lower < higher }) { "$positions do not rise" }
        }
    }

    @Serializable
    @SerialName("take")
    data class Take(val from: PileId, val to: PileId) : CardMove
}

/** The version is raised with any change that `CardWireTest` shows up. */
val CardWire = Wire(version = 2, CardMove.serializer(), TableView.serializer())

interface CardGame<S> : Game<S, CardMove, TableView> {
    /** Whether a seat ever holds cards the others may not see, which one screen could not show to everyone. */
    val hasHands: Boolean

    fun table(state: S): Table

    fun notice(state: S, seat: Seat): Notice? = null

    override fun view(state: S, seat: Seat): TableView = TableView(table(state).viewFor(seat), notice(state, seat))
}
