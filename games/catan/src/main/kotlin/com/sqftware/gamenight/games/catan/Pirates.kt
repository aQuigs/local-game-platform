package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** Where the ships of a seat set out, where they land on the way, and the fortress they are bound for, which so many [lairs] of pirates still hold. */
data class Quest(val port: Corner, val landing: Corner, val fortress: Corner, val lairs: Int = 3)

/**
 * The one line of ships that each seat has is on a quest of its own, and some of them are [warships]. The pirates' fleet sails around the [round] with
 * every roll, and raids whoever has built where it stops, but not in the [calm].
 */
data class Pirates(val quests: List<Quest>, val round: List<Hex>, val calm: Hex?, val warships: Set<Side> = emptySet()) : Own {
    fun strength(state: CatanState, seat: Seat) = warships.count { state.routes[it]?.seat == seat }

    /** The settlement that a fortress will be is one of its seat's. */
    override fun used(seat: Seat, build: Build) = if (build == Build.SETTLEMENT && quests[seat.index].lairs > 0) 1 else 0

    override fun course(state: CatanState, seat: Seat): List<Side> = quests[seat.index].run {
        val at = state.shipsFrom(port, seat).map { it.second }

        if (at.last() == fortress) emptyList() else state.shortest(at.last(), if (landing in at) fortress else landing, seat)
    }

    override fun foothold(seat: Seat) = quests[seat.index].landing

    /** Wherever they have come to, since they go on from there to the fortress. */
    override fun landings(state: CatanState, seat: Seat) = setOf(state.shipsFrom(quests[seat.index].port, seat).last().second)

    /** The first ship from the port that is not a warship becomes one. */
    override fun knighted(state: CatanState): CatanState? = with(state) {
        shipsFrom(quests[turn.index].port, turn).map { it.first }.firstOrNull { it !in warships }?.let { copy(own = this@Pirates.copy(warships = warships + it)).telling("gets a warship") }
    }

    /** The fleet goes a hex at a time, as many as the lower die has, before the lands give anything, and an attack on a fortress is settled once its die lies still. */
    override fun unfolded(state: CatanState): CatanState = with(state) {
        when {
            phase == Phase.Storming -> stormed()
            pirate == null || phase == Phase.Raiding(0) -> produced()
            else -> sailed((phase as? Phase.Raiding)?.left ?: dice.min())
        }
    }

    private fun CatanState.sailed(left: Int): CatanState {
        val now = copy(pirate = round[(round.indexOf(pirate) + 1) % round.size], phase = Phase.Raiding(left - 1))

        return if (left > 1 || now.pirate == calm) now else now.raided()
    }

    /** Whoever is weaker than the fleet loses a card, and another for each city, and whoever is stronger takes one from the bank. */
    private fun CatanState.raided(): CatanState {
        val attacked = builtBy(pirate!!).associateWith { strength(this, it) - dice.min() }.ifEmpty { return this }
        val (weaker, stronger) = listOf(attacked.filterValues { it < 0 }.keys, attacked.filterValues { it > 0 }.keys)
        fun those(seats: Set<Seat>) = seats.joinToString(" and ") { it.named }
        val told = if (weaker.isNotEmpty()) "The pirates raid ${those(weaker)}" else if (stronger.isNotEmpty()) "The pirates lose to ${those(stronger)}" else "The pirates can't beat ${those(attacked.keys)}"

        return weaker.fold(this) { state, seat -> state.losing(seat, 1 + built(seat, isCity = true).size) }.copy(notice = Notice(told)).mining(stronger.associateWith { 1 }, then = phase)
    }

    private fun CatanState.losing(seat: Seat, count: Int): CatanState {
        val random = Random(seed)

        return holding(seat, hand(seat).shuffled(random).drop(count)).copy(seed = random.nextLong())
    }

    /** Once its ships have come to its fortress, a seat may end its turn with an attack on it. */
    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        val fortress = quests[turn.index].fortress

        if (onlyBuilds || quests[turn.index].lairs == 0 || fortress !in landings(this, turn)) emptyList()
        else listOf(Piles.corner(fortress).let { Move.Flip(it, it) }.then { withdrawn().thrown(1).copy(phase = Phase.Storming, notice = Notice("attacks the pirates", turn)) })
    }

    override fun ask(state: CatanState) = if (choices(state).isEmpty()) "" else "Attack your fortress last"

    /**
     * With more warships than the die has, a lair is gone, and with the last of them the fortress is a settlement. Else the ships nearest it are, one for as
     * many and two for fewer, but never a warship: those are nearest the port, and at most as many as a die shows.
     */
    private fun CatanState.stormed(): CatanState {
        val quest = quests[turn.index]
        val lead = strength(this, turn) - dice.single()
        val lost = if (lead > 0) emptyList() else shipsFrom(quest.port, turn).map { it.first }.takeLast(if (lead == 0) 1 else 2)
        val now = if (lead > 0) this@Pirates.copy(quests = quests.with(turn, quest.copy(lairs = quest.lairs - 1))) else this@Pirates
        val isTaken = now.quests[turn.index].lairs == 0
        val told = if (isTaken) "takes the fortress" else if (lead > 0) "drives some pirates away" else "loses ${if (lead == 0) "a ship" else "2 ships"} to the pirates"
        val after = copy(
            own = now, routes = routes - lost.toSet(), buildings = if (isTaken) buildings + (quest.fortress to Building(turn)) else buildings,
            pirate = pirate.takeIf { now.quests.any { it.lairs > 0 } }, phase = Phase.Playing, notice = Notice(told, turn),
        )

        return if (after.isOver) after else after.turnOver()
    }

    override fun won(state: CatanState, seat: Seat) = super.won(state, seat)?.takeIf { quests[seat.index].lairs == 0 }
}

/**
 * Lays out the fortress of each color, where its ships land on the way there, its first settlement and the ship beside that, and the [round] of the fleet.
 * There is no robber. Victory points are knights here, or with 3 players, of whom none is white, out of the game.
 */
internal fun pirates(round: List<Int>, calm: Int? = null, vararg quests: Pair<Color, String>): Chart.(CatanState) -> CatanState = { state ->
    val colors = if (state.seats.size == 3) COLORS.takeLast(4) - Color.WHITE else state.colors
    val starts = colors.map { quests.toMap().getValue(it).split(", ") }
    val ports = starts.map { (_, _, port, _) -> corners(port).single() }

    state.copy(
        colors = colors, robber = null,
        deck = if (state.seats.size == 3) state.deck - POINT_CARDS else state.deck.map { if (it in POINT_CARDS) Print.KNIGHT else it },
        buildings = ports.zip(state.seats).associate { (port, seat) -> port to Building(seat) },
        routes = starts.zip(state.seats).associate { (start, seat) -> sides(start.last()).single() to Laid(seat, Build.SHIP) },
        own = Pirates(starts.zip(ports) { (fortress, landing), port -> Quest(port, corners(landing).single(), corners(fortress).single()) }, round.map(hexes::get), calm?.let(hexes::get)),
    )
}
