package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/** How many cards lie under the new year, for nobody to know which don't come before it. */
private const val UNKNOWN = 5

/** The event cards yet to be turned over in place of a roll, the next first, and those that have been this year. */
data class Events(val deck: List<Print>, val turned: List<Print> = emptyList()) {
    /** The one that says what the lands go by. */
    internal val open: Event? get() = turned.lastOrNull()?.let(EVENTS::getValue)

    internal companion object {
        fun shuffled(random: Random): Events {
            val cards = EVENTS.flatMap { (card, event) -> List(event.count) { card } }.shuffled(random)

            return Events(cards.dropLast(UNKNOWN) + Print.NEW_YEAR + cards.takeLast(UNKNOWN))
        }
    }
}

/** What so many event cards alike have: the [number] of a roll, and what [happens] before the lands go by that, if anything does. */
internal class Event(val number: Int, val count: Int = 1, val happens: (CatanState.() -> CatanState)? = null)

/** There are as many of each number as there are ways to roll it with two dice. An epidemic is seen to as the lands give, and a 7 is any other. */
internal val EVENTS: Map<Print, Event> = mapOf(
    Print.PLENTIFUL_YEAR to Event(2) { rewarding(seats, "for the plentiful year") },
    Print.CONFLICT to Event(3) { profiting(largest ?: foremost(::army).singleOrNull()) },
    Print.LABOR_3 to Event(3),
    Print.ROBBER_FLEES to Event(4, count = 2) { fled() },
    Print.LABOR_4 to Event(4),
    Print.TOURNAMENT to Event(5) { rewarding(foremost(::army), "for the tournament") },
    Print.TRADE_ADVANTAGE to Event(5) { profiting(longest ?: foremost { seat -> routes.values.count { it.seat == seat } }.singleOrNull()) },
    Print.LABOR_5 to Event(5, count = 2),
    Print.EARTHQUAKE to Event(6) { quaking(seats.filterTo(mutableSetOf()) { damaged(it) == null && roads(it).isNotEmpty() }) },
    Print.GOOD_NEIGHBORS to Event(6) { neighboring(seats.filterTo(mutableSetOf(), ::hasCards)) },
    Print.EPIDEMIC_6 to Event(6),
    Print.LABOR_6 to Event(6, count = 2),
    Print.ROBBER_ATTACKS to Event(7, count = 6),
    Print.EPIDEMIC_8 to Event(8),
    Print.LABOR_8 to Event(8, count = 4),
    Print.CALM_SEAS_9 to Event(9) { calmed() },
    Print.LABOR_9 to Event(9, count = 3),
    Print.NEIGHBORLY_ASSISTANCE_10 to Event(10) { assisting() },
    Print.LABOR_10 to Event(10, count = 2),
    Print.NEIGHBORLY_ASSISTANCE_11 to Event(11) { assisting() },
    Print.LABOR_11 to Event(11),
    Print.CALM_SEAS_12 to Event(12) { calmed() },
    Print.NEW_YEAR to Event(0, count = 0) { renewed().turningOver() },
)

/** On which a city gives no more than a settlement. */
internal val CatanState.isEpidemic get() = events?.turned?.lastOrNull().let { it == Print.EPIDEMIC_6 || it == Print.EPIDEMIC_8 }

/** Everyone reads the card before what it says happens. */
internal data object Turned : Phase.Unfolding

/** The mover has turned over the next card, with dice only for what else goes by those. */
internal fun CatanState.turningOver(): CatanState = events!!.run {
    val card = deck.first()
    val now = copy(events = Events(deck.drop(1), turned + card), dice = emptyList()).run { if (own.needsDice && card != Print.NEW_YEAR) thrown(own.dice) else this }

    now.copy(hasRolled = true, phase = if (EVENTS.getValue(card).happens == null) Phase.Rolled else Turned, notice = Notice("turns over ${card.word}", turn))
}

private fun CatanState.renewed(): CatanState {
    val random = Random(seed)

    return copy(events = Events.shuffled(random), seed = random.nextLong())
}

/** What the card says, and after that what its number brings, at once if nothing came of the card. */
internal fun CatanState.happening(): CatanState {
    val rolled = copy(phase = Phase.Rolled)
    val now = events!!.open!!.happens!!(rolled)

    return if (now == rolled) own.unfolded(rolled) else now
}

private fun CatanState.hasCards(seat: Seat) = hand(seat).cards.isNotEmpty()

/** Its knights that count for an event. */
private fun CatanState.army(seat: Seat) = own.army(this, seat)

/** The roads of [seat] that aren't bridges. */
private fun CatanState.roads(seat: Seat) = sidesOf(seat, Build.ROAD) - own.crossings

/** A resource of their choice for each of [those]. */
private fun CatanState.rewarding(those: Collection<Seat>, why: String) = mining(Phase.Mining(those.associateWith { 1 }, then = phase, why))

private fun CatanState.calmed() = rewarding(foremost { harbors(it).size }, "for your harbors")

/** The robber goes to a desert, or beside the board where there is none. */
private fun CatanState.fled(): CatanState {
    val deserts = island.open.filter { island.terrain[it] == Terrain.DESERT }

    return if (scenario.hasRobber) copy(robber = robber.takeIf(deserts::contains) ?: deserts.firstOrNull()) else this
}

/** [taker] takes a card at random from anyone. */
private fun CatanState.profiting(taker: Seat?): CatanState {
    val victims = if (taker == null) emptyList() else (seats - taker).filter(::hasCards)

    return if (victims.size > 1) copy(phase = Profiting(taker!!)) else victims.fold(this) { state, victim -> state.profited(taker!!, victim) }
}

private fun CatanState.profited(taker: Seat, victim: Seat) = robbedOf(victim, to = taker).copy(notice = Notice("$STOLE ${victim.named}", taker))

/** What an event has some of the seats do before the lands go by its number. */
internal sealed interface Eventful : Phase.Aside {
    override val then get() = Phase.Rolled
}

internal data class Profiting(val taker: Seat) : Eventful {
    override val due get() = setOf(taker)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { (seats - seat).filter(::hasCards).map { victim -> Move.Point(victim).then { profited(seat, victim) } } }

    override fun ask(state: CatanState, seat: Seat) = "Choose whom to take a card from"
}

/** Any one card of [seat]'s, given to one place, and what that [comes] to. */
private fun CatanState.eachOf(seat: Seat, to: PileId, comes: CatanState.(Resource) -> CatanState): List<Choice<CatanState>> =
    hand(seat).cards.mapIndexed { at, card -> Move.Play(Piles.hand(seat), listOf(at), to).then { comes(card) } }

/** Whoever has the most points that all can see gives a card to someone who has fewer. */
private fun CatanState.assisting(): CatanState {
    val best = foremost(::publicPoints)

    return assisting(best.filterTo(mutableSetOf(), ::hasCards), seats - best)
}

private fun CatanState.assisting(due: Set<Seat>, poorer: List<Seat>) = if (due.isEmpty() || poorer.isEmpty()) this else copy(phase = Assisting(due, poorer))

/** Each of those it is [due] from chooses a card and which of the [poorer] gets it. */
internal data class Assisting(override val due: Set<Seat>, val poorer: List<Seat>) : Eventful {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        poorer.flatMap { other -> eachOf(seat, to = Piles.hand(other)) { giving(seat, listOf(it), to = other).copy(notice = Notice("gives ${other.named} a card", seat)).assisting(due - seat, poorer) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Give a card to someone with fewer points"
}

/** A card for a neighbor is on its way there, which only whoever gives it sees. */
internal sealed interface Passing : Phase

private fun CatanState.neighboring(due: Set<Seat>) = if (due.isEmpty()) this else copy(phase = Neighboring(due))

/** Each of those it is [due] from sets out a card for the player to their left. */
internal data class Neighboring(override val due: Set<Seat>) : Eventful, Passing {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        eachOf(seat, to = Piles.setOut(seat)) { settingOut(seat, listOf(it)).copy(phase = if (due.size > 1) Neighboring(due - seat) else Given) }
    }

    override fun ask(state: CatanState, seat: Seat) = "Give ${seat.after(state.hands.size).named} a card"
}

/** They all have, and the cards go on at once, for nobody to pass on what they get. */
internal data object Given : Phase.Unfolding, Passing

internal fun CatanState.passedOn(): CatanState =
    seats.fold(copy(setOut = hands.map { emptyList() }, phase = Phase.Rolled, notice = Notice("Everyone's card goes to their left"))) { state, seat -> state.gaining(seat.after(hands.size), setOutBy(seat)) }

private fun CatanState.quaking(due: Set<Seat>) = if (due.isEmpty()) this else copy(phase = Quaking(due))

/** Each of those [due] turns a road of its own sideways. */
internal data class Quaking(override val due: Set<Seat>) : Eventful {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        roads(seat).map { side -> Piles.side(side).touched.then { copy(routes = routes + (side to routes.getValue(side).copy(isDamaged = true)), notice = Notice("has a damaged road", seat)).quaking(due - seat) } }
    }

    override fun ask(state: CatanState, seat: Seat) = "Choose which of your roads is damaged"
}

/** The road of [seat] that has yet to be repaired, before which it builds no other. */
internal fun CatanState.damaged(seat: Seat): Side? = routes.entries.firstOrNull { (_, laid) -> laid.seat == seat && laid.isDamaged }?.key

/** A touch on it to repair it, or on the button that says so where nothing else can be done. */
internal fun repair(road: Side) = Piles.side(road).touched.copy(word = "Repair road")

/** That of the mover's damaged road, and what it [comes] to. */
internal fun CatanState.repairing(comes: CatanState.() -> CatanState): List<Choice<CatanState>> =
    listOfNotNull(damaged(turn)?.let { road -> repair(road).then { copy(routes = routes + (road to Laid(turn, Build.ROAD))).comes() } })
