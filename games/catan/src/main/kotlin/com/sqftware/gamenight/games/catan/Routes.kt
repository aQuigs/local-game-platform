package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.reached

/**
 * Where [seat] may put a road, a bridge or a ship: on a free side by its own building, or by another of the same of its own where no other seat has built, or for a
 * ship with a course only on that. One goes on from the other only by way of a building. A ship lies at sea, and not by the pirate, and nothing beside land that is conquered.
 */
fun CatanState.openSides(seat: Seat, build: Build): List<Side> {
    val laid = Laid(seat, build.laid)
    fun isJoined(side: Side) = side.ends.any { end -> buildings[end]?.seat == seat || !isBlocked(end, seat) && island.sidesAt(end).any { routes[it] == laid } }

    val course = if (build == Build.SHIP) own.course(this, seat) else null

    return (course ?: island.sides(build)).filter { it !in routes && pieceOn(it, build.laid) == build && (course != null || isJoined(it)) && (build != Build.SHIP || pirate !in it.hexes) && it.hexes.none(own.conquered::contains) }
}

/** Every other place within so many [steps] of [from], and the fewest it takes there, by what is [beside] each. */
internal fun <T> within(steps: Int, from: T, beside: (T) -> List<T>): Map<T, Int> {
    val far = mutableMapOf(from to 0)
    (1..steps).fold(listOf(from)) { edge, step -> edge.flatMap(beside).filter { far.putIfAbsent(it, step) == null } }

    return far - from
}

/** So many [points] that something is moved by, past what is these seats', each of whom gets a coin for it. */
internal data class Way(val points: Int, val tolls: List<Seat>)

/** Every way from one place to each other by at most so many points and for at most so many coins, by what each step from a place takes: the shortest first, and a longer one only if it costs less. */
internal fun <T> waysFrom(from: T, most: Int, purse: Int, steps: (T) -> List<Pair<T, Way>>): Map<T, List<Way>> {
    val found = mutableMapOf<T, MutableList<Way>>()
    // By how many points it takes, whom the cheapest way to each place pays
    val edges = List(most + 1) { mutableMapOf<T, List<Seat>>() }
    edges[0][from] = emptyList()

    edges.forEachIndexed { points, edge ->
        for ((at, tolls) in edge) {
            val known = found.getOrPut(at) { mutableListOf() }
            if (known.isNotEmpty() && known.last().tolls.size <= tolls.size) continue

            known += Way(points, tolls)

            for ((to, step) in steps(at)) {
                val next = edges.getOrNull(points + step.points) ?: continue
                val paid = tolls + step.tolls

                if (paid.size <= purse && paid.size < (next[to]?.size ?: Int.MAX_VALUE)) next[to] = paid
            }
        }
    }

    return found - from
}

/** What a [build] on this [side] is, as a road over a crossing is a bridge, and a road in all else. */
internal fun CatanState.pieceOn(side: Side, build: Build) = if (side in own.crossings) Build.BRIDGE else build

/** For what another has built there, or whoever of another's holds it. */
internal fun CatanState.isBlocked(corner: Corner, seat: Seat) = buildings[corner]?.let { it.seat != seat } ?: own.holder(corner)?.let { it != seat } ?: false

internal fun CatanState.sidesOf(seat: Seat, build: Build) = Laid(seat, build).let { laid -> routes.filterValues(laid::equals).keys }

/**
 * The ships the mover may move, and where each may go: one a turn that it did not build this turn, and that is loose. It goes wherever a new one could
 * once it is up.
 */
internal fun CatanState.openSailings(): Map<Side, List<Side>> {
    if (phase != Phase.Playing || !hasRolled || onlyBuilds || hasSailed) return emptyMap()

    val ends = buildings.keys.filterTo(mutableSetOf(), ::isOwn) + own.landings(this, turn)
    val passages by lazy { passages(Laid(turn, Build.SHIP), ends) }

    return sidesOf(turn, Build.SHIP).filter { it !in launched && pirate !in it.hexes && isLoose(it, ends) { passages } }
        .associateWith { copy(routes = routes - it).openSides(turn, Build.SHIP) - it }.filterValues { it.isNotEmpty() }
}

/** The roads of everyone's that may be taken up: any that could be moved if it were a ship, where a knight of its player's ends a route as a building does. */
internal fun CatanState.openRoads(): List<Side> = seats.flatMap { seat ->
    val ends = island.corners.filterTo(mutableSetOf()) { buildings[it]?.seat == seat || own.holder(it) == seat }
    val passages by lazy { passages(Laid(seat, Build.ROAD), ends) }

    sidesOf(seat, Build.ROAD).filter { road -> isLoose(road, ends) { passages } }
}

internal fun CatanState.isOwn(corner: Corner) = buildings[corner]?.seat == turn

/** Every corner that the ships of [seat] lead to from its buildings, whoever has built on the way since, which opens no route once it is closed. */
internal fun CatanState.sailedFrom(seat: Seat): Set<Corner> {
    val ships = sidesOf(seat, Build.SHIP)
    fun next(corner: Corner) = island.sidesAt(corner).filter(ships::contains).map { it.other(corner) }

    return buildings.filterValues { it.seat == seat }.keys.flatMapTo(mutableSetOf()) { it.reached(::next) }
}

/** The one line of ships that [seat] has from [start], in order, and where each comes to. */
internal fun CatanState.shipsFrom(start: Corner, seat: Seat): List<Pair<Side, Corner>> {
    val ships = sidesOf(seat, Build.SHIP)
    fun next(at: Corner, by: Side?) = island.sidesAt(at).singleOrNull { it in ships && it != by }?.let { it to it.other(at) }

    return generateSequence(next(start, null)) { (by, at) -> next(at, by) }.toList()
}

/** Where each of the shortest ways by sea begins that [seat] still has [from] one corner to another, past what others have built. */
internal fun CatanState.shortest(from: Corner, to: Corner, seat: Seat): List<Side> {
    fun ways(at: Corner) = island.sidesAt(at).filter { it in island.seaways && it !in routes && !isBlocked(it.other(at), seat) }

    // Back from there, all ways at once, until any come to where they begin
    tailrec fun back(edge: Set<Corner>, seen: Set<Corner>): List<Side> {
        val met = ways(from).filter { it.other(from) in edge }

        return if (met.isNotEmpty() || edge.isEmpty()) met else back(edge.flatMapTo(mutableSetOf()) { at -> ways(at).map { it.other(at) } } - seen, seen + edge)
    }

    return back(setOf(to), setOf(to))
}

/**
 * Whether a ship may be moved: from the open end of a route, where nothing else of its own is beside it, or from one that comes around to
 * where it began. There any will do, or with one of the [ends] of a route on it, as a building of its own is, either of the two beside that. None may that is
 * part of a route from one end to another. All its [passages] take a while to find, and are seldom needed.
 */
private fun CatanState.isLoose(ship: Side, ends: Set<Corner>, passages: () -> List<Passage>): Boolean {
    val seat = routes.getValue(ship).seat
    fun hasMore(end: Corner) = end in ends || island.sidesAt(end).any { it != ship && routes[it]?.seat == seat }

    if (ship.ends.any { !hasMore(it) }) return true

    val through = passages().filter { ship in it.sides }

    return through.none { !it.isRound && it.corners.first() in ends } && through.any { it.isRound && (ship.ends.any(ends::contains) || it.corners.none(ends::contains)) }
}

/** Ships in a row, through these [corners] in order. */
private class Passage(val sides: List<Side>, val corners: List<Corner>) {
    /** Whether it ends as it began. */
    val isRound get() = corners.first() == corners.last()
}

/** Every way along the ships or the roads that are like [laid], whoever has built on them, from anywhere to the next of the [ends] of a route, or around to where it began. */
private fun CatanState.passages(laid: Laid, ends: Set<Corner>): List<Passage> {
    val own = sidesOf(laid.seat, laid.build)

    fun from(sides: List<Side>, corners: List<Corner>): List<Passage> {
        val at = corners.last()
        val hasCome = sides.isNotEmpty() && (at == corners.first() || at in ends)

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

            own.length(side) + if (isBlocked(next, seat)) 0 else from(next, used + side, if (next in buildings) kinds else listOf(kind))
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
