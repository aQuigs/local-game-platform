package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with

/** How much room there is in a ship, as in the basin of a harbor settlement, and how many ships there is along a side of a hex. */
private const val ROOM = 2
private const val ABREAST = 2

/** What a building by a gold field gets when that yields, and what a find brings that there is no card of. */
internal val GOLD_FOUND = List(2) { Resource.GOLD }

/** What a ship carries that a seat [builds][build], which takes so much [room]. */
enum class Cargo(val build: Build, val room: Int) { SETTLER(Build.SETTLER, 2), CREW(Build.CREW, 1) }

internal val List<Cargo>.room get() = ROOM - sumOf { it.room }

/** A ship of a [seat], which lies along the side it is [at], with what is in its [hold]. */
data class Vessel(val seat: Seat, val at: Side, val hold: List<Cargo> = emptyList())

/** Pirates on a gold field, whom three [crews] capture, each named by its seat. Those left once it [isCaptured] wait there for a ship. */
data class Lair(val crews: List<Seat> = emptyList(), val isCaptured: Boolean = false) {
    val isBeset get() = !isCaptured && crews.size == CREWS

    companion object {
        const val CREWS = 3
    }
}

/** The pirate ship of a [seat], which is on a hex at sea, and which the others pay to pass. */
data class Raider(val seat: Seat, val at: Hex)

/** What the council wants done, how many [points] each step of it is worth in all, and what whoever is farthest is called on its [card]. */
enum class Mission(val title: String, val card: String, val points: List<Int>) { LAIRS("Pirate Lairs", "Greatest Pirate Scourge", listOf(0, 1, 1, 2, 2, 2, 3, 3)) }

/** How many [steps] each seat has come, and the [first] to have come so far as nobody has passed yet, who has its card. */
data class Track(val steps: List<Int>, val first: Seat? = null) {
    internal fun on(seat: Seat, last: Int): Track {
        val now = steps.with(seat, minOf(steps[seat.index] + 1, last))

        return Track(now, first.takeIf { it != null && now[it.index] >= now[seat.index] } ?: seat)
    }
}

/**
 * What Explorers & Pirates has: how far everyone is on its [missions], the [ships], each by a number of its own and the last to come where it is last, what is in the
 * [basins] of the harbor settlements, the [lairs] that were found, the numbers yet to go to those that are captured, the next first, and the pirate ship, if there is one.
 */
data class Explorers(
    val missions: Map<Mission, Track>,
    val numbers: List<Int> = emptyList(),
    val ships: Map<Int, Vessel> = emptyMap(),
    val basins: Map<Corner, List<Cargo>> = emptyMap(),
    val lairs: Map<Hex, Lair> = emptyMap(),
    val raider: Raider? = null,
) : Own {
    override val isWary get() = true

    override val conquered: Set<Hex> = lairs.filterValues { !it.isCaptured }.keys

    override val stands get() = lairs.keys

    override fun points(state: CatanState, seat: Seat) = missions.entries.sumOf { (mission, track) -> mission.points[track.steps[seat.index]] + if (track.first == seat) 1 else 0 }

    override fun ratio(state: CatanState, seat: Seat, resource: Resource) = 3

    /** A harbor settlement gets no more than another. */
    override fun yields(building: Building, terrain: Terrain) = if (terrain == Terrain.GOLD) GOLD_FOUND else listOf(terrain.resource)

    override fun opened(state: CatanState, first: Seat) = if (state.routes.isEmpty()) state.founding(first) else super.opened(state, first)

    override fun used(state: CatanState, seat: Seat, build: Build): Int = when (build) {
        Build.VESSEL -> ships.values.count { it.seat == seat }
        Build.SETTLER, Build.CREW -> (ships.values.filter { it.seat == seat }.flatMap { it.hold } + basins.filterKeys { state.buildings[it]?.seat == seat }.values.flatten()).count { it.build == build } +
            if (build == Build.CREW) lairs.values.sumOf { it.crews.count(seat::equals) } else 0
        else -> 0
    }

    /** Whoever a roll brings nothing gets a gold instead. */
    override fun unfolded(state: CatanState): CatanState = with(state) {
        when (phase) {
            is Chasing -> chased(phase)
            is Overrunning -> stormed(phase)
            is Judging -> judged(phase)
            Ashore -> ashore()
            else -> produced().run { if (state.roll == 7) this else seats.filter { hand(it) == state.hand(it) }.fold(this) { now, seat -> now.gaining(seat, listOf(Resource.GOLD)) } }
        }
    }

    override fun robbing(state: CatanState) = state.copy(phase = if (missions.isEmpty()) Phase.Playing else Prowling())

    override fun spots(state: CatanState): List<Spot> = with(state) {
        berths().map { side -> Spot(Build.VESSEL, Piles.ship(side), turn) { launched(side) } } + Cargo.entries.filter { it.build in scenario.builds }.flatMap { loading(it) }
    }

    /** Into a basin of the mover's, or a ship by one, that has room for it, or if none has, in place of whatever else is there, which is given up. */
    private fun CatanState.loading(cargo: Cargo): List<Spot> {
        val quays = built(turn, isCity = true).keys
        val docked = mine.filterValues { it.at.ends.any(quays::contains) }.entries.sortedByDescending { it.value.hold.room }.distinctBy { it.value.at }
        val holds = quays.associate { Piles.corner(it) to basin(it) } + docked.associate { (_, ship) -> Piles.ship(ship.at) to ship.hold }
        val open = holds.filterValues { it.room >= cargo.room }.ifEmpty { holds.filterValues { cargo !in it } }

        return open.map { (to, hold) ->
            Spot(cargo.build, to, turn) {
                val now = if (hold.room >= cargo.room) hold + cargo else listOf(cargo)
                val (id) = docked.firstOrNull { (_, ship) -> Piles.ship(ship.at) == to } ?: return@Spot charted { copy(basins = basins + (quays.first { Piles.corner(it) == to } to now)) }

                charted { copy(ships = ships + (id to ships.getValue(id).copy(hold = now))) }
            }
        }
    }

    override fun reach(state: CatanState): Set<PileId> = with(state) {
        when (phase) {
            is Sailing -> phase.places(this)
            Phase.Playing -> if (isOutOfShips) berths().mapTo(mutableSetOf(), Piles::ship) else emptySet()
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

/** Where a ship of [seat] may be built: along the coast by a harbor settlement of its own, but not where it would find anything. */
internal fun CatanState.berths(seat: Seat = turn): List<Side> = built(seat, isCity = true).keys.flatMap(island::sidesAt).distinct().filter { it in island.seaways && it.around.none(island.fog::contains) && exploring.hasRoom(it) }

/** With another ship of [seat] there. */
internal fun CatanState.launched(side: Side, hold: List<Cargo> = emptyList(), seat: Seat = turn) = charted { copy(ships = ships + ((ships.keys.maxOrNull() ?: 0) + 1 to Vessel(seat, side, hold))) }

/** The mover picks the ship numbered [id] and puts it [to] what it goes to or does something with. */
internal fun CatanState.takes(id: Int, to: PileId, effect: CatanState.() -> CatanState): Choice<CatanState> =
    exploring.run { ships.getValue(id).at.let { at -> Move.Play(Piles.ship(at), listOf(along(at).indexOf(id)), to).then { effect() } } }

/** With [seat] a step farther on a [mission]. */
internal fun CatanState.advanced(mission: Mission, seat: Seat) = charted { copy(missions = missions + (mission to missions.getValue(mission).on(seat, last = mission.points.lastIndex))) }

/** What [by] is to place of a [build], in the color of another seat where that is not its own. */
internal data class Placement(val by: Seat, val build: Build, val of: Seat = by)

/**
 * Everyone in turn places a harbor settlement, and back the other way around a settlement, and from the [first] again a road by that and a ship with a settler by the other.
 * Two players each place one of a neutral color as well, once both have placed their own. [left] is what is still to come, the next first.
 */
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
private fun CatanState.founding(first: Seat): CatanState {
    val order = inTurnFrom(first)
    val harbors = order.map { Placement(it, Build.HARBOR_SETTLEMENT) } + order.zip(neutrals) { by, of -> Placement(by, Build.HARBOR_SETTLEMENT, of) }
    val homes = order.reversed().map { Placement(it, Build.SETTLEMENT) } + order.zip(neutrals) { by, of -> Placement(by, Build.SETTLEMENT, of) }.reversed()

    return copy(turn = first, phase = Embarking(first, harbors + homes + order.flatMap { listOf(Placement(it, Build.ROAD), Placement(it, Build.VESSEL)) }))
}
