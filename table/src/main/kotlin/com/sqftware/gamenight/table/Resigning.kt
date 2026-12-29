package com.sqftware.gamenight.table

/**
 * How players may give up a game that is often decided long before it is over. A seat that is waited on may resign where its moves leave [room] for
 * that, and is asked whether it is sure, since a tap may be a slip. The game goes on until all of those [stillIn] but one have, or but partners, for nobody to lose
 * theirs by another's giving up, so once one has, the others may at any time. It is then [won] by a seat that is left, which may first be asked whether it will have that.
 */
class Resigning<S>(
    val room: (S) -> Boolean = { true },
    /** Everyone, unless the game itself puts seats out. */
    private val stillIn: ((S) -> Collection<Seat>)? = null,
    /** Whether seats act at the same time, so that each may resign at any time, but not on a phone they share, which is no one seat's then. */
    val isTogether: Boolean = false,
    val won: (state: S, by: Seat) -> S,
) {
    /** Those [of] all the seats that are still in. */
    fun stillIn(state: S, of: List<Seat>): Collection<Seat> = stillIn?.invoke(state) ?: of
}

/** These but to resign, which a seat may do beside whatever there is to do, and is no part of that. */
val List<Move>.butToResign: List<Move> get() = this - EarlyEnd.RESIGNING.ask

/** The seats that have been [asked] whether they are sure that they resign, and those that then [did], of which the [last] has only just. */
internal data class Resigned(val asked: Set<Seat> = emptySet(), val did: Set<Seat> = emptySet(), val last: Seat? = null) {
    /** After [seat] has said [move], or null where that is about something else. */
    fun after(seat: Seat, move: Move): Resigned? = when (move) {
        EarlyEnd.RESIGNING.ask -> copy(asked = asked + seat)
        EarlyEnd.RESIGNING.no -> copy(asked = asked - seat)
        EarlyEnd.RESIGNING.yes -> Resigned(asked - seat, did + seat, last = seat)
        else -> null
    }
}
