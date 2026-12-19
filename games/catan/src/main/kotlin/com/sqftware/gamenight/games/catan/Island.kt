package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.capitalized
import kotlin.random.Random

enum class Resource {
    BRICK, LUMBER, WOOL, GRAIN, ORE;

    val card = PrintedCard(Print.valueOf(name))
    val word get() = card.print.word
}

/** What a hex is, in the order of its pictures, with the letter it is written by, what it yields and how many the box has. */
enum class Terrain(val letter: Char, val resource: Resource?, val count: Int) {
    FOREST('f', LUMBER, 4),
    PASTURE('p', WOOL, 4),
    FIELDS('g', GRAIN, 4),
    HILLS('h', BRICK, 3),
    MOUNTAINS('m', ORE, 3),
    DESERT('d', null, 1),
    ;

    val title = capitalized(name)
}

/** Where hexes meet, so many half widths of a hex right of the middle of the island and quarter heights down. */
data class Corner(val x: Int, val y: Int)

/** The edge between two corners. */
data class Side(val ends: Set<Corner>) {
    // Kept, since the roads and the piles' names are looked up by it all the time
    private val hash = ends.hashCode()

    override fun hashCode() = hash
}

private val AROUND = listOf(0 to -2, 1 to -1, 1 to 1, 0 to 2, -1 to 1, -1 to -1)

/** Its six corners, clockwise from its top, as a hex stands with its sides upright. */
val Hex.corners: List<Corner> get() = AROUND.map { (x, y) -> Corner(across + x, 3 * down + y) }

/** Its six sides, clockwise from its upper right. */
val Hex.sides: List<Side> get() = (corners + corners.first()).zipWithNext { one, other -> Side(setOf(one, other)) }

/** The hexes of the island, in rows of 3, 4, 5, 4 and 3 from the top left. */
val land: List<Hex> = (-2..2).flatMap { down -> (-2..2).map { Hex(it, down) } }.filter { it.distance <= 2 }

val allCorners: Set<Corner> = land.flatMapTo(linkedSetOf()) { it.corners }
val allSides: Set<Side> = land.flatMapTo(linkedSetOf()) { it.sides }

private val sidesAt = allCorners.associateWith { corner -> allSides.filter { corner in it.ends } }
private val besideAt = sidesAt.mapValues { (corner, sides) -> sides.map { it.other(corner) } }
private val hexesAt = allCorners.associateWith { corner -> land.filter { corner in it.corners } }

val Corner.sides: List<Side> get() = sidesAt.getValue(this)
val Corner.hexes: List<Hex> get() = hexesAt.getValue(this)
val Corner.beside: List<Corner> get() = besideAt.getValue(this)

fun Side.other(end: Corner): Corner = (ends - end).single()

/** The harbors printed on the frame, clockwise from the top left, by the hex whose coast each is on and which of its sides, with what each trades on the beginner map. */
private val PRINTED: Map<Side, Resource?> = listOf(0 to 5, 1 to 0, 6 to 0, 11 to 1, 15 to 2, 17 to 2, 16 to 3, 12 to 4, 3 to 4)
    .map { (hex, side) -> land[hex].sides[side] }.zip(listOf(null, GRAIN, ORE, null, WOOL, null, null, BRICK, LUMBER)).toMap()

private const val BEGINNER = "m10 p2 f9 g12 h6 p4 h10 g9 f11 d f3 m8 f8 m3 g4 p5 h5 g6 p11"

/** The number tokens by their letters from A to R. */
private val LETTERS = listOf(5, 2, 6, 3, 8, 10, 9, 12, 11, 4, 8, 10, 9, 4, 5, 6, 3, 11)

private val RED_NUMBERS = setOf(6, 8)

/** Each color's settlements on the beginner map, each by the hexes around it, of which its road lies between the first two. The second pays its starting cards. */
private val STARTS = mapOf(
    Dye.RED to listOf(listOf(1, 4, 0), listOf(8, 12, 7)),
    Dye.BLUE to listOf(listOf(14, 15, 18), listOf(13, 16, 12)),
    Dye.WHITE to listOf(listOf(10, 11, 15), listOf(3, 8, 4)),
    Dye.ORANGE to listOf(listOf(2, 5, 6), listOf(14, 17, 13)),
)

/** The hexes [far] from the middle, counterclockwise from the corner of the island that is so many sixths of a turn [from] its upper left. */
private fun ring(far: Int, from: Int) = (from until from + 6).flatMap { turn -> (0 until far).map { Hex(-it, it - far).turned(turn) } }

/** What each hex is, the number on each but the desert, and what each harbor trades: a resource 2:1, or with none any 3:1. */
data class Island(val terrain: Map<Hex, Terrain>, val numbers: Map<Hex, Int>, val harbors: Map<Side, Resource?>) {
    val desert: Hex get() = terrain.entries.first { it.value == Terrain.DESERT }.key

    /** What each hex around [corner] yields. */
    fun yields(corner: Corner): List<Resource> = corner.hexes.mapNotNull { terrain.getValue(it).resource }

    companion object {
        val beginner: Island = BEGINNER.split(' ').let { hexes ->
            Island(land.zip(hexes) { hex, it -> hex to Terrain.entries.first { terrain -> terrain.letter == it[0] } }.toMap(), land.zip(hexes).mapNotNull { (hex, it) -> it.drop(1).toIntOrNull()?.let { hex to it } }.toMap(), PRINTED)
        }

        /**
         * Hexes and harbor tokens shuffled, and the numbers laid by their letters counterclockwise from a corner toward the middle, or where they are
         * [shuffled] too, with no 6 or 8 beside another.
         */
        fun dealt(random: Random, shuffled: Boolean): Island {
            val terrain = land.zip(Terrain.entries.flatMap { terrain -> List(terrain.count) { terrain } }.shuffled(random)).toMap()
            val harbors = PRINTED.keys.zip(PRINTED.values.shuffled(random)).toMap()
            val numbered = land.filter { terrain[it] != Terrain.DESERT }
            val numbers = if (shuffled) {
                generateSequence { numbered.zip(LETTERS.shuffled(random)).toMap() }.first { numbers -> numbers.none { (hex, number) -> number in RED_NUMBERS && hex.beside.any { numbers[it] in RED_NUMBERS } } }
            } else {
                random.nextInt(6).let { corner -> ring(2, corner) + ring(1, corner) + Hex(0, 0) }.filter { it in numbered }.zip(LETTERS).toMap()
            }

            return Island(terrain, numbers, harbors)
        }

        /** Each color's settlements and their roads on the beginner map. */
        val starts: Map<Dye, List<Pair<Corner, Side>>> = STARTS.mapValues { (_, starts) -> starts.map { hexes -> meeting(hexes).single() to Side(meeting(hexes.take(2))) } }

        private fun meeting(hexes: List<Int>): Set<Corner> = hexes.map { land[it].corners.toSet() }.reduce(Set<Corner>::intersect)
    }
}
