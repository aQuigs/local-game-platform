package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** How much room there is in a ship, as in the basin of a harbor settlement, and how many ships there is along a side of a hex. */
private const val ROOM = 2
private const val ABREAST = 2

/** What a building by a gold field gets when that yields, and what a find brings that there is no card of. */
internal val GOLD_FOUND = List(2) { Resource.GOLD }

/** What a ship carries, which takes so much [room]: what a seat [builds][build], and what the council wants for a [mission]. */
enum class Cargo(val word: String, val room: Int, val build: Build? = null, val mission: Mission? = null) {
    SETTLER("settler", 2, Build.SETTLER),
    CREW("crew", 1, Build.CREW),
    HAUL("fish haul", 2, mission = Mission.FISH),
    SACK("spice sack", 1, mission = Mission.SPICES),
}

internal val List<Cargo>.room get() = ROOM - sumOf { it.room }

/** What of it the council wants. */
internal val List<Cargo>.goods get() = filter { it.mission != null }

/** Such as "a crew and a spice sack". */
internal val List<Cargo>.told get() = groupingBy { it.word }.eachCount().map { (what, count) -> if (count == 1) "a $what" else "$count ${what}s" }.listed()

/** A ship of a [seat], which lies along the side it is [at], with what is in its [hold]. */
@Serializable
data class Vessel(val seat: Seat, val at: Side, val hold: List<Cargo> = emptyList())

/** Pirates on a gold field, whom three [crews] capture, each named by its seat. Those left once it [isCaptured] wait there for a ship. */
@Serializable
data class Lair(val crews: List<Seat> = emptyList(), val isCaptured: Boolean = false) {
    val isBeset get() = !isCaptured && crews.size == CREWS

    companion object {
        const val CREWS = 3
    }
}

/** The pirate ship of a [seat], which is on a hex at sea, and which the others pay to pass. */
@Serializable
data class Raider(val seat: Seat, val at: Hex)

/** Where a fish haul comes once a die shows its [number], unless it has one or a pirate ship is there. */
@Serializable
data class Shoal(val number: Int, val hasHaul: Boolean = false)

/** What friends of a village can do: move each ship a point farther, sell a card for a gold once a turn, or drive a pirate ship off with another number of the die too. */
enum class Boon(val told: String, val drivesOff: Int? = null) { VOYAGE("Swift Voyage"), GOLD("Fast Gold"), FIVE("Pirate Bonus 5", 5), FOUR("Pirate Bonus 4", 4) }

/** A village in the jungle, whose friends are those who have left a crew there for good, each for a spice sack. */
@Serializable
data class SpiceVillage(val boon: Boon, val friends: Set<Seat> = emptySet())

/** What the council wants done, how many [points] each step of it is worth in all, and what whoever is farthest is called on its [card]. */
enum class Mission(val title: String, val card: String, val points: List<Int>) {
    LAIRS("Pirate Lairs", "Greatest Pirate Scourge", listOf(0, 1, 1, 2, 2, 2, 3, 3)),
    FISH("Fish for Catan", "Best Fisher", listOf(0, 1, 1, 2, 2, 2, 3, 3)),
    SPICES("Spices for Catan", "Best Spice Merchant", listOf(0, 1, 1, 2, 2, 3, 3)),
}

/** How many [steps] each seat has come, and the [first] to have come so far as nobody has passed yet, who has its card. */
@Serializable
data class Track(val steps: List<Int>, val first: Seat? = null) {
    internal fun on(seat: Seat, last: Int): Track {
        val now = steps.with(seat, minOf(steps[seat.index] + 1, last))

        return Track(now, first.takeIf { it != null && now[it.index] >= now[seat.index] } ?: seat)
    }
}

/**
 * What Explorers & Pirates has: how far everyone is on its [missions], the [ships], each by a number of its own and the last to come where it is last, what is in the
 * [basins] of the harbor settlements, the [lairs] that were found, the numbers yet to go to those that are captured, the next first, the pirate ship, if there is one,
 * and the [shoals] and [villages] that were found.
 */
@Serializable
data class Explorers(
    val missions: Map<Mission, Track>,
    val numbers: List<Int> = emptyList(),
    val ships: Map<Int, Vessel> = emptyMap(),
    val basins: Map<Corner, List<Cargo>> = emptyMap(),
    val lairs: Map<Hex, Lair> = emptyMap(),
    val raider: Raider? = null,
    val shoals: Map<Hex, Shoal> = emptyMap(),
    val villages: Map<Hex, SpiceVillage> = emptyMap(),
) : Own {
    override val isWary get() = true

    /** Where nobody knows what there is, where pirates are, and by a village it is no friend of. */
    override fun isShut(state: CatanState, seat: Seat, hex: Hex) = hex in conquered || hex in state.island.fog || villages[hex]?.let { seat !in it.friends } == true

    @Transient
    override val conquered: Set<Hex> = lairs.filterValues { !it.isCaptured }.keys

    override val stands get() = lairs.keys

    override fun points(state: CatanState, seat: Seat) = missions.entries.sumOf { (mission, track) -> mission.points[track.steps[seat.index]] + if (track.first == seat) 1 else 0 }

    override fun ratio(state: CatanState, seat: Seat, resource: Resource) = 3

    /** What the villages that are friends of [seat] do for it. */
    fun boons(seat: Seat): List<Boon> = villages.values.filter { seat in it.friends }.map { it.boon }

    override fun sales(seat: Seat) = boons(seat).count(Boon.GOLD::equals)

    /** A harbor settlement gets no more than another. */
    override fun yields(building: Building, terrain: Terrain) = if (terrain == Terrain.GOLD) GOLD_FOUND else listOf(terrain.resource)

    override fun tile(hex: Hex, terrain: Terrain) = explorerTile(hex, terrain)

    override fun founding(state: CatanState, first: Seat) = state.embarking(first)

    override fun used(state: CatanState, seat: Seat, build: Build): Int {
        val fleet = ships.values.filter { it.seat == seat }
        val cargo = fleet.flatMap { it.hold } + state.built(seat, isCity = true).keys.flatMap(::basin) + lairs.values.flatMap { it.crews }.filter(seat::equals).map { Cargo.CREW } + boons(seat).map { Cargo.CREW }

        return if (build == Build.VESSEL) fleet.size else cargo.count { it.build == build }
    }

    /** Whoever a roll brings nothing gets a gold instead. */
    override fun unfolded(state: CatanState): CatanState =
        state.produced().run { if (state.roll == 7) this else seats.filter { hand(it) == state.hand(it) }.fold(this) { now, seat -> now.gaining(seat, listOf(Resource.GOLD)) } }

    override fun robbing(state: CatanState) = state.copy(phase = if (missions.isEmpty()) Phase.Playing else Prowling())

    /** A gold, from whoever has no card. */
    override fun loot(state: CatanState, victim: Seat) = if (state.hand(victim).cards.isNotEmpty() || state.hand(victim).isEmpty()) null else Move.Point(victim).then {
        state.giving(victim, listOf(Resource.GOLD)).past.copy(notice = Notice("takes a gold from ${victim.named}", state.turn))
    }

    override fun spots(state: CatanState): List<Spot> = with(state) {
        berths().map { side -> Spot(Build.VESSEL, Piles.ship(side), turn) { launched(side) } } + Cargo.entries.filter { it.build in scenario.builds }.flatMap { loading(it) }
    }

    /**
     * Into a basin of the mover's, or a ship by one, that has room for it, or if none has, in place of whatever else is there, which is given up unless the council wants it.
     * Of two ships on one side, that is the fuller one with room, or the one with less to lose.
     */
    private fun CatanState.loading(cargo: Cargo): List<Spot> {
        val quays = built(turn, isCity = true).keys
        val docked = mine.filterValues { it.at.ends.any(quays::contains) }
        fun spot(to: PileId, hold: List<Cargo>, holding: Explorers.(List<Cargo>) -> Explorers) = hold to Spot(cargo.build!!, to, turn) { charted { holding(if (hold.room >= cargo.room) hold + cargo else listOf(cargo)) } }

        val holds = quays.map { at -> spot(Piles.corner(at), basin(at)) { copy(basins = basins + (at to it)) } } + docked.map { (id, ship) -> spot(Piles.ship(ship.at), ship.hold) { copy(ships = ships + (id to ship.copy(hold = it))) } }
        val open = holds.filter { (hold) -> hold.room >= cargo.room }.sortedBy { (hold) -> hold.room }.ifEmpty { holds.filter { (hold) -> cargo !in hold && hold.goods.isEmpty() }.sortedByDescending { (hold) -> hold.room } }

        return open.map { (_, spot) -> spot }.distinctBy { it.to }
    }

    override fun reach(state: CatanState): Set<PileId> = with(state) {
        when (phase) {
            is Sailing -> phase.places(this)
            Phase.Playing -> if (hasRolled && isOutOfShips) berths().mapTo(mutableSetOf(), Piles::ship) else emptySet()
            else -> emptySet()
        }
    }

    /** With no more ships to put on the board, one that is there comes back, empty, for what a new one costs. */
    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (!hasRolled) return emptyList()

        val swaps = if (isOutOfShips && affords(Build.VESSEL.cost)) mine.flatMap { (id, ship) -> (berths() - ship.at).map { to -> takes(id, Piles.ship(to)) { withdrawn().paid(Build.VESSEL.cost).charted { copy(ships = ships - id) }.launched(to).copy(notice = Notice("builds a ship in place of another", turn)) } } } else emptyList()

        swaps + if (onlyBuilds || mine.isEmpty()) emptyList() else listOf(Say.sail.then { withdrawn().copy(phase = Sailing()) })
    }

    /** What is in the basin of the harbor settlement on this [corner]. */
    fun basin(corner: Corner) = basins[corner].orEmpty()

    /** The ships along a [side], by their numbers. */
    fun along(side: Side): List<Int> = ships.filterValues { it.at == side }.keys.toList()

    fun hasRoom(side: Side) = along(side).size < ABREAST
}

internal val CatanState.exploring get() = own as Explorers

internal fun CatanState.charted(change: Explorers.() -> Explorers) = copy(own = exploring.change())

/** The mover's ships. */
internal val CatanState.mine get() = exploring.ships.filterValues { it.seat == turn }

private val CatanState.isOutOfShips get() = left(turn, Build.VESSEL) == 0

/** Where the mover may build a ship: along the coast by a harbor settlement of its own, but not where it would find anything, nor out along the council's island. */
internal fun CatanState.berths(): List<Side> = built(turn, isCity = true).keys.flatMap(island::sidesAt).distinct()
    .filter { it in island.seaways && it !in island.verge && exploring.hasRoom(it) && (island.council !in it.hexes || it.hexes.any(island.land::contains)) }

/** With another ship of [seat] there. */
internal fun CatanState.launched(side: Side, hold: List<Cargo> = emptyList(), seat: Seat = turn) = charted { copy(ships = ships + ((ships.keys.maxOrNull() ?: 0) + 1 to Vessel(seat, side, hold))) }

/** The mover picks the ship numbered [id] and puts it [to] what it goes to or does something with. */
internal fun CatanState.takes(id: Int, to: PileId, effect: CatanState.() -> CatanState): Choice<CatanState> =
    exploring.run { ships.getValue(id).at.let { at -> Move.Play(Piles.ship(at), listOf(along(at).indexOf(id)), to).then { effect() } } }

/** With [seat] a step farther on a [mission]. */
internal fun CatanState.advanced(mission: Mission, seat: Seat) = charted { copy(missions = missions + (mission to missions.getValue(mission).on(seat, last = mission.points.lastIndex))) }

/** What [by] is to place of a [build], in the color of another seat where that is not its own. */
@Serializable
internal data class Placement(val by: Seat, val build: Build, val of: Seat = by)

/**
 * Everyone in turn places a harbor settlement, and back the other way around a settlement, and from the [first] again a road by that and a ship with a settler by the other.
 * Two players each place one of a neutral color as well, once both have placed their own. [left] is what is still to come, the next first.
 */
@Serializable
internal data class Embarking(val first: Seat, val left: List<Placement>) : Phase.Aside, Phase.SettingUp {
    override fun spots(state: CatanState): List<Spot> = with(state.copy(phase = this)) {
        val next = left.first()
        val (by, build, of) = next

        fun founding(corners: List<Corner>) = corners.map { corner ->
            aiming(build, Piles.corner(corner), of) { copy(buildings = buildings + (corner to Building(of, isCity = build == Build.HARBOR_SETTLEMENT))).founded(next) }
        }

        when (build) {
            Build.HARBOR_SETTLEMENT -> founding(quays.filter(freeCorners::contains))
            Build.SETTLEMENT -> founding(startCorners)
            Build.ROAD -> island.sidesAt(home(by)).filter { it in island.sides(Build.ROAD) }.map { side -> Spot(build, Piles.side(side), by) { copy(routes = routes + (side to Laid(by, build))).founded(next) } }
            else -> berths().map { side -> Spot(build, Piles.ship(side), by) { launched(side, listOf(Cargo.SETTLER)).gaining(by, island.yields(home(by))).founded(next) } }
        }
    }

    /** A ship starts with a settler aboard. */
    override fun piece(state: CatanState, seat: Seat) = if (left.first().build == Build.VESSEL) shipToken(state.color(seat), listOf(Cargo.SETTLER)) else null

    override fun ask(state: CatanState, seat: Seat): String {
        val (by, build, of) = left.first()

        return when {
            state.aimed != null -> AIMED
            build == Build.VESSEL -> "Place a ship with a settler by your harbor settlement"
            build == Build.ROAD -> "Place a road by your settlement"
            of != by -> "Place a ${build.title.lowercase()} of a color that nobody plays"
            else -> "Place a ${build.title.lowercase()}"
        }
    }

    /** Where harbor settlements start: on the coast toward what there is to explore. */
    private val CatanState.quays get() = island.start.groupBy { it.down }.values.flatMap { row -> row.maxBy { it.right }.corners.subList(1, 3) }

    private fun CatanState.home(seat: Seat) = built(seat, isCity = false).keys.single()

    private fun CatanState.founded(placed: Placement): CatanState {
        val now = copy(notice = Notice("places a ${placed.build.title.lowercase()}", placed.by))
        val next = left.drop(1)

        return if (next.isEmpty()) now.copy(turn = first, phase = Phase.Playing) else now.copy(turn = next.first().by, phase = this@Embarking.copy(left = next))
    }
}

/** From the [first] on. */
private fun CatanState.embarking(first: Seat): CatanState {
    val order = inTurnFrom(first)
    val harbors = order.map { Placement(it, Build.HARBOR_SETTLEMENT) } + order.zip(neutrals) { by, of -> Placement(by, Build.HARBOR_SETTLEMENT, of) }
    val homes = order.reversed().map { Placement(it, Build.SETTLEMENT) } + order.zip(neutrals) { by, of -> Placement(by, Build.SETTLEMENT, of) }.reversed()

    return copy(turn = first, phase = Embarking(first, harbors + homes + order.flatMap { listOf(Placement(it, Build.ROAD), Placement(it, Build.VESSEL)) }))
}
