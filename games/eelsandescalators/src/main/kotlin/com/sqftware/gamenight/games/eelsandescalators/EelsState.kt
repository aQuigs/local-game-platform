package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.around
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** What either die shows. No film shows the last of its six sides, and a second 3 fits what players roll best. */
enum class Face(val number: Int = 0) { EEL, ESCALATOR, ONE(1), TWO(2), THREE(3), ANOTHER_THREE(3) }

@Serializable
data class Throw(val green: Face, val orange: Face) {
    /** What both show, if it is the same, or else what one of them does beside a number. */
    private val rides get() = listOf(green, orange).filter { it.number == 0 }

    val hasNumber: Boolean get() = rides.size < 2
    val isMixed: Boolean get() = !hasNumber && green != orange
    val isTwin: Boolean get() = !hasNumber && green == orange

    /** Whether the one picture among them is of an eel, or null where it is none. */
    val towardEel: Boolean? get() = rides.singleOrNull()?.let { it == Face.EEL }
    val total: Int get() = green.number + orange.number

    companion object {
        val TWO_EELS = Throw(Face.EEL, Face.EEL)
        val TWO_ESCALATORS = Throw(Face.ESCALATOR, Face.ESCALATOR)
    }
}

@Serializable
data class Player(
    val space: Int = START,
    val hand: List<Copy> = emptyList(),
    /** Null while the board is laid out, and where no cards are played with. */
    val sailor: Sailor? = null,
    val hasUsed: Boolean = false,
    /** Whether their next card comes with one of each other pack. */
    val drawsEach: Boolean = false,
    val isOut: Boolean = false,
    /** How many turns they have yet to lose, and how many to take right after this one. */
    val misses: Int = 0,
    val again: Int = 0,
    /** What their next number is more or less. */
    val extra: Int = 0,
    /** How many escalators they have ridden in a row, and whether any since their last turn. */
    val climbs: Int = 0,
    val hasClimbed: Boolean = false,
)

/** How far a turn has come: yet to roll, to move by what was rolled, or moved. */
enum class Phase { BEFORE, ROLLED, AFTER }

@Serializable
data class Turn(
    val seat: Seat,
    val phase: Phase = Phase.BEFORE,
    val hasPlayed: Boolean = false,
    /** Whom they have gone past by what they rolled. */
    val passed: Set<Seat> = emptySet(),
    /** What they have rolled to choose from, the last of it as the dice lie. */
    val throws: List<Throw> = emptyList(),
)

/** A card that [by] played in the turn of [during], and that lies before them until it has done what it does, of a [ride] where it is of one. */
@Serializable
data class InForce(val copy: Copy, val by: Seat, val during: Seat, val ride: Ride? = null)

/** Whose pawn has just been moved, and the spaces that it came by. */
@Serializable
data class Gone(val seat: Seat, val by: List<Int> = emptyList())

@Serializable
data class EelsState(
    val rules: Rules,
    /** Feeds the next roll and shuffle. */
    val seed: Long,
    val players: List<Player>,
    val turn: Turn,
    /** Whoever goes first in each round. */
    val first: Seat,
    /** Those yet to be laid out, in turn, before the first turn. */
    val toLay: List<Ride>,
    val laid: List<Laid> = emptyList(),
    /** Each face down, the next to be drawn last, and those that go under them once what is happening is over. */
    val packs: Map<Pack, List<Copy>> = emptyMap(),
    val used: List<Copy> = emptyList(),
    /** The characters that nobody has. */
    val sailors: List<Sailor> = emptyList(),
    /** The card that was played last, which lies there until the next is, and whether it is still held up to be read. */
    val shown: Copy? = null,
    val isRead: Boolean = false,
    val inForce: List<InForce> = emptyList(),
    val dice: Throw? = null,
    val rolls: Int = 0,
    /** The yellow die, where the card that is shown has had it rolled, and how often it has been. */
    val sponge: Int? = null,
    val spongeRolls: Int = 0,
    val gone: Gone? = null,
    /** How many times anyone has done anything. */
    val acts: Int = 0,
    val asked: Asked? = null,
    val told: Notice? = null,
    val winner: Seat? = null,
) {
    val hasCards: Boolean get() = !rules[EelsAndEscalators.show]
    val isLaying: Boolean get() = toLay.isNotEmpty()
    val active: Seat get() = turn.seat

    operator fun get(seat: Seat): Player = players[seat.index]
    fun with(seat: Seat, change: Player.() -> Player): EelsState = copy(players = players.with(seat, this[seat].change()))

    /** Everyone in turn from [seat], and those of them who are not out. */
    fun around(seat: Seat = active): List<Seat> = seat.around(players.size)
    fun playing(seat: Seat = active): List<Seat> = around(seat).filter { !this[it].isOut }
    fun others(seat: Seat): List<Seat> = playing(seat) - seat

    /** Those who are farthest along, or farthest behind. */
    val leading: List<Seat> get() = playing().run { filter { seat -> this@EelsState[seat].space == maxOf { this@EelsState[it].space } } }
    val trailing: List<Seat> get() = playing().run { filter { seat -> this@EelsState[seat].space == minOf { this@EelsState[it].space } } }

    /** Whoever else is on the same square. Nobody lands on anyone at START. */
    fun sharing(seat: Seat): List<Seat> = this[seat].space.let { space -> if (space in SQUARES) others(seat).filter { this[it].space == space } else emptyList() }

    fun isInForce(card: Card): Boolean = inForce.any { it.copy.card == card }

    /** Where so many spaces ahead of [space] is. A number too high for FINISH takes them back where it has to be exact. */
    fun ahead(space: Int, many: Int): Int = if (space + many > FINISH && rules[EelsAndEscalators.exact]) space - many else minOf(space + many, FINISH)

    /** What lies there to be entered at [space], if anything. */
    fun enteredAt(space: Int): Laid? = laid.firstOrNull { it.entry == space }

    /** The eel or escalator that it takes the fewest spaces to get to, either way, and of two as near, the one ahead. Any that is not there [but] for another. */
    fun nearest(space: Int, isEel: Boolean?, but: Set<Ride> = emptySet(), among: (Laid) -> Boolean = { true }): Laid? =
        laid.filter { (isEel == null || it.ride.isEel == isEel) && it.ride !in but && among(it) }.minWithOrNull(compareBy({ apart(space, it.entry) }, { it.entry < space }))

    /** Whether it takes whoever lands on it along. */
    fun runs(laid: Laid): Boolean = if (laid.ride.isEel) inForce.none { it.copy.card == Card.SWEET_VICTORY && it.ride == laid.ride } else !isInForce(Card.OUT_OF_SERVICE)

    /** The squares that [ride] could be moved to be entered at, where nothing else is. */
    fun squaresFor(ride: Ride): List<Int> = ride.squares - laid.filter { it.ride != ride }.map { it.entry }.toSet()

    companion object {
        /** The most cards in a hand. */
        const val HAND = 10
    }
}
