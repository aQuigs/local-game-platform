package com.sqftware.gamenight.games.triominoes

import com.sqftware.gamenight.table.Triomino
import kotlinx.serialization.Serializable

internal const val BRIDGE = 40
internal const val HEXAGON = 50
private const val HEXAGON_MORE = 10

/** A corner that up to six tiles share. */
data class Corner(val across: Int, val down: Int) {
    /** All that share it. */
    val places: List<Place> get() = listOf(down - 1, down).flatMap { row -> (across - 2..across).map { Place(it, row) } }
}

/** Where a tile may lie: so many rows [down], and so many half sides [across], so that every other one points up. */
@Serializable
data class Place(val across: Int, val down: Int) {
    val isUp: Boolean get() = (across + down).mod(2) == 0

    /** Clockwise, from the top or from the left of two. */
    val corners: List<Corner> get() =
        if (isUp) listOf(Corner(across + 1, down), Corner(across + 2, down + 1), Corner(across, down + 1)) else listOf(Corner(across, down), Corner(across + 2, down), Corner(across + 1, down + 1))

    /** Those it has a side in common with. */
    val beside: List<Place> get() = listOf(Place(across - 1, down), Place(across + 1, down), Place(across, if (isUp) down + 1 else down - 1))
}

/** The places that are free beside any tile. */
val Map<Place, Triomino>.around: Set<Place> get() = keys.flatMapTo(mutableSetOf()) { it.beside } - keys

/** The number at a corner, if any tile has that. */
private fun Map<Place, Triomino>.at(corner: Corner): Int? = corner.places.firstNotNullOfOrNull { place -> get(place)?.numbers?.get(place.corners.indexOf(corner)) }

/** [tile] as it would lie at [place], if it can. There is only ever one way, since a side is read in one direction. */
fun Map<Place, Triomino>.fitted(tile: Triomino, place: Place): Triomino? {
    val there = place.corners.map { at(it) }

    return tile.turns.map { it.copy(isUp = place.isUp) }.firstOrNull { turned -> turned.numbers.zip(there).all { (own, other) -> other == null || own == other } }
}

/** What a tile scores besides what is on it, and what it has [made] for that. */
data class Bonus(val points: Int, val made: String)

/** What laying a tile at [place] earns. Only with [extending] does one that adds to a bridge earn anything. */
fun Map<Place, Triomino>.bonus(place: Place, extending: Boolean): Bonus? {
    val hexagons = place.corners.count { corner -> (corner.places - place).all(::containsKey) }
    val sides = place.beside.count(::containsKey)

    return when {
        hexagons > 0 -> Bonus(HEXAGON + HEXAGON_MORE * (hexagons - 1), "closes a hexagon")
        sides == 1 && place.corners.all { at(it) != null } -> Bonus(BRIDGE, "builds a bridge")
        // Two tiles beside it that meet at a corner without a hexagon to close there can only have met by a bridge
        extending && sides > 1 -> Bonus(BRIDGE, "adds to a bridge")
        else -> null
    }
}
