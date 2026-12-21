package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** So many barbarians conquer a hex, and no more land on it. */
internal const val HORDE = 3

/** How many different numbers they land at for each settlement and city. */
private const val LANDINGS = 3

/** How many paths a knight rides in a part of a turn, or at most for a card. */
private const val RIDE = 3
private const val FARTHEST = 5

/** What takes a knight farther, or a wagon. */
internal val FODDER = listOf(Resource.GRAIN)

/** What a seat gets for a knight that falls, or for a prisoner that it rolled for and lost. */
private val COMFORT = List(3) { Resource.GOLD }

/** The cards of the scenario, each played as it is bought. */
internal val ORDERS = List(14) { Print.KNIGHTHOOD } + listOf(Print.SWIFT_KNIGHT, Print.TREASON, Print.CAPTURE).flatMap { card -> List(4) { card } }

/** A knight of [seat], on a path, which has [ridden] so many in this part of a turn. */
data class Rider(val seat: Seat, val ridden: Int = 0) {
    /** Whether so many [paths] more cost it the card. */
    fun tires(paths: Int) = ridden <= RIDE && ridden + paths > RIDE
}

/** So many [barbarians] of an [army] are on each hex of the coast, clockwise from the first of the [castles]. The [riders] drive them off, and each seat keeps those it takes as [prisoners]. */
data class Invasion(private val army: Int, private val castles: List<Hex>, val barbarians: Map<Hex, Int>, val prisoners: List<Int>, val riders: Map<Side, Rider> = emptyMap()) : Own {
    /** Where knights set out, and none may stay. */
    val gates = castles.flatMapTo(mutableSetOf()) { it.sides }

    override val conquered = barbarians.filterValues { it == HORDE }.keys

    /** Those yet to land. */
    val afloat get() = army - barbarians.values.sum() - prisoners.sum()

    override fun tile(hex: Hex) = castles.indexOf(hex).takeIf { it >= 0 }?.let(::castleToken)

    /** Two prisoners are worth a point. */
    override fun points(state: CatanState, seat: Seat) = prisoners[seat.index] / 2

    override fun used(state: CatanState, seat: Seat, build: Build) = if (build == Build.RIDER) riders.values.count { it.seat == seat } else 0

    override fun army(state: CatanState, seat: Seat) = used(state, seat, Build.RIDER)

    /** Barbarians land for each settlement and each city that is built. */
    override fun reached(state: CatanState, before: CatanState) = if (before.isSetUp && state.buildings != before.buildings) state.copy(phase = Landing()) else state

    override fun bought(state: CatanState) = state.ordered()

    override fun unfolded(state: CatanState) = when (val phase = state.phase) {
        is Landing -> state.landed(phase)
        is Battling -> if (phase.at == null) state.battling() else state.fallen(phase.at)
        else -> state.produced()
    }

    override fun pause(state: CatanState) = if (state.phase == Landing()) 500.milliseconds else super.pause(state)

    /** Whether or not the mover has the grain for it, which would tell everyone that it does. */
    override fun reach(state: CatanState): Set<PileId> = with(state) {
        when (phase) {
            Riding -> rides(isFed = true).values.flatMap { it.keys }.mapTo(mutableSetOf(), Piles::path)
            is Betraying -> betrayals(phase.moved).mapTo(mutableSetOf()) { (_, to) -> Piles.barbarians(to) }
            else -> emptySet()
        }
    }

    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) { if (hasRolled && rides().isNotEmpty()) listOf(Say.ride.then { withdrawn().copy(phase = Riding) }) else emptyList() }

    /** Once no knight is left at a castle, the barbarians are fought. */
    override fun partOver(state: CatanState) = with(state) { if (areWaiting()) withdrawn().copy(phase = Riding) else battling() }
}

internal val CatanState.invasion get() = own as Invasion

internal fun CatanState.invaded(change: Invasion.() -> Invasion) = copy(own = invasion.change())

/** With so many barbarians [more] on [hex]. */
internal fun CatanState.massing(hex: Hex, more: Int) = invaded { copy(barbarians = barbarians + (hex to barbarians.getValue(hex) + more)) }

/** The mover has built, and barbarians land for that at different [numbers] of the coast, the last of them once its dice lie still. They have [come] to these. */
internal data class Landing(val numbers: List<Int> = emptyList(), val come: List<Int> = emptyList()) : Phase.Unfolding

/** One goes on each hex with the number rolled last that isn't conquered, while there are any. */
private fun CatanState.landed(landing: Landing): CatanState {
    val number = landing.numbers.lastOrNull()
    val shores = invasion.barbarians.keys.filter { island.numbers[it] == number && it !in invasion.conquered }.take(invasion.afloat)
    val come = landing.come + if (shores.isEmpty()) emptyList() else listOf(number!!)
    val now = shores.fold(this) { state, hex -> state.massing(hex, 1) }.run { if (number == null) this else copy(notice = Notice(if (come.isEmpty()) "No barbarians land" else "Barbarians land at ${come.map(Int::toString).listed()}")) }
    if (landing.numbers.size == LANDINGS) return now.copy(phase = Phase.Playing)

    return generateSequence(now.thrown(2)) { it.thrown(2) }.map { it to it.dice.sum() }.first { (_, sum) -> sum != 7 && sum !in landing.numbers }.let { (thrown, sum) -> thrown.copy(phase = Landing(landing.numbers + sum, come)) }
}

/** The [card] that the mover has just bought lies played until it has done what that says. */
internal interface Order : Phase.Aside, Phase.Progress

/** It is played as it is bought, and the cards are shuffled again once all have been. */
private fun CatanState.ordered(told: String = "buys"): CatanState {
    val card = deck.first()
    val now = copy(deck = deck.drop(1), notice = Notice("$told ${card.word}", turn)).run { if (deck.isEmpty()) reshuffled() else this }

    return when (card) {
        Print.TREASON -> now.gaining(turn, List(2) { Resource.GOLD }).betraying(emptySet())
        Print.CAPTURE -> if (invasion.barbarians.values.all { it == 0 }) now.ordered("finds nobody for ${card.word}, then buys") else now.copy(phase = Capturing)
        else -> now.copy(phase = Mustering(card)).run { if (spots.isEmpty()) now.telling("has no knight left") else this }
    }
}

private fun CatanState.reshuffled(): CatanState {
    val random = Random(seed)

    return copy(deck = scenario.developments(seats.size).shuffled(random), seed = random.nextLong())
}

/** A knight goes on a side of a castle, or by one [card] on any path. */
internal data class Mustering(override val card: Print) : Order {
    override fun spots(state: CatanState) = with(state) {
        val paths = (if (card == Print.KNIGHTHOOD) invasion.gates else island.sides) - invasion.riders.keys

        inStock(paths.map { side -> Spot(Build.RIDER, Piles.path(side)) { invaded { copy(riders = riders + (side to Rider(turn))) }.copy(notice = Notice(Build.RIDER.told, turn)) } })
    }

    override fun ask(state: CatanState, seat: Seat) = if (card == Print.KNIGHTHOOD) "Place a knight at the castle" else "Place a knight on any path"
}

/** The mover has two barbarians each go from one hex to another, of which none of those they have [moved] between is one again. */
internal data class Betraying(val moved: Set<Hex>) : Order {
    override val card get() = Print.TREASON

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        betrayals(moved).map { (from, to) ->
            Move.Play(from?.let(Piles::barbarians) ?: Piles.supply, listOf(from?.let { invasion.barbarians.getValue(it) - 1 } ?: 0), Piles.barbarians(to)).then {
                val now = (if (from == null) this else massing(from, -1)).massing(to, 1).copy(notice = Notice("moves a barbarian", turn))

                if (moved.isEmpty()) now.betraying(setOfNotNull(from, to)) else now
            }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Move ${if (moved.isEmpty()) "a barbarian" else "another barbarian"} to another hex"
}

private fun CatanState.betraying(moved: Set<Hex>) = copy(phase = if (betrayals(moved).isEmpty()) Phase.Playing else Betraying(moved))

/** From each hex with barbarians, or where there aren't two of those from the ones yet to land, to each that they haven't conquered. The first leaves another to be second. */
private fun CatanState.betrayals(moved: Set<Hex>): List<Pair<Hex?, Hex>> = with(invasion) {
    val camps = barbarians.filterValues { it > 0 }.keys - moved
    val from = camps.ifEmpty { if (afloat > 0) setOf(null) else emptySet() }

    from.flatMap { camp -> (barbarians.keys - conquered - moved - setOfNotNull(camp)).filter { moved.isNotEmpty() || camps.size != 2 || it !in camps }.map { camp to it } }
}

/** The mover takes any barbarian prisoner. */
internal data object Capturing : Order {
    override val card get() = Print.CAPTURE

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        invasion.barbarians.filterValues { it > 0 }.keys.map { hex ->
            Piles.barbarians(hex).touched.then { massing(hex, -1).imprisoning(mapOf(turn to 1)).copy(notice = Notice("takes a prisoner", turn)) }
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Take any barbarian prisoner"
}

private fun CatanState.imprisoning(each: Map<Seat, Int>) = invaded { copy(prisoners = prisoners.mapIndexed { at, count -> count + (each[Seat(at)] ?: 0) }) }

/** The mover has traded and built, and now moves its knights. */
internal data object Riding : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val rides = rides()

        rides.flatMap { (from, places) -> places.map { (to, paths) -> Move.Play(Piles.path(from), listOf(0), Piles.path(to)).then { ridden(from, to, paths) } } } +
            if (areWaiting(rides)) emptyList() else listOf(endTurn.then { own.partOver(this) })
    }

    override fun ask(state: CatanState, seat: Seat) = with(state) {
        val rides = rides()
        val isTired = rides.any { (from, places) -> invasion.riders.getValue(from).tires(places.values.min()) }

        if (areWaiting(rides)) "Move your knights off the castle" else if (isTired) "${FARTHEST - RIDE} more paths cost a grain" else "Move your knights up to $RIDE paths"
    }
}

/** Where each knight of the mover's may still ride to, past anything, and by how many paths: what costs a card only once nothing else is left. Whoever only builds moves none but those it has just placed. */
private fun CatanState.rides(isFed: Boolean = affords(FODDER)): Map<Side, Map<Side, Int>> = with(invasion) {
    riders.filter { (from, rider) -> rider.seat == turn && (!onlyBuilds || rider.ridden > 0 || from in gates) }.mapValues { (from, rider) ->
        fun open(paths: Int) = within(paths - rider.ridden, from) { side -> side.ends.flatMap(island::sidesAt) }.filterKeys { it !in riders && it !in gates }

        open(RIDE).ifEmpty { if (rider.ridden > RIDE || isFed) open(FARTHEST) else emptyMap() }
    }.filterValues { it.isNotEmpty() }
}

/** Whether a knight of the mover's has yet to leave a castle. */
private fun CatanState.areWaiting(rides: Map<Side, Map<Side, Int>> = rides()) = rides.keys.any(invasion.gates::contains)

private fun CatanState.ridden(from: Side, to: Side, paths: Int): CatanState {
    val rider = invasion.riders.getValue(from)

    return (if (rider.tires(paths)) paid(FODDER) else this).invaded { copy(riders = riders - from + (to to rider.copy(ridden = rider.ridden + paths))) }.copy(phase = Riding, notice = Notice("moves a knight", turn))
}

/** The mover's part is over, and one hex after another is freed, once the die has said which knights around the one [at] hand have fallen. */
internal data class Battling(val at: Hex? = null) : Phase.Unfolding

/** On to the next hex around which more knights stand, whoever's they are, than barbarians on it, or else the turn passes. As knights only fall, none is passed over that could be freed later. */
private fun CatanState.battling(): CatanState {
    val at = invasion.barbarians.entries.firstOrNull { (hex, count) -> count in 1 until hex.sides.count(invasion.riders::contains) }?.key ?: return invaded { copy(riders = riders.mapValues { it.value.copy(ridden = 0) }) }.turnOver()

    return withdrawn().freed(at).thrown(1).copy(phase = Battling(at))
}

/**
 * Each seat with a knight around [hex] takes a barbarian prisoner, and whoever has the most there any one left over. Where several have as many, or there are too
 * few for everyone, they roll for those, and whoever gets none of them is paid gold.
 */
private fun CatanState.freed(hex: Hex): CatanState {
    val count = invasion.barbarians.getValue(hex)
    val knights = hex.sides.mapNotNull { invasion.riders[it]?.seat }.groupingBy { it }.eachCount()
    val each = count / knights.size
    val over = count % knights.size
    val rivals = if (over == 0) emptySet() else if (each == 0) knights.keys else knights.filterValues { it == knights.values.max() }.keys
    val random = Random(seed)
    val lucky = rivals.shuffled(random).take(over)
    val sorry = rivals - lucky.toSet()

    val taken = knights.mapValues { (seat) -> each + if (seat in lucky) 1 else 0 }.filterValues { it > 0 }
    val told = taken.entries.mapIndexed { at, (seat, its) -> "${seat.named} ${if (at == 0) "takes $its ${if (its == 1) "prisoner" else "prisoners"}" else "$its"}" } + sorry.map { "${it.named} ${COMFORT.size} gold" }

    return sorry.fold(massing(hex, -count).imprisoning(taken)) { state, seat -> state.gaining(seat, COMFORT) }.copy(seed = random.nextLong(), notice = Notice(told.listed()))
}

/** Of the knights around [hex], those on the two sides that the castle has beside the number on the die, and across from it, go back to their players. */
private fun CatanState.fallen(hex: Hex): CatanState {
    // From 1 to its upper left clockwise, where its sides begin at the upper right
    val sides = listOf(dice.single() + 1, dice.single() + 4).map { hex.sides[it % hex.sides.size] }
    val lost = sides.mapNotNull { invasion.riders[it]?.seat }
    val told = if (lost.isEmpty()) "No knight falls" else "${lost.distinct().named} ${if (lost.distinct().size == 1) "loses" else "each lose"} ${if (lost.distinct().size < lost.size) "2 knights" else "a knight"} for gold"

    return lost.fold(invaded { copy(riders = riders - sides.toSet()) }) { state, seat -> state.gaining(seat, COMFORT) }.copy(phase = Battling(), notice = Notice(told))
}

/** The island of a [box] whose [numbers] always lie the same, in rows from the top left with the letter of each land that has none, its [coast] and what lies [inland] at random, and an [army] of barbarians, of whom one is on each 2 and 12 of the coast. */
internal class Frontier(private val box: Box, private val numbers: String, private val coast: String, private val inland: String, private val army: Int) : Waters {
    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island = with(box.layout) {
        val lands = listOf(coast, inland).map { it.toList().shuffled(random).toMutableList() }
        val hexes = land.zip(numbers.split(' ')).joinToString(" ") { (hex, number) -> if (number.toIntOrNull() == null) number else "${lands[if (isCoast(hex)) 0 else 1].removeFirst()}$number" }

        printed(hexes, first.harbors.values.shuffled(random))
    }

    override fun begun(state: CatanState): CatanState {
        val castles = state.island.terrain.filterValues { it == Terrain.CASTLE }.keys.toList()
        val around = box.layout.run { spiral(castles.first()).filter(::isCoast) }.reversed().filter(state.island.numbers::contains)
        val own = Invasion(army, castles, around.associateWith { if (state.island.numbers[it] in setOf(2, 12)) 1 else 0 }, state.seats.map { 0 })

        return state.copy(own = own)
    }
}
