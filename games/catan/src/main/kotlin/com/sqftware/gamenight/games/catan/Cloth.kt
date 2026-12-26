package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** The number on which a village pays, and how much [cloth] it has left. */
@Serializable
data class Village(val number: Int, val cloth: Int = 5)

/**
 * The [villages] of the forgotten tribe, each at a corner of its islands, which trade cloth with whoever's ships come to them from a building of theirs, and
 * the [supply] for what one is short of. Each seat has so many [bolts], and 2 of them are worth a point.
 */
@Serializable
data class Cloth(val villages: Map<Corner, Village>, val supply: Int, val bolts: List<Int>) : Own {
    override fun points(state: CatanState, seat: Seat) = bolts[seat.index] / 2

    /** A village that the mover's ships have come to gives it a cloth at once. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val mover = before.turn
        val traded = (landings(state, mover) - landings(before, mover)).fold(this) { cloth, village -> cloth.paying(village, listOf(mover)) }

        return if (traded == this) state else state.copy(own = traded).telling("gets cloth")
    }

    override fun unfolded(state: CatanState) = state.copy(
        own = villages.filterValues { it.number == state.roll }.keys.fold(this) { cloth, village -> cloth.paying(village, state.fromRoller.filter { village in landings(state, it) }) },
    ).produced()

    /** With a cloth for each of [those] from the [village], and from the supply for any more than it has, or for none once it has none. */
    private fun paying(village: Corner, those: List<Seat>): Cloth {
        val (number, cloth) = villages.getValue(village)
        val paid = if (cloth == 0) emptyList() else those.take(cloth + supply)
        val left = cloth - paid.size

        return copy(villages = villages + (village to Village(number, maxOf(left, 0))), supply = supply + minOf(left, 0), bolts = bolts.mapIndexed { at, it -> if (Seat(at) in paid) it + 1 else it })
    }

    override fun landings(state: CatanState, seat: Seat): Set<Corner> = state.sailedFrom(seat) intersect villages.keys

    override fun freesPirate(state: CatanState) = landings(state, state.turn).isNotEmpty()

    override fun loot(state: CatanState, victim: Seat) = if (bolts[victim.index] == 0) null else Say.cloth.then {
        val taken = bolts.with(victim, bolts[victim.index] - 1).with(state.turn, bolts[state.turn.index] + 1)

        state.copy(own = copy(bolts = taken), phase = Phase.Playing, notice = Notice("takes a cloth from ${victim.named}", state.turn))
    }

    /** Once so few villages have any cloth. */
    override fun ended(state: CatanState): Ending? {
        val left = villages.values.count { it.cloth > 0 }
        if (left > 3) return null

        val outcome = placedByHighest(state.seats.size, Tiebreaker("more cloth") { bolts[it.index] }, score = state::points)
        val word = outcome.places.first().singleOrNull()?.let { Notice("wins with ${state.points(it)} points, as only $left villages have cloth left", it) }

        return Ending(outcome, word ?: outcome.lastWord())
    }
}

/** Lays out such villages, each two at the foot and the top of a hex, by their numbers. */
internal fun cloth(vararg villages: Pair<Int, Pair<Int, Int>>): Chart.(CatanState) -> CatanState = { state ->
    val at = villages.flatMap { (hex, numbers) -> hexes[hex].corners.let { listOf(it[3] to Village(numbers.first), it[0] to Village(numbers.second)) } }

    state.copy(own = Cloth(at.toMap(), supply = 10, bolts = state.seats.map { 0 }))
}
