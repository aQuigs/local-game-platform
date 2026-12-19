package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without

/** How far a turn has come, or play before the first. */
sealed interface Phase {
    /** The seats of the [round] roll for who starts, those [rolling] yet to: each last rolled its [faces], so many [times], and those tied for the highest roll again. */
    data class Opening(val round: Set<Seat>, val rolling: Set<Seat>, val faces: List<List<Int>>, val times: List<Int>) : Phase

    /**
     * Each seat in turn from the [first] places a settlement and a road beside it, and then each again the other way around, [placed] of those so far: the
     * [settlement] waiting for its road, or before that the corner [aimed] at by a first tap.
     */
    data class Placing(val first: Seat, val placed: Int = 0, val settlement: Corner? = null, val aimed: Corner? = null) : Phase

    /** Its seat rolls, trades and builds, and may play a development card. */
    data object Playing : Phase

    /** The dice roll, and what they bring comes once they lie still. */
    data object Rolled : Phase

    /** After a 7, those with more than 7 cards give back half, so many [owed] yet by each. */
    data class Discarding(val owed: Map<Seat, Int>) : Phase

    data object Robbing : Phase

    /** The robber stands by several [victims], of whom its mover takes a card from one. */
    data class Stealing(val victims: Set<Seat>) : Phase

    /** A card of progress lies played until all that it gives is taken. */
    sealed interface Progress : Phase {
        val card: Print
    }

    data class RoadBuilding(val left: Int) : Progress {
        override val card get() = Print.ROAD_BUILDING
    }

    data class YearOfPlenty(val left: Int) : Progress {
        override val card get() = Print.YEAR_OF_PLENTY
    }

    data object Monopoly : Progress {
        override val card get() = Print.MONOPOLY
    }
}

/** What a seat builds or buys, as the building costs card has it, the pieces by their places in its supply. */
enum class Build(val title: String, val cost: List<Resource>, val points: String) {
    ROAD("Road", listOf(BRICK, LUMBER), "0 points"),
    SETTLEMENT("Settlement", listOf(BRICK, LUMBER, WOOL, GRAIN), "1 point"),
    CITY("City", listOf(GRAIN, GRAIN, ORE, ORE, ORE), "2 points"),
    DEVELOPMENT("Development card", listOf(WOOL, GRAIN, ORE), "? points"),
}

data class Building(val seat: Seat, val isCity: Boolean = false)

/** Of each resource. */
const val CARDS = 19
const val WINNING = 10

val POINT_CARDS = setOf(Print.LIBRARY, Print.MARKET, Print.CHAPEL, Print.GREAT_HALL, Print.UNIVERSITY)

val DEVELOPMENT_CARDS = List(14) { Print.KNIGHT } + listOf(Print.ROAD_BUILDING, Print.YEAR_OF_PLENTY, Print.MONOPOLY).flatMap { listOf(it, it) } + POINT_CARDS

/** The colors of the pieces of each seat in turn: three players leave out red. */
internal val COLORS = listOf(Dye.RED, Dye.BLUE, Dye.WHITE, Dye.ORANGE)

data class CatanState(
    val island: Island,
    val isFriendly: Boolean,
    /** Feeds each roll and theft, and moves on with every use. */
    val seed: Long,
    val turn: Seat,
    val phase: Phase,
    val robber: Hex,
    /** The resource cards of each seat, in order, and those it has set out to trade or give back. */
    val hands: List<List<Resource>>,
    val setOut: List<List<Resource>> = hands.map { emptyList() },
    val trade: Trade = Trade(),
    /** The development cards yet to be bought, the next first, and those each seat holds, in the order it bought them. */
    val deck: List<Print>,
    val held: List<List<Print>> = hands.map { emptyList() },
    /** How many of those the mover holds it bought this turn, the last of them, which it may not play yet. */
    val bought: Int = 0,
    val hasRolled: Boolean = false,
    val hasPlayed: Boolean = false,
    val knights: List<Int> = hands.map { 0 },
    val buildings: Map<Corner, Building> = emptyMap(),
    val roads: Map<Side, Seat> = emptyMap(),
    val longest: Seat? = null,
    val largest: Seat? = null,
    val dice: List<Int> = emptyList(),
    val rolls: Int = 0,
    val notice: Notice? = null,
) {
    val seats get() = seats(hands.size)

    fun color(seat: Seat) = COLORS.takeLast(hands.size)[seat.index]

    fun hand(seat: Seat) = hands[seat.index]

    fun setOutBy(seat: Seat) = setOut[seat.index]

    fun heldBy(seat: Seat) = held[seat.index]

    /** What the bank has left of [resource]: all that no seat holds or has set out. */
    fun bank(resource: Resource) = CARDS - hands.sumOf { it.count(resource::equals) } - setOut.sumOf { it.count(resource::equals) }

    fun publicPoints(seat: Seat) = buildings.values.sumOf { if (it.seat != seat) 0 else if (it.isCity) 2 else 1 } + 2 * listOf(longest, largest).count { it == seat }

    fun points(seat: Seat) = publicPoints(seat) + heldBy(seat).count { it in POINT_CARDS }

    /** Whoever has 10 points on their own turn, which a seat that reached them on another's has once its own comes. */
    val winner: Seat? get() = turn.takeIf { phase !is Phase.Opening && points(it) >= WINNING }

    /** How many of [build] [seat] has yet to put on the island, of 15 roads, 5 settlements and 4 cities, or can still buy. */
    fun left(seat: Seat, build: Build) = when (build) {
        Build.ROAD -> 15 - roads.values.count { it == seat }
        Build.SETTLEMENT -> 5 - buildings.values.count { it == Building(seat) }
        Build.CITY -> 4 - buildings.values.count { it == Building(seat, isCity = true) }
        Build.DEVELOPMENT -> deck.size
    }

    /** With [seat]'s [cards] in place of what it had, in order. */
    fun holding(seat: Seat, cards: List<Resource>) = copy(hands = hands.with(seat, cards.sorted()))

    fun paid(build: Build) = holding(turn, hand(turn).without(build.cost))

    /** The seat whose turn is next, which wins at once if it has the points. */
    fun turnOver() = withdrawn().copy(turn = turn.after(hands.size), phase = Phase.Playing, hasRolled = false, hasPlayed = false, bought = 0)

    /** Where [seat] may build a settlement: an empty corner with none beside it, and once the island is set up, on one of its roads. */
    fun settlementCorners(seat: Seat, isSetUp: Boolean = true) = allCorners.filter { corner ->
        corner !in buildings && corner.beside.none { it in buildings } && (!isSetUp || corner.sides.any { roads[it] == seat })
    }
}
