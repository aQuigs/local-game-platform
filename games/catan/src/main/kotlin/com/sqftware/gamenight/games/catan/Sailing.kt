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
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then

/** How many sides of a hex a ship goes in a turn, how many more for a card, once a turn each, and which card. */
private const val SPEED = 4
private const val FASTER = 2
private val WIND = listOf(Resource.WOOL)

/** The least on a die that drives off a pirate ship. */
private const val DRIVES_OFF = 6

/**
 * What a ship has done in its turn: by how many points it may go on, unless it is over, and whether it [isFed] for more, [hasMoved], [hasPaid] whoever's pirate ship is about, and
 * [hasRolled] to drive that off. It has shared what it and a harbor settlement hold in so many ways since it came there.
 */
internal data class Trip(val left: Int = SPEED, val isFed: Boolean = false, val hasMoved: Boolean = false, val hasPaid: Boolean = false, val hasRolled: Boolean = false, val shared: Int = 0) {
    /** By how many points it may move yet, for whoever [hasWool] or would have it. */
    fun most(hasWool: Boolean) = left + if (hasWool && !isFed) FASTER else 0
}

/** The mover has traded and built, and moves its ships, one after another, by what each has done: one that has moved is done once another is [under] way. */
internal data class Sailing(val trips: Map<Int, Trip> = emptyMap(), val under: Int? = null) : Phase.Aside {
    fun trip(id: Int) = trips[id] ?: Trip()

    /** With the ship numbered [id] under way, as it now is. */
    fun going(id: Int, trip: Trip) = Sailing(trips + (id to trip), id)

    private fun mayAct(id: Int) = id == under || !trip(id).hasMoved

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state.copy(phase = this)) {
        mine.keys.filter(::mayAct).flatMap { id -> ways(id).map { (to, way) -> takes(id, Piles.ship(to)) { sailed(id, to, way) } } + acts(id) } + chasing() + endTurn.then { ashore() }
    }

    /** Wherever any ship may go or do something, whether or not the mover has the wool for it, which would tell everyone that it does. */
    fun places(state: CatanState): Set<PileId> = with(state) { mine.keys.filter(::mayAct).flatMapTo(mutableSetOf()) { id -> ways(id, hasWool = true).keys.map(Piles::ship) + acts(id).map { (it.move as Move.Play).to } } }

    override fun ask(state: CatanState, seat: Seat): String {
        val trip = under?.let(::trip)

        return when {
            trip == null || !trip.hasMoved -> "Move your ships, one after another"
            trip.left > 0 -> "${trip.left} ${if (trip.left == 1) "point" else "points"} left for this ship"
            !trip.isFed -> "$FASTER more points cost a wool"
            else -> "This ship is done"
        }
    }

    /** What the ship numbered [id] may do where it lies: settle, share what it holds with a harbor settlement of its own, or land a crew on a lair, or fetch one. */
    private fun CatanState.acts(id: Int): List<Choice<CatanState>> {
        val ship = exploring.ships.getValue(id)
        val lairs = exploring.lairs.filterKeys(ship.at.around::contains)
        val settles = if (Cargo.SETTLER !in ship.hold || left(turn, Build.SETTLEMENT) == 0) emptyList() else ship.at.ends.filter { corner -> corner in freeCorners && corner.hexes.any(island.open::contains) && corner.hexes.none(shut::contains) }

        return settles.map { corner -> takes(id, Piles.corner(corner)) { settled(id, corner) } } +
            ship.at.ends.filter { corner -> isOwn(corner) && ways(ship.hold, exploring.basin(corner)).size > 1 }.map { corner -> takes(id, Piles.corner(corner)) { shared(id, corner) } } +
            lairs.filterValues { !it.isCaptured && !it.isBeset && Cargo.CREW in ship.hold }.keys.map { hex -> takes(id, Piles.number(hex)) { landed(id, hex) } } +
            lairs.filterValues { it.isCaptured && turn in it.crews && ship.hold.room >= Cargo.CREW.room }.keys.map { hex -> takes(id, Piles.number(hex)) { fetched(id, hex) } }
    }

    /** With the ship numbered [id] as it is [now] and under way, as the mover then [does] something. */
    private fun CatanState.acting(id: Int, now: Vessel, does: String, trip: Trip = trip(id)) =
        charted { copy(ships = ships + (id to now)) }.copy(phase = going(id, trip), notice = Notice(does, turn))

    /** The settler goes ashore and the ship back to its player, for a settlement there. */
    private fun CatanState.settled(id: Int, corner: Corner) = withBuilding(corner).charted { copy(ships = ships - id) }.copy(phase = Sailing(trips - id), notice = Notice("lands a settler", turn))

    /** Each time in the next of all [ways] there are to share what both hold, for its player to see each. */
    private fun CatanState.shared(id: Int, corner: Corner): CatanState {
        val ship = exploring.ships.getValue(id)
        val basin = exploring.basin(corner)
        val ways = ways(ship.hold, basin)
        val trip = trip(id)
        val next = (0 until ways.size).map { (trip.shared + it) % ways.size }.first { ways[it].first != ship.hold.sorted() }
        val (hold, rest) = ways[next]

        return charted { copy(basins = basins + (corner to rest)) }.acting(id, ship.copy(hold = hold), "loads a ship".takeIf { hold.isNotEmpty() } ?: "unloads a ship", trip.copy(shared = next + 1))
    }

    private fun CatanState.landed(id: Int, hex: Hex): CatanState {
        val ship = exploring.ships.getValue(id)

        return charted { copy(lairs = lairs + (hex to lairs.getValue(hex).run { copy(crews = crews + turn) })) }.acting(id, ship.copy(hold = ship.hold - Cargo.CREW), "lands a crew on a pirate lair")
    }

    private fun CatanState.fetched(id: Int, hex: Hex): CatanState {
        val ship = exploring.ships.getValue(id)

        return charted { copy(lairs = lairs + (hex to lairs.getValue(hex).run { copy(crews = crews - turn) })) }.acting(id, ship.copy(hold = ship.hold + Cargo.CREW), "takes a crew aboard")
    }

    /**
     * The way to each side of a hex that the ship numbered [id] can come to and where there is room for it, on past others but no farther than where it finds something:
     * without a wool if that will do, then for the least gold, and then by the fewest points.
     */
    private fun CatanState.ways(id: Int, hasWool: Boolean = affords(WIND)): Map<Side, Way> {
        val (_, from) = exploring.ships.getValue(id)
        val trip = trip(id)
        val raider = exploring.raider?.takeIf { it.seat != turn }

        // By where it is, and whether it has paid
        val all = waysFrom(from to trip.hasPaid, trip.most(hasWool), gold(turn)) { (at, hasPaid) ->
            if (at.around.any(island.fog::contains)) {
                emptyList()
            } else {
                at.ends.flatMap(island::sidesAt).filter { it != at && it in island.seaways }.map { to ->
                    val pays = !hasPaid && raider != null && (raider.at in at.hexes || raider.at in to.hexes)

                    (to to (hasPaid || pays)) to Way(1, if (pays) listOf(raider!!.seat) else emptyList())
                }
            }
        }

        return all.entries.filter { (place) -> place.first != from && exploring.hasRoom(place.first) }.groupBy({ it.key.first }, { it.value }).mapValues { (_, ways) ->
            ways.flatten().minWith(compareBy({ it.points > trip.left }, { it.tolls.size }, { it.points }))
        }
    }

    /** One hex at most turns up there, since those around the end it goes on from have already. */
    private fun CatanState.sailed(id: Int, to: Side, way: Way): CatanState {
        val trip = trip(id)
        val isFeeding = way.points > trip.left
        val found = to.around.firstOrNull(island.fog::contains)
        val over = trip.copy(left = trip.most(isFeeding) - way.points, isFed = trip.isFed || isFeeding, hasMoved = true, hasPaid = trip.hasPaid || way.tolls.isNotEmpty(), shared = 0)
        val pays = way.tolls.map { Resource.GOLD }
        val told = listOfNotNull("moves a ship", "pays a gold to pass the pirates".takeIf { pays.isNotEmpty() })
        val ship = exploring.ships.getValue(id).copy(at = to)
        val now = paid(pays + if (isFeeding) WIND else emptyList()).charted { copy(ships = ships - id) }.acting(id, ship, told.listed(), if (found == null) over else over.copy(left = 0, isFed = true))

        return if (found == null) now else now.finding(found, told)
    }

    /** What is hidden on [hex] turns up, for a card of what it yields, if the bank has one, or gold for whatever yields none. */
    private fun CatanState.finding(hex: Hex, told: List<String>): CatanState {
        val now = copy(island = island.explored(hex))
        val terrain = now.island.terrain.getValue(hex)
        val finds = if (terrain == Terrain.GOLD) "a pirate lair" else terrain.title.lowercase()
        val reward = terrain.resource?.let { found -> List(minOf(1, bank(found))) { found } } ?: GOLD_FOUND

        return now.charted { if (terrain == Terrain.GOLD) copy(lairs = lairs + (hex to Lair())) else this }.gaining(turn, reward).copy(notice = Notice((told + "finds $finds").listed(), turn))
    }

    /** Another's pirate ship may be driven off by each ship by it that has not moved, which rolls once. */
    private fun CatanState.chasing(): List<Choice<CatanState>> {
        val raider = exploring.raider?.takeIf { it.seat != turn } ?: return emptyList()
        val id = mine.entries.firstOrNull { (id, ship) -> raider.at in ship.at.around && trip(id).run { !hasMoved && !hasRolled } }?.key ?: return emptyList()

        return listOf(Piles.number(raider.at).touched.then { thrown(1).run { copy(phase = Chasing(going(id, trip(id).copy(hasRolled = true))), notice = Notice("rolls ${dice.single()} for the pirate ship", turn)) } })
    }
}

/** Every way for a ship and a basin to share what is in the [hold] of one and in the [basin], the fullest ship first. */
private fun ways(hold: List<Cargo>, basin: List<Cargo>): List<Pair<List<Cargo>, List<Cargo>>> {
    val all = hold + basin
    val picks = all.fold(listOf(emptyList<Cargo>() to emptyList<Cargo>())) { made, cargo -> made.flatMap { (ship, rest) -> listOf(ship + cargo to rest, ship to rest + cargo) } }

    return picks.filter { (ship, rest) -> ship.room >= 0 && rest.room >= 0 }.map { (ship, rest) -> ship.sorted() to rest.sorted() }.distinct().sortedWith(compareBy({ it.first.room }, { it.first.firstOrNull() }))
}

/** A die is rolled for the pirate ship, in the midst of moving ships. */
internal data class Chasing(override val then: Sailing) : Phase.Unfolding, Phase.Interim

internal fun CatanState.chased(chase: Chasing) = if (dice.single() < DRIVES_OFF) copy(phase = chase.then, notice = Notice("The pirate ship stays")) else
    charted { copy(raider = null) }.copy(phase = Prowling(chase.then), notice = Notice("drives off the pirate ship", turn))

/** The mover's own pirate ship goes to any hex at sea but beside the starting island, in place of any other's: after a 7, or once it has driven that off, with its ships still to move. */
internal data class Prowling(override val then: Sailing? = null) : Phase.Aside {
    fun open(state: CatanState): List<Hex> = with(state) { island.sea.filter { hex -> hex.beside.none(island.start::contains) && exploring.raider != Raider(turn, hex) } }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val from = exploring.raider?.takeIf { it.seat == turn }?.let { Piles.number(it.at) } ?: Piles.placing(turn)

        open(this).map { hex -> Move.Play(from, listOf(0), Piles.number(hex)).then { charted { copy(raider = Raider(turn, hex)) }.copy(notice = Notice("moves the pirate ship", turn)).boarding(hex, this@Prowling) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Move your pirate ship to a hex at sea"

    override fun piece(state: CatanState, seat: Seat): Token? = if (state.exploring.raider?.seat == seat) null else raiderToken(state.color(seat))
}

/** The mover takes a card at random from whoever has a ship along [hex], or a gold where they have no card, once it says from whom if there are several. */
private fun CatanState.boarding(hex: Hex, raid: Prowling): CatanState {
    val now = copy(phase = raid.then ?: Phase.Playing)
    val victims = exploring.ships.values.filter { hex in it.at.hexes && it.seat != turn && hand(it.seat).isNotEmpty() }.mapTo(mutableSetOf()) { it.seat }

    return when (victims.size) {
        0 -> now
        1 -> now.boarded(victims.single())
        else -> now.copy(phase = Boarding(victims, raid.then))
    }
}

internal data class Boarding(val victims: Set<Seat>, override val then: Sailing?) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = victims.map { victim -> Move.Point(victim).then { state.boarded(victim) } }

    override fun ask(state: CatanState, seat: Seat) = "Choose whom to steal from"
}

private fun CatanState.boarded(victim: Seat) =
    if (hand(victim).cards.isEmpty()) giving(victim, listOf(Resource.GOLD)).telling("takes a gold from ${victim.named}") else robbedOf(victim).telling("$STOLE ${victim.named}")
