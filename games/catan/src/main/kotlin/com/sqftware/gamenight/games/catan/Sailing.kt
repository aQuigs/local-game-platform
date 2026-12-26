package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.then
import kotlinx.serialization.Serializable

/** How many sides of a hex a ship goes in a turn, how many more for a card, once a turn each, and which card. */
private const val SPEED = 4
private const val FASTER = 2
private val WIND = listOf(Resource.WOOL)

/** What on a die always drives off a pirate ship. */
private const val DRIVES_OFF = 6

/**
 * What a ship has done in its turn: how many points it has gone, whether it [isOver] for having found something, and whether it [isFed] for more, [hasPaid] whoever's pirate ship is about, and
 * [hasRolled] to drive that off. It has shared what it and a harbor settlement hold in so many ways since it came there.
 */
@Serializable
internal data class Trip(val gone: Int = 0, val isOver: Boolean = false, val isFed: Boolean = false, val hasPaid: Boolean = false, val hasRolled: Boolean = false, val shared: Int = 0) {
    val hasMoved get() = gone > 0

    /** By how many points it may go on at this [speed], if it is [fed][isFed]. */
    fun left(speed: Int, isFed: Boolean = this.isFed) = if (isOver) 0 else speed + (if (isFed) FASTER else 0) - gone
}

/** The mover has traded and built, and moves its ships, one after another, by what each has done: one that has moved goes no farther once another is [under] way, or once the mover [hasCast] a die for fish. */
@Serializable
internal data class Sailing(val trips: Map<Int, Trip> = emptyMap(), val under: Int? = null, val hasCast: Boolean = false) : Phase.Aside {
    fun trip(id: Int) = trips[id] ?: Trip()

    private fun with(id: Int, trip: Trip) = copy(trips = trips + (id to trip))

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state.copy(phase = this)) {
        mine.keys.flatMap { id -> ways(id).map { (to, way) -> takes(id, Piles.ship(to)) { sailed(id, to, way) } } + acts(id) + drops(id) } + chasing() + casting() + endTurn.then { ashore() }
    }

    /** Wherever any ship may go or do something, whether or not the mover has the wool for it, which would tell everyone that it does. */
    fun places(state: CatanState): Set<PileId> = with(state) { mine.keys.flatMapTo(mutableSetOf()) { id -> ways(id, hasWool = true).keys.map(Piles::ship) + acts(id).map { (it.move as Move.Play).to } } }

    override fun ask(state: CatanState, seat: Seat): String {
        val trip = under?.let(::trip) ?: return if (state.mayCast()) "Move your ships, or roll for fish" else "Move your ships, one after another"
        val left = trip.left(state.speed)

        return when {
            left > 0 -> "$left ${if (left == 1) "point" else "points"} left for this ship"
            !trip.isFed && !trip.isOver -> "$FASTER more points cost a wool"
            else -> "This ship is done"
        }
    }

    /** What the ship numbered [id] may do where it lies, even once it is done moving. */
    private fun CatanState.acts(id: Int): List<Choice<CatanState>> {
        val ship = exploring.ships.getValue(id)
        val settles = if (Cargo.SETTLER in ship.hold && left(turn, Build.SETTLEMENT) > 0) freeCorners.filter { it in ship.at.ends && isOpen(it.hexes, turn) } else emptyList()
        val quays = built(turn, isCity = true).keys.filter { it in ship.at.ends && ways(ship.hold, exploring.basin(it)).size > 1 }
        val lairs = exploring.lairs.filter { (hex, lair) -> hex in ship.at.around && if (lair.isCaptured) turn in lair.crews && ship.hold.room >= Cargo.CREW.room else !lair.isBeset && Cargo.CREW in ship.hold }

        return settles.map { corner -> takes(id, Piles.corner(corner)) { settled(id, corner) } } +
            quays.map { corner -> takes(id, Piles.corner(corner)) { shared(id, corner) } } +
            lairs.keys.map { hex -> takes(id, Piles.number(hex)) { crewed(id, hex) } } + trades(id, ship)
    }

    /** Whatever the ship numbered [id] holds, given up to make room. */
    private fun CatanState.drops(id: Int): List<Choice<CatanState>> {
        val ship = exploring.ships.getValue(id)
        val at = exploring.along(ship.at).indexOf(id)

        return ship.hold.distinct().map { cargo ->
            Move.PointAt(Piles.ship(ship.at), at, "Drop ${cargo.word}").then { acting(id, ship.copy(hold = ship.hold - cargo), "drops a ${cargo.word}") }
        }
    }

    /** What it does with whoever lives around it or whatever swims there. */
    private fun CatanState.trades(id: Int, ship: Vessel): List<Choice<CatanState>> = ship.at.around.mapNotNull { hex ->
        val there = Piles.number(hex)
        val goods = ship.hold.goods

        when {
            ship.hold.isEmpty() && exploring.shoals[hex]?.hasHaul == true ->
                takes(id, there) { charted { copy(shoals = shoals.with(hex, hasHaul = false)) }.acting(id, ship.copy(hold = listOf(Cargo.HAUL)), "catches a fish haul") }
            Cargo.CREW in ship.hold && exploring.villages[hex]?.let { turn !in it.friends } == true ->
                takes(id, there) { befriended(hex).acting(id, ship.copy(hold = ship.hold - Cargo.CREW + Cargo.SACK), "makes friends with a village for a spice sack") }
            hex == island.council && goods.isNotEmpty() && ship.at.ends.any(island.docks::contains) ->
                takes(id, there) { goods.fold(this) { state, cargo -> state.advanced(cargo.mission!!, turn) }.acting(id, ship.copy(hold = ship.hold - goods.toSet()), "brings the council ${goods.told}") }
            else -> null
        }
    }

    /** With the ship numbered [id] as it is [now], as the mover [does] something and [then] goes on. */
    private fun CatanState.acting(id: Int, now: Vessel, does: String, then: Sailing = this@Sailing) =
        charted { copy(ships = ships + (id to now)) }.copy(phase = then, notice = Notice(does, turn))

    /** The settler goes ashore and the ship back to its player, for a settlement there. */
    private fun CatanState.settled(id: Int, corner: Corner) = withBuilding(corner).charted { copy(ships = ships - id) }.copy(phase = copy(under = under.takeIf { it != id }), notice = Notice("lands a settler", turn))

    /** Each time in the next of all [ways] there are to share what both hold, for its player to see each. */
    private fun CatanState.shared(id: Int, corner: Corner): CatanState {
        val ship = exploring.ships.getValue(id)
        val basin = exploring.basin(corner)
        val ways = ways(ship.hold, basin)
        val trip = trip(id)
        val next = (0 until ways.size).map { (trip.shared + it) % ways.size }.first { ways[it].first != ship.hold.sorted() }
        val (hold, rest) = ways[next]

        return charted { copy(basins = basins + (corner to rest)) }.acting(id, ship.copy(hold = hold), "loads a ship".takeIf { hold.isNotEmpty() } ?: "unloads a ship", with(id, trip.copy(shared = next + 1)))
    }

    private fun CatanState.crewed(id: Int, hex: Hex): CatanState {
        val ship = exploring.ships.getValue(id)
        val lair = exploring.lairs.getValue(hex)
        val (crews, hold) = if (lair.isCaptured) lair.crews - turn to ship.hold + Cargo.CREW else lair.crews + turn to ship.hold - Cargo.CREW

        return charted { copy(lairs = lairs + (hex to lair.copy(crews = crews))) }.acting(id, ship.copy(hold = hold), if (lair.isCaptured) "takes a crew aboard" else "lands a crew on a pirate lair")
    }

    /**
     * The way to each side of a hex that the ship numbered [id] can come to and where there is room for it, on past others but no farther than where it finds something:
     * without a wool if that will do, then for the least gold, and then by the fewest points.
     */
    private fun CatanState.ways(id: Int, hasWool: Boolean = affords(WIND)): Map<Side, Way> {
        val (_, from) = exploring.ships.getValue(id)
        val trip = trip(id)
        if (trip.hasMoved && id != under) return emptyMap()

        val raider = exploring.raider?.takeIf { it.seat != turn }
        val raided = raider?.at?.sides.orEmpty()

        // By where it is, and whether it has paid
        val all = waysFrom(from to trip.hasPaid, trip.left(speed, trip.isFed || hasWool), gold(turn)) { (at, hasPaid) ->
            if (at in island.verge) emptyList() else island.lanes.getValue(at).map { to ->
                val tolls = listOfNotNull(raider?.seat.takeIf { !hasPaid && (at in raided || to in raided) })

                (to to (hasPaid || tolls.isNotEmpty())) to Way(1, tolls)
            }
        }

        return all.entries.filter { (place) -> place.first != from && exploring.hasRoom(place.first) }.groupBy({ it.key.first }, { it.value }).mapValues { (_, ways) -> ways.flatten().best(trip.left(speed)) }
    }

    /** One hex at most turns up there, since those around the end it goes on from have already. */
    private fun CatanState.sailed(id: Int, to: Side, way: Way): CatanState {
        val trip = trip(id)
        val isFeeding = way.points > trip.left(speed)
        val found = to.around.firstOrNull(island.fog::contains)
        val now = trip.copy(gone = trip.gone + way.points, isOver = found != null, isFed = trip.isFed || isFeeding, hasPaid = trip.hasPaid || way.tolls.isNotEmpty(), shared = 0)
        val pays = way.tolls.map { Resource.GOLD }
        val told = listOfNotNull("moves a ship", "pays a gold to pass the pirates".takeIf { pays.isNotEmpty() })
        val ship = exploring.ships.getValue(id).copy(at = to)
        val sailed = paid(pays + if (isFeeding) WIND else emptyList()).charted { copy(ships = ships - id) }.acting(id, ship, told.listed(), with(id, now).copy(under = id))

        return if (found == null) sailed else sailed.finding(found, told)
    }

    /** What is hidden on [hex] turns up, for a card of what it yields, if the bank has one, or gold for whatever yields none. */
    private fun CatanState.finding(hex: Hex, told: List<String>): CatanState {
        val (terrain, which) = island.hidden.getValue(hex)
        val (finds, own) = exploring.run {
            when (terrain) {
                Terrain.GOLD -> "a pirate lair" to copy(lairs = lairs + (hex to Lair()))
                Terrain.SHOAL -> "a fish shoal" to copy(shoals = shoals + (hex to Shoal(which!!)))
                Terrain.JUNGLE -> "a village" to copy(villages = villages + (hex to SpiceVillage(Boon.entries[which!!])))
                else -> terrain.title.lowercase() to this
            }
        }
        val reward = terrain.resource?.let { found -> List(minOf(1, bank(found))) { found } } ?: GOLD_FOUND

        return copy(island = island.explored(hex), own = own).gaining(turn, reward).copy(notice = Notice((told + "finds $finds").listed(), turn))
    }

    private fun CatanState.mayCast() = !hasCast && haulsLeft > 0 && exploring.run { shoals.keys.any(::mayFill) }

    /** Once in its turn, before a ship moves or after, the mover rolls for where fish come to, while there is anywhere they may. */
    private fun CatanState.casting(): List<Choice<CatanState>> =
        if (!mayCast()) emptyList() else listOf(Move.Roll(Piles.dice).then { thrownFor("fish", Casting(this@Sailing.copy(under = null, hasCast = true))) })

    /** Another's pirate ship may be driven off by each ship by it that has not moved, which rolls once. */
    private fun CatanState.chasing(): List<Choice<CatanState>> {
        val raider = exploring.raider?.takeIf { it.seat != turn } ?: return emptyList()
        val id = mine.entries.firstOrNull { (id, ship) -> raider.at in ship.at.around && trip(id).run { !hasMoved && !hasRolled } }?.key ?: return emptyList()

        return listOf(Piles.number(raider.at).touched.then { thrownFor("the pirate ship", Chasing(with(id, trip(id).copy(hasRolled = true)))) })
    }
}

/** Every way for a ship and a basin to share what is in the [hold] of one and in the [basin], the fullest ship first. */
private fun ways(hold: List<Cargo>, basin: List<Cargo>): List<Pair<List<Cargo>, List<Cargo>>> {
    val all = hold + basin
    val picks = all.fold(listOf(emptyList<Cargo>() to emptyList<Cargo>())) { made, cargo -> made.flatMap { (ship, rest) -> listOf(ship + cargo to rest, ship to rest + cargo) } }

    return picks.filter { (ship, rest) -> ship.room >= 0 && rest.room >= 0 }.map { (ship, rest) -> ship.sorted() to rest.sorted() }.distinct().sortedWith(compareBy({ it.first.room }, { it.first.joinToString() }))
}

/** A die is rolled for the pirate ship, in the midst of moving ships. */
@Serializable
internal data class Chasing(override val then: Sailing) : Phase.Unfolding, Phase.Interim {
    override fun next(state: CatanState) = with(state) {
        if (dice.single() !in exploring.boons(turn).mapNotNull { it.drivesOff } + DRIVES_OFF) copy(phase = then, notice = Notice("The pirate ship stays")) else charted { copy(raider = null) }.copy(phase = Prowling(then), notice = Notice("drives off the pirate ship", turn))
    }
}

/** A die is rolled for fish, in the midst of moving ships. */
@Serializable
internal data class Casting(override val then: Sailing) : Phase.Unfolding, Phase.Interim {
    override fun next(state: CatanState) = with(state.copy(phase = then)) {
        val shoal = exploring.shoals.entries.firstOrNull { (hex, shoal) -> shoal.number == dice.single() && exploring.mayFill(hex) }?.key

        if (shoal == null) copy(notice = Notice("No fish come")) else charted { copy(shoals = shoals.with(shoal, hasHaul = true)) }.copy(notice = Notice("Fish come to a shoal"))
    }
}

/** The mover's own pirate ship goes to any hex at sea but beside the starting island, in place of any other's: after a 7, or once it has driven that off, with its ships still to move. It takes something from someone with a ship along there, and scares off any fish. */
@Serializable
internal data class Prowling(override val then: Sailing? = null) : Phase.Aside {
    fun open(state: CatanState): List<Hex> = with(state) { island.sea.filter { hex -> hex.beside.none(island.start::contains) && exploring.raider != Raider(turn, hex) } }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state.copy(phase = this)) {
        val from = exploring.raider?.takeIf { it.seat == turn }?.let { Piles.number(it.at) } ?: Piles.placing(turn)

        open(this).map { hex ->
            val victims = exploring.ships.values.filter { it.at in hex.sides }.map { it.seat }.distinct()

            Move.Play(from, listOf(0), Piles.number(hex)).then { charted { copy(raider = Raider(turn, hex), shoals = shoals.with(hex, hasHaul = false)) }.copy(notice = Notice("moves the pirate ship", turn)).takingFrom(victims, isPirate = true) }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Move your pirate ship to a hex at sea"

    override fun piece(state: CatanState, seat: Seat): Token? = if (state.exploring.raider?.seat == seat) null else raiderToken(state.color(seat))
}

/** How many points each ship of the mover goes in a turn. */
private val CatanState.speed get() = SPEED + exploring.boons(turn).count(Boon.VOYAGE::equals)

private fun Map<Hex, Shoal>.with(hex: Hex, hasHaul: Boolean) = this[hex]?.let { this + (hex to it.copy(hasHaul = hasHaul)) } ?: this

/** Whether fish may come to the shoal on this [hex]. */
private fun Explorers.mayFill(hex: Hex) = !shoals.getValue(hex).hasHaul && raider?.at != hex

/** How many fish hauls, of 6 or with more than 4 players 8, are neither at a shoal nor on their way. */
private val CatanState.haulsLeft get() = (if (box == Box.EXTENDED) 8 else 6) - exploring.run { shoals.values.count { it.hasHaul } + (ships.values.map { it.hold } + basins.values).sumOf { hold -> hold.count(Cargo.HAUL::equals) } }

private fun CatanState.befriended(hex: Hex) = charted { copy(villages = villages + (hex to villages.getValue(hex).run { copy(friends = friends + turn) })) }
