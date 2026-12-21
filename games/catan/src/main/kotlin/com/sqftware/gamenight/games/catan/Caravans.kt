package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import kotlin.random.Random

/** The corners of an oasis that its arrows point to, clockwise from its top. */
private val ARROWS = listOf(1, 3, 5)

/** Each card of these is a vote. */
private val VOTES = setOf(Resource.WOOL, Resource.GRAIN)

/**
 * The [camels] that have come from the [oases], by the path each stands on and the corner it faces, of so many in [all]. A caravan [starts] on each of these paths,
 * and goes on from where its last camel faces, which is one of the [heads]. Whoever's part it is [hasBuilt] what the next camel comes for, once that part is over.
 */
data class Caravans(
    private val oases: Set<Hex>, private val all: Int, private val starts: Map<Side, Corner>,
    val camels: Map<Side, Corner> = emptyMap(), private val heads: Set<Corner> = emptySet(), val hasBuilt: Boolean = false,
) : Own {
    /** How many are yet to join any. */
    val left get() = all - camels.size

    override fun tile(hex: Hex) = oasisToken.takeIf { hex in oases }

    /** One for each building between two camels. */
    override fun points(state: CatanState, seat: Seat) = state.buildings.count { (corner, building) -> building.seat == seat && state.island.sidesAt(corner).count(camels::contains) > 1 }

    override fun told(state: CatanState, seat: Seat) = if (state.phase is Vote) "Votes" to state.votes(seat) else null

    override fun length(side: Side) = if (side in camels) 2 else 1

    /** Each path that the next camel may stand on, and the corner it would face. */
    fun places(island: Island): Map<Side, Corner> =
        if (left == 0) emptyMap() else (starts + heads.flatMap { head -> island.sidesAt(head).map { it to it.other(head) } }) - camels.keys

    /** With a camel [on] a path, facing the corner it comes [to], for every caravan that has come to the other. */
    fun joined(on: Side, to: Corner) = copy(camels = camels + (on to to), heads = heads - on.other(to) + to)

    override fun reach(state: CatanState): Set<PileId> = if (state.phase is Vote) places(state.island).keys.mapTo(mutableSetOf(), Piles::path) else emptySet()

    override fun reached(state: CatanState, before: CatanState) = if (before.isSetUp && state.buildings != before.buildings) state.led { copy(hasBuilt = true) } else state

    /** A camel comes for what its player built in this part, or where everyone builds after a turn, one for all that they built, on which the roller has the last word. */
    override fun partOver(state: CatanState): CatanState {
        val over = state.turnOver()

        return if (!hasBuilt || state.onlyBuilds && over.partIn != null) over else state.withdrawn().led { copy(hasBuilt = false) }.voting(first = if (state.onlyBuilds) state.roller else state.turn)
    }

    override fun unfolded(state: CatanState) = if (state.phase is Counting) state.counted(state.phase) else super.unfolded(state)
}

internal val CatanState.caravans get() = own as Caravans

internal fun CatanState.led(change: Caravans.() -> Caravans) = copy(own = caravans.change())

/** On which path the next camel goes is voted for, or by whoever has a say in it chosen, while everyone sees where it may. */
internal sealed interface Vote : Phase {
    /** The path that each who has a say has pointed at. */
    val sides: Map<Seat, Side> get() = emptyMap()
}

/** How many cards [seat] has laid down to vote with. */
internal fun CatanState.votes(seat: Seat) = if (phase is Vote) setOutBy(seat).size else 0

/** From the [first] on, unless there is but one place left for a camel, or none. */
private fun CatanState.voting(first: Seat): CatanState {
    val places = caravans.places(island).keys

    return when (places.size) {
        0 -> turnOver()
        1 -> joined(places.single(), Notice("A camel goes to the only place left"))
        else -> bidding(first, waiting = listOf(first) + (seats - first).inTurnAfter(first))
    }
}

/** On to the next of those [waiting] to vote who has any card, which all can see. */
private fun CatanState.bidding(first: Seat, waiting: List<Seat>): CatanState {
    val left = waiting.dropWhile { hand(it).isEmpty() }

    return if (left.isEmpty()) tallied(first) else copy(phase = Bidding(first, left))
}

/** Each of those [waiting], in turn, lays down what it votes with, once. */
internal data class Bidding(val first: Seat, val waiting: List<Seat>) : Phase.Aside, Vote {
    override val due get() = setOf(waiting.first())

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val cards = hand(seat).indices.filter { hand(seat)[it] in VOTES }
        fun bid(at: List<Int>) = at.map(hand(seat)::get).let { votes ->
            holding(seat, hand(seat).without(votes)).copy(setOut = setOut.with(seat, votes), notice = Notice(if (votes.isEmpty()) "doesn't vote" else "votes with ${votes.counted}", seat)).bidding(first, waiting.drop(1))
        }

        listOfNotNull(
            Move.Play(Piles.hand(seat), cards, Piles.setOut(seat), most = cards.size).then { bid(it.positions) }.takeIf { cards.isNotEmpty() },
            Say.abstain.then { bid(emptyList()) },
        )
    }

    override fun ask(state: CatanState, seat: Seat) = "Vote on the next camel with wool and grain"
}

/** Whoever has more votes than everyone else together has its way, and so does the [first] if nobody has any. Or else all who voted point at a path. */
private fun CatanState.tallied(first: Seat): CatanState {
    val votes = seats.associateWith { setOutBy(it).size }.filterValues { it > 0 }
    val most = votes.values.maxOrNull() ?: 0
    val decider = votes.filterValues(most::equals).keys.singleOrNull() ?: first

    return copy(phase = if (votes.isEmpty() || 2 * most > votes.values.sum()) Leading(decider) else Siding(decider, (listOf(first) + (seats - first).inTurnAfter(first)).filter(votes::contains)))
}

/** Each of those [waiting], in turn, points at the path that all of its votes are for, and where that settles nothing, the [decider] has its way. */
internal data class Siding(val decider: Seat, val waiting: List<Seat>, override val sides: Map<Seat, Side> = emptyMap()) : Phase.Aside, Vote {
    override val due get() = setOf(waiting.first())

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        placed(seat) { side ->
            val now = sides + (seat to side)

            copy(phase = if (waiting.size == 1) Counting(decider, now) else copy(waiting = waiting.drop(1), sides = now), notice = Notice("points at a path", seat))
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Point at a path for the camel"

    override fun piece(state: CatanState, seat: Seat) = voteToken(state.color(seat)).takeIf { seat in due }
}

/** Everyone sees what they all pointed at. */
internal data class Counting(val decider: Seat, override val sides: Map<Seat, Side>) : Phase.Unfolding, Vote

private fun CatanState.counted(phase: Counting): CatanState {
    val votes = phase.sides.entries.groupingBy { it.value }.fold(0) { sum, (seat) -> sum + setOutBy(seat).size }
    val most = votes.filterValues(votes.values.max()::equals).keys.singleOrNull()

    return if (most == null) copy(phase = Leading(phase.decider, phase.sides), notice = Notice("The vote is tied")) else joined(most, Notice("The camel goes where most votes are"))
}

/** The [decider] places the camel. */
internal data class Leading(val decider: Seat, override val sides: Map<Seat, Side> = emptyMap()) : Phase.Aside, Vote {
    override val due get() = setOf(decider)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { placed(seat) { side -> joined(side, Notice("places a camel", seat)) } }

    override fun ask(state: CatanState, seat: Seat) = "Place the camel"

    override fun piece(state: CatanState, seat: Seat) = camelToken.takeIf { seat == decider }
}

private fun CatanState.placed(seat: Seat, then: (Side) -> CatanState) = caravans.places(island).keys.map { side -> Move.Play(Piles.placing(seat), listOf(0), Piles.path(side)).then { then(side) } }

/** With the next camel [on] a path, and the votes back in the bank. It is still part of the turn, which may win it. */
private fun CatanState.joined(on: Side, told: Notice): CatanState {
    val now = copy(phase = Phase.Playing, setOut = hands.map { emptyList() }, notice = told).led { joined(on, places(island).getValue(on)) }.withLongestRoad()

    return if (now.isOver) now else now.turnOver()
}

/** The island of a [box] with [oases] in place of its deserts, always at these places, and so many [camels] to come from them. */
internal class Desert(private val box: Box, private val oases: List<Int>, private val camels: Int) : Waters {
    private val hexes get() = oases.map(box.layout.land::get)

    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island =
        box.layout.run { dealt(random, hexes.associateWith { Terrain.OASIS }, rest = first.terrain.values.filter { it.isNumbered }) }.copy(robber = null, barren = hexes.toSet())

    override fun begun(state: CatanState): CatanState = with(state) {
        val starts = hexes.flatMap { hex ->
            ARROWS.map(hex.corners::get).map { corner -> (island.sidesAt(corner) - hex.sides.toSet()).single().let { it to it.other(corner) } }
        }

        copy(own = Caravans(hexes.toSet(), camels, starts.toMap()))
    }
}
