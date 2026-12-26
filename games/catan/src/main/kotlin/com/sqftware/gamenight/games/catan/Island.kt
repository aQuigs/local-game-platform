package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.CLOTH
import com.sqftware.gamenight.games.catan.Resource.COIN
import com.sqftware.gamenight.games.catan.Resource.GOLD
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.PAPER
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.capitalized
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** What a seat has to pay and to trade with: what the lands yield, then the commodities that the cities of Cities & Knights make of some of it, and gold. */
enum class Resource {
    BRICK, LUMBER, WOOL, GRAIN, ORE, PAPER, CLOTH, COIN,

    /** Coins, which only some scenarios have, open for all to see and last in a hand of cards, though they are none. */
    GOLD;

    val word = capitalized(name)
    val card by lazy { PrintedCard(Print.valueOf(name)) }
    val isCommodity get() = this in COMMODITIES

    companion object {
        val COMMODITIES = listOf(PAPER, CLOTH, COIN)

        /** What the lands yield. */
        val RAW = entries - COMMODITIES.toSet() - GOLD
    }
}

/**
 * What a hex is, in the order of its pictures, with the letter it is written by and what it yields, which for gold is whatever its player likes, and the
 * commodity that a city there makes, if it makes any.
 */
enum class Terrain(val letter: Char, val resource: Resource?, val commodity: Resource? = null) {
    FOREST('f', LUMBER, PAPER),
    PASTURE('p', WOOL, CLOTH),
    FIELDS('g', GRAIN),
    HILLS('h', BRICK),
    MOUNTAINS('m', ORE, COIN),
    DESERT('d', null),
    GOLD('a', null),
    SEA('s', null),

    /** Whatever lies there is yet to be found. */
    FOG('?', null),

    /** With fish in it, but nothing that there is a card of. */
    LAKE('l', null),

    /** Where a river ends. */
    SWAMP('w', null),

    /** Where knights ride out from, or wagons bring what it takes to restore it. */
    CASTLE('c', null),
    QUARRY('q', null),
    GLASSWORKS('k', null),

    /** Where caravans come from. */
    OASIS('o', null),

    /** Where fish come to in the sea, where a village has spices to give, and where the Council of Catan waits for both, on an island where nobody builds. */
    SHOAL('i', null),
    JUNGLE('j', null),
    COUNCIL('n', null),
    ;

    val title = capitalized(name)

    val isLand get() = this != FOG && !isSea

    val isSea get() = this == SEA || this == SHOAL || this == COUNCIL

    /** Whether it takes a number. */
    val isNumbered get() = resource != null || this == GOLD

    companion object {
        fun of(letter: Char) = entries.first { it.letter == letter }
    }
}

/** What a player's pieces are painted, in the order of their pictures. */
enum class Color {
    RED, BLUE, WHITE, ORANGE, GREEN, BROWN;

    val title = capitalized(name)
}

/** Where three hexes meet, so many half widths of a hex right of the middle one and quarter heights down, whether or not there is land on all of them, or the plaza in the middle of a trade hex. */
@Serializable
data class Corner(val x: Int, val y: Int) {
    val isPlaza get() = y.mod(3) == 0

    /** Down from the top of a hex, or up from the foot of one. */
    private val inward get() = if (y.mod(3) == 1) 1 else -1

    val beside: List<Corner> get() = listOf(Corner(x, y - 2 * inward), Corner(x - 1, y + inward), Corner(x + 1, y + inward))

    val hexes: List<Hex> get() = (if (isPlaza) listOf(x to y) else listOf(x to y + 2 * inward, x - 1 to y - inward, x + 1 to y - inward)).map { (across, middle) -> Hex((across - middle / 3) / 2, middle / 3) }
}

/** The edge between two corners. */
@Serializable
data class Side(val ends: Set<Corner>) {
    // Twice its middle, which no other side has, since the roads and the piles' names are looked up by sides all the time
    @Transient
    private val x = ends.sumOf { it.x }
    @Transient
    private val y = ends.sumOf { it.y }

    override fun equals(other: Any?) = other is Side && x == other.x && y == other.y

    override fun hashCode() = 31 * x + y

    /** The two it is between, whether or not they are on the map. */
    val hexes: Set<Hex> get() = ends.map { it.hexes.toSet() }.reduce { one, other -> one intersect other }

    /** All four around its ends. */
    val around: Set<Hex> get() = ends.flatMapTo(linkedSetOf()) { it.hexes }

    fun other(end: Corner): Corner = (ends - end).single()
}

private val AROUND = listOf(0 to -2, 1 to -1, 1 to 1, 0 to 2, -1 to 1, -1 to -1)

/** Its six corners, clockwise from its top, as a hex stands with its sides upright. */
val Hex.corners: List<Corner> get() = AROUND.map { (x, y) -> Corner(across + x, 3 * down + y) }

val Hex.plaza: Corner get() = Corner(across, 3 * down)

/** Its six sides, clockwise from its upper right. */
val Hex.sides: List<Side> get() = (corners + corners.first()).zipWithNext { one, other -> Side(setOf(one, other)) }

/**
 * What each hex is, in rows from the top left, the number on each that yields anything, and what each harbor trades: a resource 2:1, or with none any 3:1.
 * Settlements [start] beside some of the land, and a seat's first in any of the [areas] is worth more. The [robber] starts on one hex, or beside the board
 * where there is none, and the [pirate], if there is one, at sea. Under the fog is what is [hidden] there, each land with its number, or whatever is there with which of its kind it is, and the
 * harbors still [unplaced] are for the players to. Nobody settles on [barren] land or builds a road there, and the robber never goes there either. A hex
 * may have another number [also]. The [plazas] of some have paths of their own to these corners, and what other corners such a hex has are open to nothing but a wagon.
 */
@Serializable
data class Island(
    val terrain: Map<Hex, Terrain>,
    val numbers: Map<Hex, Int>,
    val harbors: Map<Side, Resource?>,
    val start: Set<Hex> = terrain.keys,
    val areas: List<Set<Hex>> = emptyList(),
    val robber: Hex? = terrain.keys.firstOrNull { terrain[it] == Terrain.DESERT },
    val pirate: Hex? = null,
    val hidden: Map<Hex, Pair<Terrain, Int?>> = emptyMap(),
    val unplaced: List<Resource?> = emptyList(),
    val barren: Set<Hex> = emptySet(),
    val also: Map<Hex, Int> = emptyMap(),
    val plazas: Map<Hex, List<Corner>> = emptyMap(),
) {
    @Transient
    val land: Set<Hex> = terrain.filterValues { it.isLand }.keys
    @Transient
    val open: Set<Hex> = land - barren
    @Transient
    val sea: Set<Hex> = terrain.filterValues { it.isSea }.keys
    @Transient
    val fog: Set<Hex> = terrain.filterValues { it == Terrain.FOG }.keys
    @Transient
    private val shut: Set<Corner> = plazas.flatMapTo(mutableSetOf()) { (hex, corners) -> hex.corners - corners.toSet() }
    @Transient
    private val inner: List<Side> = plazas.flatMap { (hex, corners) -> corners.map { Side(setOf(hex.plaza, it)) } }
    @Transient
    val corners: Set<Corner> = land.flatMapTo(linkedSetOf()) { it.corners } - shut

    @Transient
    val sides: Set<Side> = land.flatMapTo(linkedSetOf()) { it.sides } + inner

    /** Where a road may lie. */
    @Transient
    private val roadways: Set<Side> = open.flatMapTo(linkedSetOf()) { it.sides }.filterNotTo(linkedSetOf()) { it.ends.any(shut::contains) } + inner

    /** Where a ship may, along the coast or out at sea, but not where there is no more of that than the frame. */
    @Transient
    val seaways: Set<Side> = if (land.size == terrain.size) emptySet() else terrain.keys.flatMap { it.sides }.filterNotTo(linkedSetOf()) { it.hexes.all(land::contains) }

    /** The most hexes in a row, and how many rows there are. */
    @Transient
    val widest = terrain.keys.groupingBy { it.down }.eachCount().values.max()
    @Transient
    val across = terrain.keys.distinctBy { it.down }.size

    /** Where another harbor may go: along the coast, but not right beside one. */
    val openCoast: List<Side> get() = harbors.keys.flatMap { it.ends }.toSet().let { taken -> sides.filter { side -> side in seaways && side.ends.none(taken::contains) } }

    /** Where there is nothing for a robber to keep from anyone. */
    @Transient
    val deserts: List<Hex> = land.filter { terrain[it] == Terrain.DESERT || terrain[it] == Terrain.SWAMP }

    /** Where the robber goes to bother nobody, if there is such a land here. */
    @Transient
    val home: Hex? = deserts.firstOrNull(open::contains)

    /** The sides of the coast that meet at [corner]. */
    fun shore(corner: Corner): List<Side> = sidesAt(corner).filter { side -> side.hexes.count(land::contains) == 1 }

    // Kept, since every road is looked for by them
    @Transient
    private val sidesAt = (sides + seaways).flatMap { side -> side.ends.map { it to side } }.groupBy({ it.first }, { it.second })

    /** The sides of a hex that a ship goes on to from each, and those where it finds something. */
    val lanes: Map<Side, List<Side>> by lazy { seaways.associateWith { from -> from.ends.flatMap(::sidesAt).filter { it != from && it in seaways } } }
    val verge: Set<Side> by lazy { seaways.filterTo(mutableSetOf()) { side -> side.around.any(fog::contains) } }

    /** Where a road may lie, or a ship. */
    fun sides(build: Build): Set<Side> = if (build == Build.SHIP) seaways else roadways

    fun sidesAt(corner: Corner): List<Side> = sidesAt.getValue(corner)

    /** Whether there is land all around it. */
    fun isInland(corner: Corner) = corner.hexes.all(land::contains)

    /** Every corner and plaza that a path comes to. */
    val stops: Set<Corner> get() = sidesAt.keys

    /** Once someone has come to [hex] in the fog. */
    fun explored(hex: Hex): Island {
        val (found, number) = hidden.getValue(hex)

        return copy(terrain = terrain + (hex to found), numbers = if (number != null && found.isNumbered) numbers + (hex to number) else numbers, hidden = hidden - hex)
    }

    /** Where the Council of Catan is, if there is one, and the corners it has a dock at. */
    @Transient
    val council: Hex? = terrain.keys.firstOrNull { terrain[it] == Terrain.COUNCIL }
    @Transient
    val docks: List<Corner> = council?.corners?.filterIndexed { at, _ -> at % 3 == 0 }.orEmpty()

    /** What each hex around [corner] yields. */
    fun yields(corner: Corner): List<Resource> = corner.hexes.mapNotNull { terrain[it]?.resource }
}

private val RED_NUMBERS = setOf(6, 8)

/** Rows of so many hexes, each in the middle under the one above, of which the widest has as many left of the middle one as right of it, or one less. */
internal fun rows(wide: List<Int>): List<Hex> = wide.flatMapIndexed { row, count ->
    val down = row - wide.size / 2
    val left = (wide.max() - count - down) / 2 - (wide.max() - 1) / 2

    List(count) { Hex(left + it, down) }
}

/** Each of [numbers] on a land of this [terrain] that yields anything and [takes] it, but no 6 or 8 beside another or on gold. */
internal fun Random.laid(terrain: Map<Hex, Terrain>, numbers: List<Int>, takes: (Hex, Int) -> Boolean = { _, _ -> true }): Map<Hex, Int> {
    val places = terrain.filterValues { it.isNumbered }.keys
    // The most particular first, as what is left would seldom do for them
    val each = numbers.sortedWith(compareByDescending<Int> { it in RED_NUMBERS }.thenBy { number -> places.count { takes(it, number) } })

    fun Map<Hex, Int>.takes(hex: Hex, number: Int) = hex !in this && takes(hex, number) && (number !in RED_NUMBERS || terrain[hex] != Terrain.GOLD && hex.beside.none { this[it] in RED_NUMBERS })

    return generateSequence(0) { it + 1 }.firstNotNullOf {
        each.fold(emptyMap<Hex, Int>() as Map<Hex, Int>?) { laid, number -> laid?.let { places.filter { hex -> laid.takes(hex, number) }.randomOrNull(this)?.let { hex -> laid + (hex to number) } } }
    }
}

/**
 * How a box lays an island out: rows of so many hexes, each in the middle under the one above, and the number tokens in the order of their [letters].
 * The rest is as the [first] game has it, for any other to shuffle: each of the [hexes] by its terrain's letter and its number, the [harbors] printed on
 * the frame clockwise from the top left, each by a hex, which of its sides it is on and what it trades there, and each color's two settlements, each by
 * the hexes around it, of which its road lies between the first two.
 */
class Layout(rows: List<Int>, internal val letters: List<Int>, hexes: String, private val harbors: List<Triple<Int, Int, Resource?>>, starts: Map<Color, List<List<Int>>>) {
    internal val land = rows(rows)

    /** The island of a first game. */
    val first: Island = printed(hexes, harbors.map { it.third })

    /** One of these [hexes], each as those of the first are said, whose harbors trade [these] in the order they are printed. */
    fun printed(hexes: String, these: List<Resource?>): Island = hexes.split(' ').let { each ->
        Island(
            land.zip(each) { hex, it -> hex to Terrain.of(it[0]) }.toMap(),
            land.zip(each).mapNotNull { (hex, it) -> it.drop(1).toIntOrNull()?.let { number -> hex to number } }.toMap(),
            harbors.zip(these).associate { (at, resource) -> land[at.first].sides[at.second] to resource },
        )
    }

    /** Each color's settlements and their roads on that, of which the second settlement pays its starting cards. */
    val starts: Map<Color, List<Pair<Corner, Side>>> = starts.mapValues { (_, each) ->
        each.map { around ->
            val hexes = around.map(land::get)

            first.corners.single { corner -> corner.hexes intersect first.land == hexes.toSet() } to hexes[0].sides.single { it in hexes[1].sides }
        }
    }

    /**
     * Hexes shuffled, but where they are given their [terrain], and harbor tokens, and the numbers laid by these [letters] counterclockwise from a corner
     * toward the middle, or where they are [shuffled] too, with no 6 or 8 beside another.
     */
    fun dealt(random: Random, shuffled: Boolean, terrain: Map<Hex, Terrain> = land.zip(first.terrain.values.shuffled(random)).toMap(), letters: List<Int> = this.letters): Island {
        val harbors = first.harbors.keys.zip(first.harbors.values.shuffled(random)).toMap()
        val numbers = if (shuffled) {
            random.laid(terrain, letters)
        } else {
            spiral(land.filter { hex -> hex.beside.count(land::contains) == 3 }.random(random)).filter { terrain.getValue(it).isNumbered }.zip(letters).toMap()
        }

        return Island(terrain, numbers, harbors)
    }

    /** With these hexes [fixed] and the [rest] of the lands shuffled, and the numbers laid by the [letters] as in any game. */
    fun dealt(random: Random, fixed: Map<Hex, Terrain>, rest: List<Terrain>, letters: List<Int> = this.letters): Island =
        dealt(random, shuffled = false, fixed + (land - fixed.keys).zip(rest.shuffled(random)), letters)

    fun isCoast(hex: Hex) = hex.beside.any { it !in land }

    /** The hexes from the one at a corner of the island, counterclockwise along the coast and on around toward the middle. */
    fun spiral(corner: Hex): List<Hex> = buildList {
        val left = land.toMutableSet()
        var hex = corner
        // With the sea on the right
        var way = generateSequence(Hex(1, 0)) { it.turned(1) }.first { hex + it in left && hex + it.turned(5) !in left }

        while (left.remove(hex)) {
            add(hex)
            way = (0..5).map(way::turned).firstOrNull { hex + it in left } ?: way
            hex += way
        }
    }
}

/** What there is to play with, in the base game's box or with the extension's for 5 and 6 players: the island, so many [cards] of each resource and [commodities] of each of those, and the development cards. */
enum class Box(val layout: Layout, private val cards: Int, private val commodities: Int, knights: Int, progress: Int) {
    BASE(
        Layout(
            rows = listOf(3, 4, 5, 4, 3),
            letters = listOf(5, 2, 6, 3, 8, 10, 9, 12, 11, 4, 8, 10, 9, 4, 5, 6, 3, 11),
            hexes = "m10 p2 f9 g12 h6 p4 h10 g9 f11 d f3 m8 f8 m3 g4 p5 h5 g6 p11",
            harbors = listOf(
                Triple(0, 5, null), Triple(1, 0, GRAIN), Triple(6, 0, ORE), Triple(11, 1, null), Triple(15, 2, WOOL),
                Triple(17, 2, null), Triple(16, 3, null), Triple(12, 4, BRICK), Triple(3, 4, LUMBER),
            ),
            starts = mapOf(
                Color.RED to listOf(listOf(1, 4, 0), listOf(8, 12, 7)),
                Color.BLUE to listOf(listOf(14, 15, 18), listOf(13, 16, 12)),
                Color.WHITE to listOf(listOf(10, 11, 15), listOf(3, 8, 4)),
                Color.ORANGE to listOf(listOf(2, 5, 6), listOf(14, 17, 13)),
            ),
        ),
        cards = 19, commodities = 12, knights = 14, progress = 2,
    ),
    EXTENDED(
        Layout(
            rows = listOf(3, 4, 5, 6, 5, 4, 3),
            letters = listOf(2, 5, 4, 6, 3, 9, 8, 11, 11, 10, 6, 3, 8, 4, 8, 10, 11, 12, 10, 5, 4, 9, 5, 9, 12, 3, 2, 6),
            hexes = "h10 p6 d h6 g2 m9 h11 f3 m11 f5 g10 p4 d p5 g4 m6 p3 g8 f12 m10 p2 h4 f11 f8 g3 f9 g5 h9 p12 m8",
            harbors = listOf(
                Triple(0, 5, null), Triple(1, 0, WOOL), Triple(6, 0, null), Triple(17, 1, null), Triple(22, 2, BRICK), Triple(29, 1, WOOL),
                Triple(28, 2, LUMBER), Triple(27, 3, null), Triple(23, 4, GRAIN), Triple(18, 4, null), Triple(7, 4, ORE),
            ),
            starts = mapOf(
                Color.GREEN to listOf(listOf(0, 1), listOf(8, 9, 14)),
                Color.RED to listOf(listOf(3, 7), listOf(13, 19, 14)),
                Color.WHITE to listOf(listOf(6, 11), listOf(9, 10, 15)),
                Color.BLUE to listOf(listOf(17, 22), listOf(15, 16, 21)),
                Color.ORANGE to listOf(listOf(23, 27), listOf(14, 20, 15)),
                Color.BROWN to listOf(listOf(26, 29), listOf(21, 25, 20)),
            ),
        ),
        cards = 24, commodities = 18, knights = 20, progress = 3,
    ),
    ;

    val developments = List(knights) { Print.KNIGHT } + listOf(Print.ROAD_BUILDING, Print.YEAR_OF_PLENTY, Print.MONOPOLY).flatMap { card -> List(progress) { card } } + POINT_CARDS

    /** As many as anyone needs of gold. */
    fun cards(resource: Resource) = if (resource == GOLD) Int.MAX_VALUE else if (resource.isCommodity) commodities else cards

    companion object {
        fun of(players: Int) = if (players > 4) EXTENDED else BASE
    }
}
