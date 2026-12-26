package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The corners of an oasis that its arrows point to, clockwise from its top. */
private val ARROWS = listOf(1, 3, 5)

/** Each card of these is a vote. */
private val VOTES = setOf(Resource.WOOL, Resource.GRAIN)

/**
 * The [camels] that have come from the [oases], by the path each stands on and the corner it faces, of so many in [all]. A caravan [starts] on each of these paths,
 * and goes on from where its last camel faces, which is one of the [heads]. Whoever's part it is [hasBuilt] what the next camel comes for, once that part is over.
 */
@Serializable
data class Caravans(
    private val oases: Set<Hex>, private val all: Int, private val starts: Map<Side, Corner>,
    val camels: Map<Side, Corner> = emptyMap(), private val heads: Set<Corner> = emptySet(), val hasBuilt: Boolean = false,
) : Own {
    /** How many are yet to join any. */
    val left get() = all - camels.size

    override fun tile(hex: Hex, terrain: Terrain) = oasisToken.takeIf { hex in oases }

    /** One for each building between two camels. */
    override fun points(state: CatanState, seat: Seat) = state.buildings.count { (corner, building) -> building.seat == seat && state.island.sidesAt(corner).count(camels::contains) > 1 }

    override fun told(state: CatanState, seat: Seat) = if (state.phase is Vote) "Votes" to state.votes(seat) else null

    override fun length(side: Side) = if (side in camels) 2 else 1

    /** Each path that the next camel may stand on, and the corner it would face. Where two caravans could take the same path, the one that moved last does. */
    fun places(island: Island): Map<Side, Corner> =
        if (left == 0) emptyMap() else (starts + heads.flatMap { head -> island.sidesAt(head).map { it to it.other(head) } }) - camels.keys

    /** With a camel [on] one of its [places], on which every caravan that has come to it goes on as one. */
    fun joined(on: Side, island: Island): Caravans {
        val to = places(island).getValue(on)

        return copy(camels = camels + (on to to), heads = heads - on.other(to) + to)
    }

    override fun reach(state: CatanState): Set<PileId> = (state.phase as? Vote)?.places(state)?.keys.orEmpty().mapTo(mutableSetOf(), Piles::path)

    override fun reached(state: CatanState, before: CatanState) = if (before.isSetUp && state.buildings != before.buildings) state.led { copy(hasBuilt = true) } else state

    /** A camel comes for what its player built in this part, or where everyone builds after a turn, one for all that they built, on which the roller has the last word. */
    override fun partOver(state: CatanState): CatanState = with(state) {
        if (!hasBuilt || onlyBuilds && follower != null) turnOver() else withdrawn().led { copy(hasBuilt = false) }.voting()
    }

    override fun unfolded(state: CatanState) = if (state.phase is Counting) state.counted(state.phase) else super.unfolded(state)
}

internal val CatanState.caravans get() = own as Caravans

internal fun CatanState.led(change: Caravans.() -> Caravans) = copy(own = caravans.change())

/** The path of the next camel is voted on, or chosen by whoever the vote leaves it to, while everyone sees where it may go. */
@Serializable
internal sealed interface Vote : Phase {
    /** The path that each who has a say has pointed at. */
    val sides: Map<Seat, Side> get() = emptyMap()

    fun places(state: CatanState): Map<Side, Corner> = state.caravans.places(state.island)

    /** What [seat] has to place goes on any of those. */
    fun placed(state: CatanState, seat: Seat, then: (Side, Corner) -> CatanState) = places(state).map { (side, to) -> Move.Play(Piles.placing(seat), listOf(0), Piles.path(side)).then { then(side, to) } }
}

/** How many cards [seat] has laid down to vote with. */
internal fun CatanState.votes(seat: Seat) = if (phase is Vote) setOutBy(seat).size else 0

/** Everyone in turn from whoever built, or from the roller where everyone has built after its turn. */
private val CatanState.voters get() = inTurnFrom(if (onlyBuilds) roller else turn)

/** Whoever has laid down the most votes, or where several have as many, or nobody any, the first of the [voters]. */
private val CatanState.decider get() = seats.singleOrNull { setOutBy(it).size == setOut.maxOf { votes -> votes.size } } ?: voters.first()

/** Unless there is but one place left for a camel, or none. */
private fun CatanState.voting(): CatanState {
    val places = caravans.places(island).keys

    return when (places.size) {
        0 -> turnOver()
        1 -> joined(places.single(), Notice("A camel goes to the only place left"))
        else -> bidding(voters)
    }
}

/** On to the next of those [waiting] to vote who has any card, which all can see. */
private fun CatanState.bidding(waiting: List<Seat>): CatanState {
    val left = waiting.dropWhile { hand(it).isEmpty() }

    return if (left.isEmpty()) tallied() else copy(phase = Bidding(left))
}

/** Each of those [waiting], in turn, lays down what it votes with, once. */
@Serializable
internal data class Bidding(val waiting: List<Seat>) : Phase.Aside, Vote {
    override val due get() = setOf(waiting.first())

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        val cards = hand(seat).indices.filter { hand(seat)[it] in VOTES }
        fun bid(votes: List<Resource>) = settingOut(seat, votes).copy(notice = Notice(if (votes.isEmpty()) "doesn't vote" else "votes with ${votes.counted}", seat)).bidding(waiting.drop(1))

        listOfNotNull(
            Move.Play(Piles.hand(seat), cards, Piles.setOut(seat), most = cards.size).then { bid(it.positions.map(hand(seat)::get)) }.takeIf { cards.isNotEmpty() },
            Say.abstain.then { bid(emptyList()) },
        )
    }

    override fun ask(state: CatanState, seat: Seat) = "Vote on the next camel's path"
}

/**
 * Whoever has more votes than everyone else together has its way at once, as does whoever comes first if nobody has any. Or else all who voted point at a path.
 * Of two players, whoever has more votes places two camels, or each of them one.
 */
private fun CatanState.tallied(): CatanState {
    val all = setOut.sumOf { it.size }
    val hasMost = 2 * setOutBy(decider).size > all

    return copy(
        phase = when {
            duel != null -> Leading(decider, next = if (hasMost) decider else voters.last())
            all == 0 || hasMost -> Leading(decider)
            else -> Siding(voters.filter { setOutBy(it).isNotEmpty() })
        },
    )
}

/** Each of those [waiting], in turn, points at the path that all of its votes are for. */
@Serializable
internal data class Siding(val waiting: List<Seat>, override val sides: Map<Seat, Side> = emptyMap()) : Phase.Aside, Vote {
    override val due get() = setOf(waiting.first())

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        placed(this, seat) { side, _ ->
            val now = sides + (seat to side)

            copy(phase = if (waiting.size == 1) Counting(now) else copy(waiting = waiting.drop(1), sides = now), notice = Notice("points at a path", seat))
        }
    }

    override fun ask(state: CatanState, seat: Seat) = "Point at a path for the camel"

    override fun piece(state: CatanState, seat: Seat) = voteToken(state.color(seat))
}

/** Everyone sees what they all pointed at. */
@Serializable
internal data class Counting(override val sides: Map<Seat, Side>) : Phase.Unfolding, Vote

private fun CatanState.counted(phase: Counting): CatanState {
    val votes = phase.sides.entries.groupingBy { it.value }.fold(0) { sum, (seat) -> sum + setOutBy(seat).size }
    val most = votes.filterValues(votes.values.max()::equals).keys.singleOrNull()

    return if (most == null) copy(phase = Leading(decider, phase.sides), notice = Notice("The vote is tied")) else joined(most, Notice("The camel goes where most votes are"))
}

/** The [decider] places the camel, and [next] another, which is not to go on from the first, at [last], where both place one. */
@Serializable
internal data class Leading(val decider: Seat, override val sides: Map<Seat, Side> = emptyMap(), val next: Seat? = null, val last: Corner? = null) : Phase.Aside, Vote {
    override val due get() = setOf(decider)

    override fun places(state: CatanState) = super.places(state).filter { (side, to) -> side.other(to) != last }

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        placed(this, seat) { side, to -> joined(side, Notice("places a camel", seat), next?.let { Leading(it, last = if (it == decider) to else null) }) }
    }

    override fun ask(state: CatanState, seat: Seat) = if (last != null) "Place another in a different caravan" else if (next == seat) "Place 2 camels, in different caravans" else "Place ${if (next == null) "the" else "a"} camel"

    override fun piece(state: CatanState, seat: Seat) = camelToken
}

/** With the next camel [on] a path, and once there are no [more], the votes back in the bank. It is still part of the turn, which may win it. */
private fun CatanState.joined(on: Side, told: Notice, more: Leading? = null): CatanState {
    val now = copy(phase = Phase.Playing, notice = told).led { joined(on, island) }.withLongestRoad()

    return when {
        now.isOver -> now.voted()
        more == null || more.places(now).isEmpty() -> now.voted().turnOver()
        else -> now.copy(phase = more)
    }
}

private fun CatanState.voted() = copy(setOut = hands.map { emptyList() })

/** The island of a [box] with [oases] in place of its deserts, always at these places, and so many [camels] to come from them. */
internal class Desert(private val box: Box, oases: List<Int>, private val camels: Int) : Waters {
    private val hexes = oases.map(box.layout.land::get).toSet()

    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island =
        box.layout.run { dealt(random, hexes.associateWith { Terrain.OASIS }, rest = first.terrain.values.filter { it.isNumbered }) }.copy(barren = hexes)

    override fun begun(state: CatanState): CatanState = with(state) {
        val starts = hexes.flatMap { hex ->
            ARROWS.map(hex.corners::get).map { corner -> island.sidesAt(corner).single { it !in hex.sides }.let { it to it.other(corner) } }
        }

        copy(own = Caravans(hexes, camels, starts.toMap()))
    }
}
