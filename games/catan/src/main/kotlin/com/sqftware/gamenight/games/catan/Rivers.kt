package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import kotlin.random.Random

/** What the scenario pays for a bridge, and takes for having the least gold. */
private const val FOR_A_BRIDGE = 3
private const val POVERTY = 2

/** The rivers through these [tiles], each with its picture, and the [crossings] at the mouths and between one hex of them and the next. */
data class Rivers(private val tiles: Map<Hex, Int>, override val crossings: Set<Side>) : Own {
    override fun tile(hex: Hex) = tiles[hex]?.let(::riverToken)

    override fun told(state: CatanState, seat: Seat) = "Gold" to state.gold(seat)

    override fun points(state: CatanState, seat: Seat) = (if (isWealthiest(state, seat)) 1 else 0) - if (isPoor(state, seat)) POVERTY else 0

    /** As everyone is who has the least gold, from the first turn on. */
    internal fun isPoor(state: CatanState, seat: Seat) = state.isSetUp && state.gold(seat) == state.seats.minOf(state::gold)

    /** As only one can be. */
    internal fun isWealthiest(state: CatanState, seat: Seat) = state.isSetUp && (state.seats - seat).all { state.gold(it) < state.gold(seat) }

    override fun spots(state: CatanState) = state.laying(Build.BRIDGE)

    /** Gold for each bridge, and for each road and settlement by a river, but not for a city. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val laid = (state.routes.keys - before.routes.keys).sumOf { side -> if (side in crossings) FOR_A_BRIDGE else side.hexes.count(tiles::contains).coerceAtMost(1) }
        val settled = (state.buildings.keys - before.buildings.keys).count { corner -> corner.hexes.any(tiles::contains) }
        val gold = laid + settled

        return if (gold == 0) state else state.gaining(before.turn, List(gold) { Resource.GOLD }).telling("gets $gold gold")
    }
}

/** A river from its [mouth], a side of the first of its hexes, on through each of them, by their places on the island and what they are. */
internal class River(private val mouth: Int, private val course: List<Pair<Int, Terrain>>) {
    constructor(mouth: Int, course: String) : this(mouth, course.split(' ').map { it.drop(1).toInt() to Terrain.of(it[0]) })

    fun on(land: List<Hex>): List<Pair<Hex, Terrain>> = course.map { (at, terrain) -> land[at] to terrain }

    fun crossings(land: List<Hex>): List<Side> = course.map { land[it.first] }.let { hexes -> listOf(hexes.first().sides[mouth]) + hexes.zipWithNext { one, next -> one.sides.single { it in next.sides } } }
}

/** The island of a [box] with its [rivers] always in the same place, the [rest] of its land at random, and the 2 where the 12 is where it [doubles] that. */
internal class Valley(private val box: Box, private val rivers: List<River>, private val rest: String, private val doubles: Boolean) : Waters {
    private val land = box.layout.land

    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island {
        val fixed = rivers.flatMap { it.on(land) }.toMap()
        val terrain = fixed + (land - fixed.keys).zip(rest.map(Terrain::of).shuffled(random))
        val island = box.layout.run { dealt(terrain, random, if (doubles) letters - 2 else letters) }

        return island.copy(robber = fixed.filterValues { it == Terrain.SWAMP }.keys.random(random), also = if (doubles) mapOf(island.numbers.entries.single { it.value == 12 }.key to 2) else emptyMap())
    }

    /** Each hex of a river is a picture of its own, those with 5 or 6 players after the others. */
    override fun begun(state: CatanState): CatanState {
        val first = if (box == Box.BASE) 0 else RIVER_TILES
        val tiles = rivers.flatMap { it.on(land) }.mapIndexed { at, (hex) -> hex to first + at }

        return state.copy(own = Rivers(tiles.toMap(), rivers.flatMapTo(mutableSetOf()) { it.crossings(land) }))
    }
}
