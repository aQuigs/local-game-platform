package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import kotlin.random.Random

/** What the scenario pays for a bridge, and takes for having the least gold. */
private const val FOR_A_BRIDGE = 3
private const val POVERTY = 2

/** The rivers through these hexes, as each has its picture, and the [crossings] at their mouths and between one hex of them and the next. */
data class Rivers(private val hexes: Map<Hex, Token>, override val crossings: Set<Side>) : Own {
    override fun tile(hex: Hex) = hexes[hex]

    override fun told(state: CatanState, seat: Seat) = "Gold" to state.gold(seat)

    override fun points(state: CatanState, seat: Seat) = (if (isWealthiest(state, seat)) 1 else 0) - if (isPoor(state, seat)) POVERTY else 0

    /** As everyone is who has the least gold, from the first turn on. */
    internal fun isPoor(state: CatanState, seat: Seat) = state.isSetUp && state.gold(seat) == state.seats.minOf(state::gold)

    /** As only one can be. */
    internal fun isWealthiest(state: CatanState, seat: Seat) = state.isSetUp && (state.seats - seat).all { state.gold(it) < state.gold(seat) }

    override fun spots(state: CatanState) = state.laying(Build.BRIDGE)

    /** Gold for each bridge, and for each road and settlement by a river, but not for a city. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val laid = (state.routes.keys - before.routes.keys).sumOf { side -> if (side in crossings) FOR_A_BRIDGE else side.hexes.count(hexes::contains).coerceAtMost(1) }
        val settled = (state.buildings.keys - before.buildings.keys).count { corner -> corner.hexes.any(hexes::contains) }
        val gold = laid + settled

        return if (gold == 0) state else state.gaining(before.turn, List(gold) { Resource.GOLD }).telling("gets $gold gold")
    }
}

/** The three there are, by the [lands] of each from its mouth, as its tile has it: on to the left, from a [mouth] at that side of the first, with its pictures from the [first] on. */
internal enum class River(val lands: String, val mouth: Int, val first: Int) {
    LONG("wphm", mouth = 2, first = 0),
    SHORT("whm", mouth = 0, first = 4),
    THIRD("ppm", mouth = 0, first = 7),
}

/** The tile of a [river] on the island, turned so many sixths clockwise, with its mouth in the hex [at] that place there. */
internal class Course(private val river: River, private val at: Int, private val turned: Int) {
    private fun hexes(land: List<Hex>) = generateSequence(land[at]) { it + Hex(-1, 0).turned(SIXTHS - turned) }.take(river.lands.length).toList()

    fun terrain(land: List<Hex>): Map<Hex, Terrain> = hexes(land).zip(river.lands.map(Terrain::of)).toMap()

    fun tokens(land: List<Hex>): Map<Hex, Token> = hexes(land).withIndex().associate { (index, hex) -> hex to riverToken(river.first + index, turned * 360 / SIXTHS) }

    fun crossings(land: List<Hex>): List<Side> = hexes(land).let { hexes -> listOf(hexes.first().sides[(river.mouth + turned) % SIXTHS]) + hexes.zipWithNext { one, next -> one.sides.single { it in next.sides } } }

    private companion object {
        const val SIXTHS = 6
    }
}

/** The island of a [box] with its rivers always in the same [courses], the [rest] of its land at random, and the 2 where the 12 is where it [doubles] that. */
internal class Valley(private val box: Box, private val courses: List<Course>, private val rest: String, private val doubles: Boolean) : Waters {
    private val land = box.layout.land

    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island {
        val fixed = courses.map { it.terrain(land) }.reduce { one, other -> one + other }
        val terrain = fixed + (land - fixed.keys).zip(rest.map(Terrain::of).shuffled(random))
        val island = box.layout.run { dealt(terrain, random, if (doubles) letters - 2 else letters) }

        return island.copy(robber = fixed.filterValues { it == Terrain.SWAMP }.keys.random(random), also = if (doubles) mapOf(island.numbers.entries.single { it.value == 12 }.key to 2) else emptyMap())
    }

    override fun begun(state: CatanState): CatanState =
        state.copy(own = Rivers(courses.map { it.tokens(land) }.reduce { one, other -> one + other }, courses.flatMapTo(mutableSetOf()) { it.crossings(land) }))
}
