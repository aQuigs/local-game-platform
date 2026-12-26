package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** How many spaces the barbarians sail before they land. */
internal const val VOYAGE = 7

/** Their ship is there, and they are about to attack. */
@Serializable
internal data object Landed : Phase.Unfolding

/** What the event die brought is over, and the lands have yet to give what the others say. */
@Serializable
internal data object Yielding : Phase.Unfolding

/** What the event die shows: the gate of an area, or for the ship none. */
internal val CatanState.gate: Area? get() = dice.getOrNull(2)?.let { Area.entries.getOrNull(it - 4) }

/** All cities are what the barbarians are after, so many of them as there are. */
internal val CatanState.barbarians get() = buildings.values.count { it.isCity }

/** Of a roll, first the ship sails or a gate opens, then comes whatever that brings, and at last the lands give. */
internal fun CatanState.eventful(): CatanState = when (phase) {
    Phase.Rolled -> gate?.let(::opened) ?: sailed()
    Landed -> attacked()
    else -> yielding()
}

internal fun CatanState.eventPause(): Duration? = when (phase) {
    Landed -> 2.seconds
    Yielding -> if (gate == null && realm.ship > 0) 600.milliseconds else null
    else -> null
}

private fun CatanState.sailed(): CatanState {
    val now = ruled { copy(ship = ship + 1) }

    val isThere = now.realm.ship == VOYAGE

    return now.copy(phase = if (isThere) Landed else Yielding, notice = Notice("The barbarians ${if (isThere) "land" else "sail on"}, $barbarians strong, against ${seats.sumOf(::strength)}"))
}

/** With whatever the lands give, and a card for whoever has an aqueduct and gets none of that. */
internal fun CatanState.yielding(): CatanState {
    val now = produced()
    val dry = seats.filter { roll != 7 && hasAbility(it, Area.SCIENCE) && now.hand(it) == hand(it) }

    return if (dry.isEmpty()) now else now.mining(Phase.Mining(dry.associateWith { 1 }, why = "for your aqueduct"))
}

/** They win if they are stronger than all active knights together. Either way they are gone, and no knight is active any more. */
private fun CatanState.attacked(): CatanState {
    val strengths = seats.associateWith(::strength)
    val after = copy(phase = Yielding).ruled { copy(ship = 0, hasLanded = true, knights = knights.mapValues { it.value.copy(isActive = false) }) }

    return if (barbarians > strengths.values.sum()) after.pillaged(strengths) else after.defended(strengths)
}

/** Of those with a city to lose, which a metropolis never is, whoever gave the least loses one, or all of them who did. */
private fun CatanState.pillaged(strengths: Map<Seat, Int>): CatanState {
    val open = strengths.filterKeys { plainCities(it).isNotEmpty() }
    val losers = open.filterValues { it == open.values.min() }.keys
    if (losers.isEmpty()) return copy(notice = Notice("The barbarians win, but find no city to take"))

    val (choosing, sure) = losers.partition { plainCities(it).size > 1 }
    val now = sure.fold(this) { state, seat -> state.fallen(plainCities(seat).single()) }.copy(notice = Notice("The barbarians win: ${losers.named} ${if (losers.size == 1) "loses" else "lose"} a city"))

    return if (choosing.isEmpty()) now else now.copy(phase = Pillaging(choosing.toSet()))
}

/** A city is a settlement again, without its walls. */
private fun CatanState.fallen(city: Corner): CatanState {
    val building = buildings.getValue(city)

    return copy(buildings = buildings + (city to building.copy(isCity = false, isToppled = left(building.seat, Build.SETTLEMENT) == 0))).ruled { copy(walls = walls - city) }
}

/** Each of those [due] chooses which city it loses. */
@Serializable
internal data class Pillaging(override val due: Set<Seat>) : Phase.Aside {
    override val then get() = Yielding

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        plainCities(seat).map { city -> city.touched.then { fallen(city).run { if (due.size > 1) copy(phase = Pillaging(due - seat)) else this } } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Choose which city you lose"
}

/** Whoever gave the most is a Defender of Catan, and those who gave as much as each other draw a card each, in turn from the roller. */
private fun CatanState.defended(strengths: Map<Seat, Int>): CatanState {
    val best = strengths.values.max()
    val heroes = fromRoller.filter { strengths[it] == best }

    return when {
        best == 0 -> copy(notice = Notice("The barbarians find nothing to take"))
        heroes.size == 1 -> laying(Print.DEFENDER, heroes.single()).copy(notice = Notice("is the Defender of Catan", heroes.single()))
        else -> copy(notice = Notice("Catan holds, and ${heroes.named} did the most")).rewarding(heroes)
    }
}

private fun CatanState.rewarding(heroes: List<Seat>) = if (heroes.isEmpty() || realm.decks.values.all { it.isEmpty() }) this else copy(phase = Rewarding(heroes))

/** The first of the [heroes] draws a progress card of any kind, and then the rest. */
@Serializable
internal data class Rewarding(val heroes: List<Seat>) : Phase.Aside {
    override val then get() = Yielding
    override val due get() = setOf(heroes.first())

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        Area.entries.filter { realm.decks.getValue(it).isNotEmpty() }.map { area ->
            Move.Flip(Piles.deck(area), Piles.held(seat)).then { drawing(seat, area).rewarding(heroes.drop(1)).returning(setOf(seat)) }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Draw any progress card"
}
