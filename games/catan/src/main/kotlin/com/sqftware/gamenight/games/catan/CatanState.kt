package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.games.catan.Resource.BRICK
import com.sqftware.gamenight.games.catan.Resource.GRAIN
import com.sqftware.gamenight.games.catan.Resource.LUMBER
import com.sqftware.gamenight.games.catan.Resource.ORE
import com.sqftware.gamenight.games.catan.Resource.WOOL
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import com.sqftware.gamenight.table.wonBy
import kotlinx.serialization.Serializable

/** How far a turn has come, or play before the first. */
@Serializable
sealed interface Phase {
    /** Those who are to choose or to give something before anything else happens, if not the mover. */
    val due: Set<Seat> get() = emptySet()

    /** Several seats roll so many [dice] each, in front of them. */
    @Serializable
    sealed interface Contest : Phase {
        val dice: Int

        /** What [seat] last rolled, or nothing if it is yet to, unless it has no part in this. */
        fun rolled(seat: Seat): List<Int>?

        /** How often. */
        fun times(seat: Seat): Int
    }

    /** The seats of the [round] roll for who starts, those [rolling] yet to: each last rolled its [faces], so many [times], and those tied for the highest roll again. */
    @Serializable
    data class Opening(val round: Set<Seat>, val rolling: Set<Seat>, val faces: List<List<Int>>, val times: List<Int>) : SettingUp, Contest {
        override val dice get() = 2

        override fun rolled(seat: Seat) = faces[seat.index]

        override fun times(seat: Seat) = times[seat.index]
    }

    /** Before the first turn. */
    @Serializable
    sealed interface SettingUp : Phase

    /** In the midst of what [then] goes on, or where that is not said, of play. */
    @Serializable
    sealed interface Interim : Phase {
        val then: Phase?
    }

    /** What only one scenario has the mover, or those it is [due] from, in the midst of, with its own rules for that, by which the state it is given is already [past][CatanState.past] it. */
    @Serializable
    sealed interface Aside : Interim {
        override val then: Phase? get() = null

        /** Whether anything may go on a hex. */
        val isOnLand: Boolean get() = false

        /** Where the mover may put a piece. */
        fun spots(state: CatanState): List<Spot> = emptyList()

        /** What else [seat] may do, which the phase waits on. */
        fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = emptyList()

        /** And is told. */
        fun ask(state: CatanState, seat: Seat): String

        /** What [seat], which the phase waits on, is to put on the board, if that is no piece it builds. */
        fun piece(state: CatanState, seat: Seat): Token? = null
    }

    /** The mover places a settlement and then, by that [settlement], a road or a ship, as those [later] do after it, before the [first] takes the first turn. */
    @Serializable
    data class Placing(val first: Seat, val later: List<Seat> = emptyList(), val settlement: Corner? = null) : SettingUp

    /** The mover places a [harbor], of those a new map has none of yet or one it was given. */
    @Serializable
    data class Harboring(val harbor: Resource?, override val then: Phase) : Interim

    /** Its seat rolls, trades and builds, and may play a development card. */
    @Serializable
    data object Playing : Phase

    /** Something is to be seen, and then what comes of it happens by itself. */
    @Serializable
    sealed interface Unfolding : Phase {
        fun next(state: CatanState): CatanState = state.own.unfolded(state)
    }

    /** The dice roll, and what they bring comes once they lie still. */
    @Serializable
    data object Rolled : Unfolding

    /** Everyone with too many cards gives back half, so many [owed] yet by each, after a 7 [toRob] next, or by a card. */
    @Serializable
    data class Discarding(val owed: Map<Seat, Int>, val toRob: Boolean = true) : Phase {
        override val due get() = owed.keys
    }

    /** Each seat in turn from the roller takes so many cards [owed] of its choice, and is told [why]: for gold that a roll brought or that the fog had in the midst of something, or whatever else gives any. */
    @Serializable
    data class Mining(val owed: Map<Seat, Int>, override val then: Phase? = null, val why: String = "for your gold") : Interim {
        override val due get() = owed.keys
    }

    @Serializable
    data object Robbing : Phase

    /** The robber, or the pirate if it [isPirate], stands by several [victims], of whom its mover takes something from one. */
    @Serializable
    data class Stealing(val victims: Set<Seat>, val isPirate: Boolean = false, override val then: Phase? = null) : Interim

    /** The mover takes a card from the [victim] or what else the pirate may, of which they have both. */
    @Serializable
    data class Plundering(val victim: Seat) : Phase

    /** A [card] of progress, if it was one that gave this, lies played until all that it gives is taken. */
    @Serializable
    sealed interface Progress : Phase {
        val card: Print?
    }

    /** So many roads, or ships in place of any. */
    @Serializable
    data class RoadBuilding(val left: Int, override val card: Print? = Print.ROAD_BUILDING) : Progress

    /** So many cards of any kind from the bank. */
    @Serializable
    data class YearOfPlenty(val left: Int) : Progress {
        override val card get() = Print.YEAR_OF_PLENTY
    }

    @Serializable
    data object Monopoly : Progress {
        override val card get() = Print.MONOPOLY
    }
}

/** What a seat builds or buys, as the building costs card has it, and how that is [told]. */
enum class Build(val title: String, val cost: List<Resource>, val points: String, val told: String = "builds a ${title.lowercase()}") {
    ROAD("Road", listOf(BRICK, LUMBER), "0 points"),
    SETTLEMENT("Settlement", listOf(BRICK, LUMBER, WOOL, GRAIN), "1 point"),
    CITY("City", listOf(GRAIN, GRAIN, ORE, ORE, ORE), "2 points"),
    SHIP("Ship", listOf(LUMBER, WOOL), "0 points"),
    DEVELOPMENT("Development card", listOf(WOOL, GRAIN, ORE), "? points"),

    WALL("City wall", listOf(BRICK, BRICK), "0 points"),
    KNIGHT("Knight", listOf(WOOL, ORE), "0 points", told = "recruits a knight"),
    STRONG_KNIGHT("Strong knight", listOf(WOOL, ORE), "0 points", told = "makes a knight strong"),
    MIGHTY_KNIGHT("Mighty knight", listOf(WOOL, ORE), "0 points", told = "makes a knight mighty"),

    /** A road wherever only that will do. */
    BRIDGE("Bridge", listOf(BRICK, BRICK, LUMBER), "0 points"),

    /** Never bought, but placed on a map that has none yet, or as a gift. */
    HARBOR("Harbor", emptyList(), "0 points"),
    MERCHANT("Merchant", emptyList(), "1 point"),
    METROPOLIS("Metropolis", emptyList(), "2 points"),

    /** What Explorers & Pirates has: a settlement on the coast that ships load at, a ship that comes and goes, and whoever sails with it. */
    HARBOR_SETTLEMENT("Harbor settlement", listOf(GRAIN, GRAIN, ORE, ORE), "2 points"),
    VESSEL("Ship", listOf(LUMBER, WOOL), "0 points"),
    SETTLER("Settler", listOf(BRICK, LUMBER, WOOL, GRAIN), "0 points"),
    CREW("Crew", listOf(WOOL, ORE), "0 points"),

    /** A knight that rides along paths, which only a card gives. */
    RIDER("Knight", emptyList(), "0 points", told = "places a knight"),
    ;

    /** What it is once it lies on the board. */
    val laid get() = if (this == BRIDGE) ROAD else this
}

/** A road or a ship, whichever its [build] is, of a [seat], lying sideways while it [isDamaged]. */
@Serializable
data class Laid(val seat: Seat, val build: Build, val isDamaged: Boolean = false)

/**
 * Of a [seat], which may be past those at the table, with so many [chits] under it, each worth a point. A city that has fallen is a
 * settlement, and where its seat has no more of those to put there, it [isToppled]: the city on its side, which is the next to be a city again.
 */
@Serializable
data class Building(val seat: Seat, val isCity: Boolean = false, val chits: Int = 0, val isToppled: Boolean = false) {
    val points get() = chits + if (isCity) 2 else 1
}

val POINT_CARDS = setOf(Print.LIBRARY, Print.MARKET, Print.CHAPEL, Print.GREAT_HALL, Print.UNIVERSITY)

/** The victory point cards of the wagons' deck, which has none of those. */
val CRAFTS = setOf(Print.TOOLMAKING, Print.GLASSMAKING, Print.QUARRY)

internal val Print.isPoint get() = this in POINT_CARDS || this in CRAFTS

/** The colors of the seats in turn, of which fewer players leave out the first: brown and green come with the extension, and three leave out red. */
internal val COLORS = listOf(Color.BROWN, Color.GREEN, Color.RED, Color.BLUE, Color.WHITE, Color.ORANGE)

@Serializable
data class CatanState(
    val scenario: Scenario,
    val island: Island,
    /** The color of each seat's pieces. */
    val colors: List<Color>,
    /** The cards for the most of something, each worth 2 points while a seat has it. */
    val awards: List<Print> = scenario.awards,
    val isFriendly: Boolean,
    /** Whether, with 5 or 6 players, everyone builds after each turn, rather than one of them trading with the bank and building. */
    val allBuild: Boolean,
    /** Feeds each roll and theft, and moves on with every use. */
    val seed: Long,
    /** Who moves, which may be in the turn of the [roller]. */
    val turn: Seat,
    /** The seat in whose turn the mover has a part, if this is not its own. */
    val partIn: Seat? = null,
    val phase: Phase,
    /** Where a first tap has aimed, at a place among so many that a piece goes there only by a second. */
    val aimed: PileId? = null,
    /** Where the robber is, if it is not beside the board and there is one. */
    val robber: Hex?,
    /** Where the pirate is, if there is one: no ship is put beside it or moved from there. */
    val pirate: Hex? = null,
    /** The resource cards of each seat, in order, with its gold last, and what it has set out to trade or give back. */
    val hands: List<List<Resource>>,
    val setOut: List<List<Resource>> = hands.map { emptyList() },
    val trade: Trade = Trade(),
    /** How many cards the mover has bought with gold in its part, and sold for a gold each. */
    val purchases: Int = 0,
    val sales: Int = 0,
    /** The development cards yet to be bought, the next first, and those each seat holds, in the order it bought them. */
    val deck: List<Print>,
    val held: List<List<Print>> = hands.map { emptyList() },
    /** How many of those the mover holds it bought this turn, the last of them, which it may not play yet. */
    val bought: Int = 0,
    val hasRolled: Boolean = false,
    val hasPlayed: Boolean = false,
    val knights: List<Int> = hands.map { 0 },
    val buildings: Map<Corner, Building> = emptyMap(),
    val routes: Map<Side, Laid> = emptyMap(),
    /** Where the mover has built ships this turn, which it may not move yet, and whether it has moved one, which it may once. */
    val launched: Set<Side> = emptySet(),
    val hasSailed: Boolean = false,
    val longest: Seat? = null,
    val largest: Seat? = null,
    val harbormaster: Seat? = null,
    /** What takes the place of a roll, if dice don't. */
    val events: Events? = null,
    /** What two players have besides, who have two colors more on the board. */
    val duel: Duel? = null,
    val dice: List<Int> = emptyList(),
    val rolls: Int = 0,
    val notice: Notice? = null,
    val own: Own = Plain,
    /** Who wins, as all the others have resigned. */
    val resignedTo: Seat? = null,
) {
    // Kept, since the choices and the view of every seat ask for them
    internal val spots: List<Spot> by lazy { openSpots() }
    internal val tray: Tray by lazy { openTray() }
    internal val sailings: Map<Side, List<Side>> by lazy { openSailings() }
    internal val board: List<PileView> by lazy { openBoard() }

    /** Everywhere that the mover may put or move something. */
    internal val reach: Set<PileId> by lazy { spots.mapTo(mutableSetOf()) { it.to } + sailings.values.flatten().map(Piles::ship) + own.reach(this) }

    /** How the game has ended, once it has. */
    val ending: Ending? by lazy {
        (resignedTo ?: winner)?.let { Ending(wonBy(setOf(it), seats.size)!!, Notice(own.won(this, it) ?: "wins the game", it)) } ?: own.ended(this)
    }

    val seats get() = seats(hands.size)

    /** The seats but the mover's. */
    val others get() = seats - turn

    val box get() = Box.of(hands.size)

    fun color(seat: Seat) = colors[seat.index]

    /** Whose turn it is, though another may move in it. */
    val roller get() = partIn ?: turn

    /** What goes on, or was going on before what is to be seen to first. */
    val underWay get() = generateSequence(phase) { (it as? Phase.Interim)?.then }.last()

    /** What the lands go by. */
    val roll get() = events?.event?.number ?: dice.take(2).sum()

    val winning get() = scenario.winning(awards)

    /** Whether everyone's first settlements are there, and turns have begun. */
    val isSetUp get() = underWay !is Phase.SettingUp

    /** Once the phase is over, so that what it came in the midst of goes on, or else play. */
    val past get() = copy(phase = (phase as? Phase.Interim)?.then ?: Phase.Playing)

    /** Whether the phase waits on [seat]. */
    fun isUpTo(seat: Seat) = seat in phase.due.ifEmpty { setOf(turn) }

    /** Whether the mover may do no more than build, and cannot win, as it is not its turn. */
    val onlyBuilds get() = partIn != null && allBuild

    fun hand(seat: Seat) = hands[seat.index]

    /** How much gold each seat has, set out or not. */
    val gold: List<Int> by lazy { seats.map { (hand(it) + setOutBy(it)).gold } }

    fun gold(seat: Seat) = gold[seat.index]

    fun setOutBy(seat: Seat) = setOut[seat.index]

    fun heldBy(seat: Seat) = held[seat.index]

    /** What the bank has left of [resource]: all that no seat holds or has set out. */
    fun bank(resource: Resource) = box.cards(resource) - hands.sumOf { it.count(resource::equals) } - setOut.sumOf { it.count(resource::equals) }

    /** What [seat] has built that counts, as nothing conquered does. */
    fun counting(seat: Seat) = buildings.filter { (corner, building) -> building.seat == seat && !isConquered(corner) }

    fun publicPoints(seat: Seat) = counting(seat).values.sumOf { it.points } + 2 * listOf(longest, largest, harbormaster).count { it == seat } + own.points(this, seat)

    fun points(seat: Seat) = publicPoints(seat) + heldBy(seat).count { it.isPoint }

    /** Whoever has what it takes to win on their own turn, which a seat that came to it on another's has once its own comes, and of two who share a turn, the one who rolled. */
    val winner: Seat? get() = if (onlyBuilds) null else listOf(roller, turn).firstOrNull { own.won(this, it) != null }

    val isOver get() = ending != null

    /** Everyone from whoever's turn it is on. */
    val fromRoller get() = inTurnFrom(roller)

    /** Everyone in turn, from [first] on. */
    fun inTurnFrom(first: Seat) = listOf(first) + (seats - first).inTurnAfter(first)

    /** Its settlements, or its cities, by where they stand. */
    fun built(seat: Seat, isCity: Boolean) = buildings.filterValues { it.seat == seat && it.isCity == isCity }

    /** How many of [build] [seat] has yet to put on the board, of 15 roads, 15 ships, 3 bridges, 5 settlements, 4 cities, 3 walls, 2 knights of each strength and 6 that ride, or of 3 ships, 2 settlers and 9 crews to explore with, or can still buy. */
    fun left(seat: Seat, build: Build) = when (build) {
        Build.ROAD, Build.SHIP, Build.BRIDGE -> (if (build == Build.BRIDGE) 3 else 15) - routes.count { (side, laid) -> laid.seat == seat && pieceOn(side, laid.build) == build } - own.used(this, seat, build)
        Build.SETTLEMENT -> 5 - built(seat, isCity = false).count { !it.value.isToppled } - own.used(this, seat, build)
        Build.CITY, Build.HARBOR_SETTLEMENT -> 4 - built(seat, isCity = true).size
        Build.DEVELOPMENT -> deck.size
        Build.WALL, Build.VESSEL -> 3 - own.used(this, seat, build)
        Build.KNIGHT, Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT, Build.SETTLER -> 2 - own.used(this, seat, build)
        Build.CREW -> 9 - own.used(this, seat, build)
        Build.RIDER -> 6 - own.used(this, seat, build)
        Build.HARBOR, Build.MERCHANT, Build.METROPOLIS -> 1
    }

    /** With [seat]'s [cards] in place of what it had, in order. */
    fun holding(seat: Seat, cards: List<Resource>) = copy(hands = hands.with(seat, cards.sorted()))

    /** With [cards] more in [seat]'s. */
    fun gaining(seat: Seat, cards: List<Resource>) = holding(seat, hand(seat) + cards)

    /** With [cards] of [seat]'s in the hand of the mover, or of whoever else they go [to]. */
    fun giving(seat: Seat, cards: List<Resource>, to: Seat = turn) = holding(seat, hand(seat).without(cards)).gaining(to, cards)

    /** With [more] said of the last move. */
    fun telling(more: String) = copy(notice = notice?.run { copy(text = "$text and $more") })

    fun paid(cost: List<Resource>) = holding(turn, hand(turn).without(cost))

    /** With a development [card] more for the mover, as one it has just bought. */
    fun drawing(card: Print) = copy(held = held.with(turn, heldBy(turn) + card), bought = bought + 1)

    /** The next of those yet to be bought. */
    fun drawing() = drawing(deck.first()).copy(deck = deck.drop(1))

    /** Without the card at [at] of those that [seat] holds. */
    fun parting(seat: Seat, at: Int) = copy(held = held.with(seat, heldBy(seat).filterIndexed { index, _ -> index != at }))

    /** The seat whose turn is next, which wins at once if it has the points, or before that any that has a part in this one. */
    fun turnOver(): CatanState {
        val over = withdrawn().copy(phase = Phase.Playing, purchases = 0, sales = 0, hasPlayed = false, bought = 0, launched = emptySet(), hasSailed = false, duel = duel?.over)

        return follower?.let { over.copy(turn = it, partIn = roller) } ?: over.copy(turn = roller.after(hands.size), partIn = null, hasRolled = false)
    }

    /** Who plays after the roller in its turn, the third to its left, where 5 or 6 players are paired. */
    val paired: Seat? get() = roller.after(hands.size, steps = 3).takeIf { box == Box.EXTENDED && !allBuild }

    /** Who plays after the mover in the same turn: whoever the roller is paired with, or the next with as many cards as the least there is to build takes. */
    val follower: Seat? get() = if (allBuild) seats.inTurnAfter(turn).takeWhile { it != roller }.firstOrNull { hand(it).cards.size >= own.leastCost } else paired.takeIf { partIn == null }

    /** Whether [seat], which is not to move now, next does in a turn of its own, which starts with a roll, rather than in another's. */
    fun rollsNext(seat: Seat) = when {
        box == Box.BASE -> true
        allBuild -> partIn != null && seat == roller.after(hands.size)
        else -> seat in seats.inTurnAfter(roller).takeWhile { it != paired }
    }

    /** The empty corners with nothing built beside them. */
    val freeCorners: List<Corner> get() = island.corners.filter { corner -> isEmpty(corner) && corner.beside.none { it in buildings } }

    fun isEmpty(corner: Corner) = corner !in buildings && own.holder(corner) == null

    /** Whether what is built there counts for nothing for now, as all the land around it is [conquered][Own.conquered]. */
    fun isConquered(corner: Corner) = own.conquered.isNotEmpty() && corner.hexes.filter(island.land::contains).all(own.conquered::contains)

    /** Where the mover may build a city, a toppled one first, or a harbor settlement, which is on the coast. */
    val cityCorners: Set<Corner> get() = built(turn, isCity = false).let { all -> all.filterValues { it.isToppled }.ifEmpty { all } }.keys.filterNotTo(mutableSetOf()) { isConquered(it) || scenario.city == Build.HARBOR_SETTLEMENT && island.isInland(it) }

    /** Any of them will do for a settlement while everyone sets up, at home. */
    val startCorners: List<Corner> get() = freeCorners.filter { corner -> corner !in own.closed && corner.hexes.any { it in island.start } }

    /** Where [seat] may build a settlement after that: on one of its roads that isn't damaged, or where one of its ships lands. */
    fun settlementCorners(seat: Seat) = freeCorners.filter { corner -> isOpen(corner.hexes, seat) && island.sidesAt(corner).any { side -> routes[side]?.let { it.seat == seat && !it.isDamaged } == true } && (corner.hexes.any(island.open::contains) || corner == own.foothold(seat)) }

    /** Whether [seat] may build beside all of these [hexes]. */
    fun isOpen(hexes: Collection<Hex>, seat: Seat) = hexes.none { own.isShut(this, seat, it) }
}
