package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.with

/** What only one scenario has going on, and its rules for that. */
sealed interface Own {
    /** The points [seat] has from it, which everyone can see. */
    fun points(seat: Seat): Int

    /** The [state] with what came of the mover's move since [before], once that is paid for. */
    fun reached(state: CatanState, before: CatanState): CatanState
}

/**
 * The forgotten tribe's gifts to whoever comes by ship to where they lie on the coasts of its islands: the [chits], each a point, the development
 * [cards], and any harbor there. Each seat has [taken] so many chits, and has [kept] the harbors that there is no room for by its buildings.
 */
data class Tribe(val chits: Set<Side>, val cards: Map<Side, Print>, val taken: List<Int>, val kept: List<List<Resource?>>) : Own {
    override fun points(seat: Seat) = taken[seat.index]

    override fun reached(state: CatanState, before: CatanState): CatanState = ((state.routes.keys - before.routes.keys).singleOrNull()?.let { given(state, it) } ?: state).placingKept()

    /** What lies on the [side] that a ship has come to, a card as if just bought. */
    private fun given(state: CatanState, side: Side): CatanState {
        val seat = state.turn
        val island = state.island

        return when {
            side in chits -> state.copy(own = copy(chits = chits - side, taken = taken.with(seat, taken[seat.index] + 1))).telling("gets a point")
            side in cards -> state.copy(own = copy(cards = cards - side), held = state.held.with(seat, state.heldBy(seat) + cards.getValue(side)), bought = state.bought + 1).telling("gets a development card")
            side in island.harbors && side.hexes.any(island.barren::contains) ->
                state.copy(island = island.copy(harbors = island.harbors - side), own = copy(kept = kept.with(seat, kept[seat.index] + island.harbors[side]))).telling("gets a harbor")
            else -> state
        }
    }
}

/** A harbor the mover has kept goes down as soon as there is room for it, in the midst of whatever goes on. */
private fun CatanState.placingKept(): CatanState {
    val tribe = own as Tribe
    val waiting = tribe.kept[turn.index]

    return if (phase is Phase.Harboring || waiting.isEmpty() || harborSides.isEmpty()) this else copy(own = tribe.copy(kept = tribe.kept.with(turn, waiting.drop(1))), phase = Phase.Harboring(waiting.first(), then = phase))
}

/** Lays out such gifts, each on one side of a hex, the cards off the top of the shuffled deck. */
internal fun tribe(chits: String, cards: String): Chart.(CatanState) -> CatanState = { state ->
    val at = sides(cards)

    state.copy(own = Tribe(sides(chits).toSet(), at.zip(state.deck).toMap(), taken = state.seats.map { 0 }, kept = state.seats.map { emptyList() }), deck = state.deck.drop(at.size))
}
