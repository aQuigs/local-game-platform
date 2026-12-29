package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.exact.cos
import com.sqftware.gamenight.exact.sin
import com.sqftware.gamenight.table.Hex
import kotlin.math.PI
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** What is printed on a space. */
enum class Ground(val letter: Char, val word: String) {
    PORTAL('P', "Portal"),
    GATE('G', "Gate"),
    KANOHI('K', "Kanohi"),
    TURAGA('T', "Turaga"),
    KEY('Y', "Key"),
    NUI_RAMA('R', "Nui-Rama"),
    NUI_JAGA('J', "Nui-Jaga"),
    MUAKA('M', "Muaka"),
    BLANK('O', "Space"),
    LANDING('L', "Toa landing"),
}

/** A space of a section, so many columns right of its middle and rows down, as it is printed. */
@Serializable
data class Place(val column: Int, val row: Int)

/**
 * The sections of the island in the order of their pictures, each by its rows of spaces from the top: the one in the middle of its top edge, three
 * rows of five, and the one in the middle of its bottom edge. A section's portals lie at the middles of its edges.
 */
enum class Section(val title: String, layout: String) {
    TREN_KROM("Tren Krom Break", "P PRO.P JYKYR P.OMP P"),
    LE_KORO("Le-Koro", "P PROMP ..TK. PY.JP ."),
    FAU("Fau Swamp", "P .OJKP .KYMO .YJOP P"),
    SEA("Open sea", ". ....P ....K ..OMP P"),
    DESERT_COAST("Desert coast", ". ..... .YTK. PRMJP P"),
    JUNGLE_COAST("Jungle coast", "P PJJT. K.... ..... ."),
    JUNGLE_BAY("Jungle bay", "P PJMY. ..T.. ..... ."),
    JUNGLE("Jungle", "P .JRYP YOTOJ .KRK. P"),
    HURA_MAFA("Hura-Mafa River", "P PRY.P YK..O PJMKP P"),
    TA_KORO("Ta-Koro", "P PORO. OMKY. P.R.. P"),
    MOUNTAINS("Mountains", "P PKRJP MKTYM PRJYP P"),
    ONU_KORO("Onu-Koro", ". .TYMP ....K PJKRP P"),
    DESERT("Desert", ". PRTMP .KYY. PJMRP P"),
    MOTARA("Motara Desert", "P POMKP YJTK. PYJOP P"),
    KO_KORO("Ko-Koro", "P .KOOP ..YTR .TMOP P"),
    SANDY_COAST("Sandy coast", "P PMK.. Y.... P.... ."),
    LEVA("Leva Bay", ". ...T. ...YK PRJM. P"),
    NAHO("Naho Bay", "P PROJP .K.Y. PMRY. P"),
    MAKUTA("Makuta's lair", "G G...G ..... G...G G"),
    START("Kumu Islets", "P PKROP ..OO. ..L.. ."),
    ;

    val grounds: Map<Place, Ground> = layout.split(' ').withIndex().flatMap { (row, letters) ->
        letters.mapIndexedNotNull { at, letter ->
            Ground.entries.firstOrNull { it.letter == letter }?.let { Place(if (letters.length == 1) 0 else at - 2, row - 2) to it }
        }
    }.toMap()

    val spots get() = grounds.keys
}

/** Where the Toa all start, on the start's own section, which lies in the middle. */
val landing = Spot(Hex(0, 0), Place(0, 1))

/** How many cells of a board there are from the middle of a section to the middle of each of its edges. */
private const val APOTHEM = 30

/** The six ways from a section to those beside it, clockwise from straight up. */
val ways = listOf(Hex(0, -1), Hex(1, -1), Hex(1, 0), Hex(0, 1), Hex(-1, 1), Hex(-1, 0))

/** Which of those each portal of a section looks out on, as printed. */
private val outward = mapOf(Place(0, -2) to 0, Place(2, -1) to 1, Place(2, 1) to 2, Place(0, 2) to 3, Place(-2, 1) to 4, Place(-2, -1) to 5)

/** A [section] as it lies, turned so many sixths clockwise. */
@Serializable
data class Laid(val section: Section, val turn: Int)

/** A space of the island: [place] on the section at [hex]. */
@Serializable
data class Spot(val hex: Hex, val place: Place)

/** The sections laid so far by where they lie, the start in the middle and the others each beside one as a hex of a grid with straight tops. */
@Serializable
data class Island(val laid: Map<Hex, Laid> = mapOf(Hex(0, 0) to Laid(Section.START, 0))) {
    val spots: List<Spot> get() = laid.flatMap { (hex, it) -> it.section.spots.map { place -> Spot(hex, place) } }

    fun ground(spot: Spot): Ground = laid.getValue(spot.hex).section.grounds.getValue(spot.place)

    /** Of a portal or gate, the way it looks out on. */
    fun way(spot: Spot): Int? = outward[spot.place]?.takeIf { ground(spot).isWay }?.let { (it + laid.getValue(spot.hex).turn) % 6 }

    /** The portal or gate that meets this one, if a section lies beyond it with one. */
    fun across(spot: Spot): Spot? {
        val way = way(spot) ?: return null
        val hex = spot.hex + ways[way]
        val beyond = laid[hex] ?: return null

        return beyond.section.spots.map { Spot(hex, it) }.firstOrNull { way(it) == (way + 3) % 6 }
    }

    /** A portal with nothing laid beyond it yet. */
    fun isOpen(spot: Spot): Boolean = ground(spot) == Ground.PORTAL && laid[beyond(spot)] == null

    /** The spaces one step away: up, down, left or right on its own section, or through a portal to the one that meets it. */
    fun beside(spot: Spot): List<Spot> {
        val (column, row) = spot.place
        val near = listOf(Place(column - 1, row), Place(column + 1, row), Place(column, row - 1), Place(column, row + 1))
        // The landing is printed below the two spaces it joins
        val joined = listOfNotNull(landing.place.takeIf { spot.hex == landing.hex && spot.place == Place(1, 0) }, Place(1, 0).takeIf { spot == landing })

        return (near + joined).filter { it in laid.getValue(spot.hex).section.grounds }.map { Spot(spot.hex, it) } + listOfNotNull(across(spot))
    }

    /** How many steps along the paths each space that they join to [from] is from it. */
    fun steps(from: Spot): Map<Spot, Int> {
        val found = mutableMapOf(from to 0)
        val next = ArrayDeque(listOf(from))
        while (next.isNotEmpty()) {
            val spot = next.removeFirst()
            beside(spot).filter { it !in found }.forEach { found[it] = found.getValue(spot) + 1; next.add(it) }
        }

        return found
    }

    /** Where a section would lie beyond [portal]. */
    fun beyond(portal: Spot): Hex = portal.hex + ways[way(portal)!!]

    /** The turns [section] may lie at beyond [portal], each with a portal or gate of its own meeting it. */
    fun turns(portal: Spot, section: Section): List<Int> {
        val back = (way(portal)!! + 3) % 6

        return section.grounds.filterValues { it.isWay }.keys.map { (back - outward.getValue(it)).mod(6) }.distinct().sorted()
    }

    fun with(hex: Hex, laid: Laid) = copy(laid = this.laid + (hex to laid))

    /**
     * Where the middle of [spot] lies, in cells right of and below the middle of the start, on a board whose sections have [APOTHEM]
     * cells from the middle of each to its edges, as measured on the real ones.
     */
    fun middle(spot: Spot): Pair<Double, Double> {
        val (x, y) = if (spot == landing) LANDED else spot.place.column * ACROSS to spot.place.row * DOWN
        val angle = laid.getValue(spot.hex).turn * PI / 3
        val (left, top) = middle(spot.hex)

        return left + x * cos(angle) - y * sin(angle) to top + x * sin(angle) + y * cos(angle)
    }

    companion object {
        /** How far apart the spaces of a section are, across and down, and where the middle of the landing is. */
        private const val ACROSS = 317.0 / 936 * APOTHEM
        private const val DOWN = 366.0 / 936 * APOTHEM
        private val LANDED = 29.0 / 936 * APOTHEM to 414.0 / 936 * APOTHEM

        fun middle(hex: Hex): Pair<Double, Double> = sqrt(3.0) * APOTHEM * hex.right to APOTHEM * (2.0 * hex.down + hex.right)
    }
}

private val Ground.isWay get() = this == Ground.PORTAL || this == Ground.GATE
