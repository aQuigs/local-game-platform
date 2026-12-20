package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Seat

/** Where [seat] may build a road: an empty side by its own building, or by its own road where no other seat has built. */
fun CatanState.roadSides(seat: Seat): List<Side> = island.sides.filter { side ->
    side !in roads && side.ends.any { end -> buildings[end]?.seat == seat || !isBlocked(end, seat) && island.sidesAt(end).any { roads[it] == seat } }
}

private fun CatanState.isBlocked(corner: Corner, seat: Seat) = buildings[corner]?.let { it.seat != seat } == true

/** The most roads of [seat] in a row, none twice, which another seat's building breaks where it stands between two of them. */
fun CatanState.longestRoad(seat: Seat): Int {
    val own = roads.filterValues { it == seat }.keys

    fun from(corner: Corner, used: Set<Side>): Int = island.sidesAt(corner).filter { it in own && it !in used }.maxOfOrNull { side ->
        val next = side.other(corner)

        1 + if (isBlocked(next, seat)) 0 else from(next, used + side)
    } ?: 0

    return own.flatMap { it.ends }.distinct().maxOfOrNull { from(it, emptySet()) } ?: 0
}

/**
 * With the Longest Road card where the rules leave it after roads are built or broken: with whoever has a road of at least 5, longer than any other,
 * or still with its holder while no other's is longer. Where a broken road leaves others tied for the longest, or none as long as 5, it is set aside.
 */
fun CatanState.withLongestRoad(): CatanState {
    val lengths = seats.associateWith(::longestRoad)
    val longestOf = lengths.values.max()
    val holder = longest?.takeIf { lengths[it] == longestOf } ?: lengths.filterValues { it == longestOf }.keys.singleOrNull()

    return copy(longest = holder?.takeIf { longestOf >= 5 })
}
