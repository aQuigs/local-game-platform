package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** What the seat whose turn it is does, or what goes on by itself in its turn. */
@Serializable
sealed interface Phase {
    /** It is to roll. */
    @Serializable
    data object Roll : Phase

    /** The die is on its way, for a [mouse]: its own, or that of a rival it paid to move. */
    @Serializable
    data class Rolling(val mouse: Seat) : Phase

    /** A [mouse] goes a space at a time [from] where it was, with so many [left]. */
    @Serializable
    data class Walking(val mouse: Seat, val left: Int, val from: Int) : Phase

    /** Its mouse goes straight [from] where it landed [to] another space, and does nothing there. */
    @Serializable
    data class Sent(val from: Int, val to: Int) : Phase

    /** It has so many parts to add to the trap, and then takes so much [cheese] for all of them. */
    @Serializable
    data class Building(val parts: Int, val cheese: Int = parts) : Phase

    /** The first of so many parts is on, and still looked at. */
    @Serializable
    data class Placed(val parts: Int, val cheese: Int) : Phase

    /** It takes so many cheeses from one of those [rivals], who have the same. */
    @Serializable
    data class Robbing(val rivals: Set<Seat>, val pieces: Int) : Phase

    /** It is on Turn Crank with the trap complete, and may have a rival in mind whose mouse to [move]. */
    @Serializable
    data class Cranking(val move: Seat? = null) : Phase

    /** The trap goes off, which nobody is told the end of before they see it. */
    @Serializable
    data class Launched(val reaction: ChainReaction, val catches: Boolean) : Phase

    /** The cage is down over the mice under it, for it to pick up, as the [reaction] left it. */
    @Serializable
    data class Caught(val reaction: ChainReaction) : Phase
}

@Serializable
data class MouseTrapState(
    /** Feeds the next roll, and moves on with it. */
    val seed: Long,
    val turn: Seat,
    val contenders: Contenders,
    /** The space that each mouse is on. */
    val spaces: List<Int>,
    /** How many cheeses each player has. The rest are in the pile. */
    val cheese: List<Int>,
    val trap: Contraption = Contraption(),
    val phase: Phase = Phase.Roll,
    val face: Int = 1,
    val rolls: Int = 0,
    val said: Notice,
) {
    internal val rivals: Set<Seat> get() = contenders.stillIn - turn
    internal val pile: Int get() = CHEESES - cheese.sum()

    /** The rivals whose mice are under the cage. */
    internal val underCage: Set<Seat> get() = rivals.filterTo(mutableSetOf()) { spaces[it.index] == WHEEL }

    /** Whose mice cheese can move. */
    internal val movable: List<Seat> get() = if (cheese[turn.index] == 0) emptyList() else rivals.filter { spaces[it.index] != SAFE && spaces[it.index] != WHEEL }

    internal val space: Space get() = TRACK[spaces[turn.index]]
}

/** The cheeses in the box. */
internal const val CHEESES = 52
