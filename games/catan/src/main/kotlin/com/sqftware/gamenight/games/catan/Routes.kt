package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Seat

private fun CatanState.isFree(side: Side) = side !in roads && side !in ships

/** Where [seat] may build a road: a free side by its own building, or by its own road where no other seat has built. */
fun CatanState.roadSides(seat: Seat): List<Side> = island.sides.filter { isFree(it) && isJoined(it, seat, roads) }

/** Where [seat] may put a ship: a free side at sea, but not by the pirate, by its own building, or by its own ship where no other seat has built. */
fun CatanState.shipSides(seat: Seat): List<Side> = island.seaways.filter { isFree(it) && isJoined(it, seat, ships) && pirate !in it.hexes }

/** Whether [side] goes on from a building of [seat], or from another of [those] of its own. A road goes on from a ship, or the other way around, only by way of a building. */
private fun CatanState.isJoined(side: Side, seat: Seat, those: Map<Side, Seat>) =
    side.ends.any { end -> buildings[end]?.seat == seat || !isBlocked(end, seat) && island.sidesAt(end).any { those[it] == seat } }

private fun CatanState.isBlocked(corner: Corner, seat: Seat) = buildings[corner]?.let { it.seat != seat } == true

/**
 * The ships the mover may move, and where each may go: one a turn that it did not build this turn, and that is loose. It goes wherever a new one could
 * once it is up.
 */
internal fun CatanState.openSailings(): Map<Side, List<Side>> {
    if (phase != Phase.Playing || !hasRolled || onlyBuilds || hasSailed) return emptyMap()

    val routes by lazy { routes(turn) }

    return ships.keys.filter { ships[it] == turn && it !in launched && pirate !in it.hexes && isLoose(it) { routes } }
        .associateWith { copy(ships = ships - it).shipSides(turn) - it }.filterValues { it.isNotEmpty() }
}

/**
 * Whether a ship may be moved: from the end of a route, where nothing else of its owner's is beside it, or from one that comes around to where it began.
 * There any will do, or with one building of theirs on it either of the two beside that. None may that is part of a route from one of their buildings to
 * another. All their [routes] take a while to find, and are seldom needed.
 */
private fun CatanState.isLoose(ship: Side, routes: () -> List<Route>): Boolean {
    val seat = ships.getValue(ship)
    fun isOwn(corner: Corner) = buildings[corner]?.seat == seat
    fun hasMore(end: Corner) = isOwn(end) || island.sidesAt(end).any { it != ship && (roads[it] == seat || ships[it] == seat) }

    if (ship.ends.any { !hasMore(it) }) return true

    val through = routes().filter { ship in it.sides }

    return through.none { it.joins } && through.any { it.isRound && (ship.ends.any(::isOwn) || it.corners.none(::isOwn)) }
}

/** Ships in a row, through these [corners] in order, from one building of their owner's to another where it [joins] them, or [isRound] where it ends as it began. */
private class Route(val sides: Set<Side>, val corners: List<Corner>, val joins: Boolean) {
    val isRound get() = corners.first() == corners.last()
}

/** Every way along the ships of [seat], whoever has built on them, from one of its buildings to the next, or around to where it began. */
private fun CatanState.routes(seat: Seat): List<Route> {
    val own = ships.filterValues { it == seat }.keys
    fun isOwn(corner: Corner) = buildings[corner]?.seat == seat

    fun from(sides: List<Side>, corners: List<Corner>): List<Route> {
        val at = corners.last()
        val hasCome = sides.isNotEmpty() && (at == corners.first() || isOwn(at))

        return if (hasCome) {
            listOf(Route(sides.toSet(), corners, joins = at != corners.first() && isOwn(corners.first())))
        } else {
            island.sidesAt(at).filter { it in own && it !in sides && (it.other(at) == corners.first() || it.other(at) !in corners) }.flatMap { from(sides + it, corners + it.other(at)) }
        }
    }

    return own.flatMap { it.ends }.distinct().flatMap { from(emptyList(), listOf(it)) }
}

/**
 * The most roads and ships of [seat] in a row, none twice, which another seat's building breaks where it stands between two of them. A road and a ship
 * follow each other only by way of a building of its own.
 */
fun CatanState.longestRoad(seat: Seat): Int {
    val kinds = listOf(roads, ships).map { it.filterValues(seat::equals).keys }

    fun from(corner: Corner, used: Set<Side>, by: List<Set<Side>>): Int = by.maxOfOrNull { kind ->
        island.sidesAt(corner).filter { it in kind && it !in used }.maxOfOrNull { side ->
            val next = side.other(corner)

            1 + if (isBlocked(next, seat)) 0 else from(next, used + side, if (next in buildings) kinds else listOf(kind))
        } ?: 0
    } ?: 0

    return kinds.flatten().flatMap { it.ends }.distinct().maxOfOrNull { from(it, emptySet(), kinds) } ?: 0
}

/**
 * With the Longest Road card where the rules leave it after roads and ships are built, moved or broken: with whoever has a route of at least 5, longer
 * than any other, or still with its holder while no other's is longer. Where a broken one leaves others tied for the longest, or none as long as 5, it is
 * set aside.
 */
fun CatanState.withLongestRoad(): CatanState {
    val lengths = seats.associateWith(::longestRoad)
    val longestOf = lengths.values.max()
    val holder = longest?.takeIf { lengths[it] == longestOf } ?: lengths.filterValues { it == longestOf }.keys.singleOrNull()

    return copy(longest = holder?.takeIf { longestOf >= 5 })
}
