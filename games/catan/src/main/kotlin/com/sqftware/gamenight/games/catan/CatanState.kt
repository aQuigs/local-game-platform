package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without

/** How far a turn has come, or play before the first. */
sealed interface Phase {
    /** The seats of the [round] roll for who starts, those [rolling] yet to: each last rolled its [faces], so many [times], and those tied for the highest roll again. */
    data class Opening(val round: Set<Seat>, val rolling: Set<Seat>, val faces: List<List<Int>>, val times: List<Int>) : Phase

    /**
     * Each seat in turn from the [first] places a settlement and a road beside it, and then each again the other way around: the [settlement] waiting for
     * its road, or before that the corner [aimed] at by a first tap.
     */
    data class Placing(val first: Seat, val settlement: Corner? = null, val aimed: Corner? = null) : Phase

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
    sealed class Progress(val card: Print) : Phase

    data class RoadBuilding(val left: Int) : Progress(Print.ROAD_BUILDING)

    data class YearOfPlenty(val left: Int) : Progress(Print.YEAR_OF_PLENTY)

    data object Monopoly : Progress(Print.MONOPOLY)
}

/** What a seat builds or buys, as the building costs card has it, the pieces by their places in its supply. */
enum class Build(val title: String, val cost: List<Resource>, val points: String) {
    ROAD("Road", listOf(BRICK, LUMBER), "0 points"),
    SETTLEMENT("Settlement", listOf(BRICK, LUMBER, WOOL, GRAIN), "1 point"),
    CITY("City", listOf(GRAIN, GRAIN, ORE, ORE, ORE), "2 points"),
    DEVELOPMENT("Development card", listOf(WOOL, GRAIN, ORE), "? points"),
}

/** Of a [seat], or of the color that sits out a first game for 5 players. */
data class Building(val seat: Seat?, val isCity: Boolean = false)

const val WINNING = 10

val POINT_CARDS = setOf(Print.LIBRARY, Print.MARKET, Print.CHAPEL, Print.GREAT_HALL, Print.UNIVERSITY)

/** The colors of the seats in turn, of which fewer players leave out the first: brown and green come with the extension, and three leave out red. */
internal val COLORS = listOf(Color.BROWN, Color.GREEN, Color.RED, Color.BLUE, Color.WHITE, Color.ORANGE)

/** What the mover does in the turn of the [roller], who is done, before those who come [next] do likewise. */
data class Part(val roller: Seat, val next: List<Seat>)

data class CatanState(
    val island: Island,
    /** The color of each seat's pieces. */
    val colors: List<Color>,
    val isFriendly: Boolean,
    /** Whether 5 or 6 players all build after each turn, rather than one of them trading with the bank and building. */
    val allBuild: Boolean,
    /** Feeds each roll and theft, and moves on with every use. */
    val seed: Long,
    val turn: Seat,
    /** What the mover does in another seat's turn, if this is not its own. */
    val part: Part? = null,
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

    val box get() = Box.of(hands.size)

    fun color(seat: Seat?) = seat?.let { colors[it.index] } ?: (COLORS - colors).single()

    /** Whose turn it is, though another may move in it. */
    val roller get() = part?.roller ?: turn

    /** Whether the mover may do no more than build, and cannot win, as it is not its turn. */
    val onlyBuilds get() = part != null && allBuild

    fun hand(seat: Seat) = hands[seat.index]

    fun setOutBy(seat: Seat) = setOut[seat.index]

    fun heldBy(seat: Seat) = held[seat.index]

    /** What the bank has left of [resource]: all that no seat holds or has set out. */
    fun bank(resource: Resource) = box.cards - hands.sumOf { it.count(resource::equals) } - setOut.sumOf { it.count(resource::equals) }

    fun publicPoints(seat: Seat) = buildings.values.sumOf { if (it.seat != seat) 0 else if (it.isCity) 2 else 1 } + 2 * listOf(longest, largest).count { it == seat }

    fun points(seat: Seat) = publicPoints(seat) + heldBy(seat).count { it in POINT_CARDS }

    /** Whoever has 10 points on their own turn, which a seat that reached them on another's has once its own comes, and of two who share a turn, the one who rolled. */
    val winner: Seat? get() = if (onlyBuilds) null else listOf(roller, turn).firstOrNull { points(it) >= WINNING }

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

    /** The seat whose turn is next, which wins at once if it has the points, or before that any that have a part in this one. */
    fun turnOver(): CatanState {
        val next = part?.next ?: withParts
        val over = withdrawn().copy(phase = Phase.Playing, hasPlayed = false, bought = 0)

        return if (next.isEmpty()) over.copy(turn = roller.after(hands.size), part = null, hasRolled = false) else over.copy(turn = next.first(), part = Part(roller, next.drop(1)))
    }

    /** Who plays after the roller in its turn, the third to its left, where 5 or 6 players are paired. */
    val paired: Seat? get() = roller.after(hands.size, steps = 3).takeIf { box == Box.EXTENDED && !allBuild }

    /** Whether [seat], once this is over for it, next moves in a turn of its own, which starts with a roll, rather than in another's. */
    fun rollsNext(seat: Seat): Boolean {
        val turnsAway = (seat.index - roller.index).mod(hands.size)

        return when {
            box == Box.BASE -> true
            allBuild -> turnsAway == 1 && part != null && seat !in part.next
            else -> turnsAway in 1..2
        }
    }

    /** Who plays after the mover in its turn: with 5 or 6 players, whoever it is paired with, or everyone with the 2 cards that the least there is to build takes. */
    private val withParts: List<Seat> get() = if (box == Box.EXTENDED && allBuild) (seats - turn).inTurnAfter(turn).filter { hand(it).size >= 2 } else listOfNotNull(paired)

    /** The empty corners with nothing built beside them, any of which will do for a settlement while the island is set up. */
    val freeCorners: List<Corner> get() = island.corners.filter { corner -> corner !in buildings && corner.beside.none { it in buildings } }

    /** Where [seat] may build a settlement after that: on one of its roads. */
    fun settlementCorners(seat: Seat) = freeCorners.filter { corner -> corner.sides.any { roads[it] == seat } }
}
