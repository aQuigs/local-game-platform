package com.sqftware.gamenight.cards

import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.Wire
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What a player does at the table, said the same way in every game, so that one table screen can offer any game's
 * moves. It is the player's gesture: the rules may move more cards as a result, as Shithead deals a hand back up to three.
 */
@Serializable
sealed interface CardMove {
    /** Whether a seat offered this may make [move]. */
    fun covers(move: CardMove): Boolean = this == move

    /**
     * Turns a card from the top of [from] onto [to], or where the two are the same pile, turns it over where it lies. It
     * names no card, since nobody sees the top of a face-down pile. [word] is as for [Take].
     */
    @Serializable
    @SerialName("flip")
    data class Flip(val from: PileId, val to: PileId, val word: String? = null) : CardMove

    /**
     * [positions] count from the bottom, and rise, so that each choice of cards is one move and not one for every order it
     * could be named in. Where any few of many cards may be played, the choices are too many to list: one play with a [most]
     * is offered instead, and made with only the positions chosen, at most so many. [word] is as for [Take].
     */
    @Serializable
    @SerialName("play")
    data class Play(val from: PileId, val positions: List<Int>, val to: PileId, val most: Int? = null, val word: String? = null) : CardMove {
        init {
            require(positions.zipWithNext().all { (lower, higher) -> lower < higher }) { "$positions do not rise" }
        }

        override fun covers(move: CardMove): Boolean = when {
            most == null -> this == move
            else -> move is Play && copy(positions = move.positions) == move && move.positions.size in 1..most && positions.containsAll(move.positions)
        }
    }

    /** Puts the card at [position] in [from] where the one at [other] in [with] lies, and that one where it lay. */
    @Serializable
    @SerialName("swap")
    data class Swap(val from: PileId, val position: Int, val with: PileId, val other: Int) : CardMove

    /** Moves all of [from]. [word] is what a table's button for it reads where the game calls it something else, as a slap. */
    @Serializable
    @SerialName("take")
    data class Take(val from: PileId, val to: PileId, val word: String? = null) : CardMove

    /**
     * Says [word], for what no card does: a bid, the suit named trump, a pass, the call to deal the next hand. A table
     * offers each as a button that reads [word], in the order the game gives them. A touch on any of the piles [at] says it too.
     * Those that make a [bid] are too many for that: a table offers them as one, by a count and a face to choose, from the
     * first of them.
     */
    @Serializable
    @SerialName("say")
    data class Say(val word: String, val at: List<PileId> = emptyList(), val bid: Bid? = null) : CardMove

    /** Rolls the dice of [pile] but for those [kept], whose positions rise. It is offered with every one that may be, and made with any of them. */
    @Serializable
    @SerialName("roll")
    data class Roll(val pile: PileId, val kept: List<Int> = emptyList()) : CardMove {
        init {
            require(kept.zipWithNext().all { (lower, higher) -> lower < higher }) { "$kept do not rise" }
        }

        override fun covers(move: CardMove): Boolean = move is Roll && pile == move.pile && kept.containsAll(move.kept)
    }

    /** Writes [points] on the [line] of the table's [Sheet] with that label, in its seat's column. */
    @Serializable
    @SerialName("score")
    data class Score(val line: String, val points: Int) : CardMove
}

/** That at least [count] dice show [face]. */
@Serializable
data class Bid(val count: Int, val face: Int) {
    init {
        require(count > 0 && face in Die.faces) { "Nobody bids $count of $face" }
    }
}

/** Said by whoever won the cards lying in [piles], to take them: until then they lie there for all to see. */
fun collect(piles: List<PileId>) = CardMove.Say("Collect", piles)

/** The version is raised with any change that `CardWireTest` shows up. */
val CardWire = Wire(version = 12, CardMove.serializer(), TableView.serializer())

/** A game that one table screen plays, whether with cards or with dice. */
interface TableGame<S> : Game<S, CardMove, TableView> {
    /** Whether a seat ever holds what the others may not see, which one screen could not show to everyone. */
    val hasHands: Boolean

    /**
     * Whether seats act in turn, or all at once a round at a time. Where they act whenever they like, two of them at one
     * phone cannot be told apart, and no moment is one seat's alone to look at its hand.
     */
    val takesTurns: Boolean get() = true

    /** Whether one phone that everyone plays on is passed to each seat in turn, rather than lying between them. */
    val isPassedAround: Boolean get() = hasHands

    /** Whether a seat ever has more than one move to choose from. Where none has, no tap is a mistake, and a table holds none back. */
    val hasChoices: Boolean get() = true

    /** The seats that win or lose together, where any do. */
    val teams: List<Set<Seat>> get() = emptyList()

    override fun covers(offered: CardMove, move: CardMove): Boolean = offered.covers(move)
}

interface CardGame<S> : TableGame<S> {
    fun table(state: S): Table

    fun notice(state: S, seat: Seat): Notice? = null

    /** What [seat] is told that no pile shows, which is no more than it may know. */
    fun facts(state: S, seat: Seat): List<Fact> = emptyList()

    /** What is bet on each pile, which lies on it in chips for everyone to see. */
    fun stakes(state: S): Map<PileId, Int> = emptyMap()

    /** Scores that the table shows on cards, each as a [SideScore], beside the piles in the middle of it. */
    fun scoreCards(state: S): Scores = emptyMap()

    override fun view(state: S, seat: Seat): TableView {
        val partners = teams.firstOrNull { seat in it }.orEmpty() - seat
        // What a seat shares with its partners is said once, of the seat
        val facts = facts(state, seat).map { if (seat in it.seats) it.copy(seats = it.seats - partners) else it }

        return TableView(table(state).viewFor(seat, stakes(state)), notice(state, seat), facts, partners, scoreCards(state).map { (side, points) -> SideScore(side, points) }, hasChoices)
    }
}
