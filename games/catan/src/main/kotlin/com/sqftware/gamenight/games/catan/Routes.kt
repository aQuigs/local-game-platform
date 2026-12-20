package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.reached

/**
 * Where [seat] may put a road or a ship: on a free side by its own building, or by another of the same of its own where no other seat has built. One goes
 * on from the other only by way of a building. A ship lies at sea, and not by the pirate.
 */
fun CatanState.openSides(seat: Seat, build: Build): List<Side> {
    val laid = Laid(seat, build)
    fun isJoined(side: Side) = side.ends.any { end -> buildings[end]?.seat == seat || !isBlocked(end, seat) && island.sidesAt(end).any { routes[it] == laid } }

    return island.sides(build).filter { it !in routes && isJoined(it) && (build != Build.SHIP || pirate !in it.hexes) }
}

private fun CatanState.isBlocked(corner: Corner, seat: Seat) = buildings[corner]?.let { it.seat != seat } == true

private fun CatanState.sidesOf(seat: Seat, build: Build) = Laid(seat, build).let { laid -> routes.filterValues(laid::equals).keys }

/**
 * The ships the mover may move, and where each may go: one a turn that it did not build this turn, and that is loose. It goes wherever a new one could
 * once it is up.
 */
internal fun CatanState.openSailings(): Map<Side, List<Side>> {
    if (phase != Phase.Playing || !hasRolled || onlyBuilds || hasSailed) return emptyMap()

    val landings = own.landings(this, turn)
    fun isEnd(corner: Corner) = isOwn(corner) || corner in landings
    val passages by lazy { passages(::isEnd) }

    return sidesOf(turn, Build.SHIP).filter { it !in launched && pirate !in it.hexes && isLoose(it, ::isEnd) { passages } }
        .associateWith { copy(routes = routes - it).openSides(turn, Build.SHIP) - it }.filterValues { it.isNotEmpty() }
}

internal fun CatanState.isOwn(corner: Corner) = buildings[corner]?.seat == turn

/** Every corner that the ships of [seat] lead to from its buildings, but not past another seat's. */
internal fun CatanState.sailedFrom(seat: Seat): Set<Corner> {
    val ships = sidesOf(seat, Build.SHIP)
    fun next(corner: Corner) = if (isBlocked(corner, seat)) emptyList() else island.sidesAt(corner).filter(ships::contains).map { it.other(corner) }

    return buildings.filterValues { it.seat == seat }.keys.flatMapTo(mutableSetOf()) { it.reached(::next) }
}

/**
 * Whether a ship of the mover's may be moved: from the open end of a route, where nothing else of its own is beside it, or from one that comes around to
 * where it began. There any will do, or with one [end][isEnd] of a route on it, as a building of its own is, either of the two beside that. None may that is
 * part of a route from one end to another. All its [passages] take a while to find, and are seldom needed.
 */
private fun CatanState.isLoose(ship: Side, isEnd: (Corner) -> Boolean, passages: () -> List<Passage>): Boolean {
    fun hasMore(end: Corner) = isEnd(end) || island.sidesAt(end).any { it != ship && routes[it]?.seat == turn }

    if (ship.ends.any { !hasMore(it) }) return true

    val through = passages().filter { ship in it.sides }

    return through.none { !it.isRound && isEnd(it.corners.first()) } && through.any { it.isRound && (ship.ends.any(isEnd) || it.corners.none(isEnd)) }
}

/** Ships in a row, through these [corners] in order. */
private class Passage(val sides: List<Side>, val corners: List<Corner>) {
    /** Whether it ends as it began. */
    val isRound get() = corners.first() == corners.last()
}

/** Every way along the mover's ships, whoever has built on them, from anywhere to the next [end][isEnd] of a route, or around to where it began. */
private fun CatanState.passages(isEnd: (Corner) -> Boolean): List<Passage> {
    val own = sidesOf(turn, Build.SHIP)

    fun from(sides: List<Side>, corners: List<Corner>): List<Passage> {
        val at = corners.last()
        val hasCome = sides.isNotEmpty() && (at == corners.first() || isEnd(at))

        return if (hasCome) {
            listOf(Passage(sides, corners))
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
    val kinds = scenario.routes.map { sidesOf(seat, it) }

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
    if (Print.LONGEST_ROAD !in scenario.awards) return this

    val lengths = seats.associateWith(::longestRoad)
    val longestOf = lengths.values.max()
    val holder = longest?.takeIf { lengths[it] == longestOf } ?: lengths.filterValues { it == longestOf }.keys.singleOrNull()

    return copy(longest = holder?.takeIf { longestOf >= 5 })
}
