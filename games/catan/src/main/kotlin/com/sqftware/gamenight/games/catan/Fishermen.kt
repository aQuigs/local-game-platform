package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The token with no fish on it but the old boot. */
internal const val BOOT = 0

/** What each of two players starts with in place of trade tokens. */
private val STARTING_FISH = listOf(1, 1, 2, 2, 3)

/** The most tokens with fish that a seat may have. */
private const val FULL = 7

/** What so many [fish] are good for, as the overview card has it. */
enum class Favor(val fish: Int, val title: String) {
    ROBBER(2, "Robber leaves"),
    THEFT(3, "Steal a card"),
    SUPPLY(4, "Any resource"),
    ROAD(5, "Free road"),
    DEVELOPMENT(7, "Development"),
}

/** The numbers that each lake yields fish on, the first in every game and the other in a larger one, in the order of their pictures. */
internal val LAKES = listOf(setOf(2, 3, 11, 12), setOf(4, 10))

/**
 * The fishing [grounds], each around a corner of the coast with the number that it yields on, the [lakes] with all of theirs, and the tokens, by how many
 * fish each shows: those face down, the next first, those [spent], and what each seat has caught. Whoever has the [boot] needs a point more to win.
 */
@Serializable
data class Fishery(val grounds: Map<Corner, Int>, val lakes: Map<Hex, Set<Int>>, val pool: List<Int>, val spent: List<Int> = emptyList(), val catches: List<List<Int>>, val boot: Seat? = null) : Own {
    override fun tile(hex: Hex, terrain: Terrain) = lakes[hex]?.let(::lakeToken)

    override fun told(state: CatanState, seat: Seat) = "Tokens" to catches[seat.index].size

    override fun won(state: CatanState, seat: Seat) = super.won(state, seat)?.takeIf { seat != boot || state.points(seat) > state.winning }

    /** The last settlement that a seat starts with earns it a token as well, if there are fish by it, but not where everyone starts with some. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val placing = state.phase as? Phase.Placing ?: return state

        return if (state.duel == null && state.turn !in placing.later && waters(state).any { (corners, _) -> placing.settlement in corners }) state.catching(state.turn) else state
    }

    /**
     * Before the lands give anything, each settlement by fish with the number rolled catches a token, and each city two, but nobody any where there are too few
     * for all. A seat with as many as it may have can swap one instead.
     */
    override fun unfolded(state: CatanState): CatanState {
        val due = waters(state).filter { (_, numbers) -> state.roll in numbers }.flatMap { (corners, _) -> corners.mapNotNull(state.buildings::get) }.flatMap { building -> List(if (building.isCity) 2 else 1) { building.seat } }
        val owed = state.fromRoller.associateWith { seat -> due.count(seat::equals) }
        if (owed.entries.sumOf { (seat, count) -> minOf(count, FULL - catches[seat.index].size) } > pool.size + spent.size) return state.telling("there are too few fish for everyone").produced()

        val full = mutableSetOf<Seat>()
        val now = owed.entries.fold(state) { all, (seat, count) ->
            // One at a time, since the boot is none of those there is room for
            val draws = generateSequence(all) { now -> now.takeIf { it.hasRoom(seat) }?.catching(seat) }.take(count + 1).toList()

            if (draws.size <= count) full += seat
            draws.last()
        }

        return now.produced().swapping(full)
    }

    /** The corners by each ground and each lake, but for one with the robber on it, and the numbers it yields on. */
    private fun waters(state: CatanState): List<Pair<Collection<Corner>, Set<Int>>> =
        grounds.map { (notch, number) -> state.island.shore(notch).flatMapTo(mutableSetOf()) { it.ends } to setOf(number) } +
            lakes.filterKeys { it != state.robber }.map { (lake, numbers) -> lake.corners to numbers }

    /** To spend fish, and to give the boot to anyone with at least as many points that all can see. */
    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (onlyBuilds) return emptyList()

        Favor.entries.filter { isInReach(it, turn) }.map { favor -> Piles.favor(favor).touched.then { granted(favor) } } +
            heirs(state).map { seat -> Move.Play(Piles.boot(turn), listOf(0), Piles.hand(seat)).then { copy(own = copy(boot = seat), notice = Notice("gives ${seat.named} the old boot", turn)) } }
    }

    private fun heirs(state: CatanState) = if (boot == state.turn && state.hasRolled) state.others.filter { state.publicPoints(it) >= state.publicPoints(state.turn) } else emptyList()

    override fun ask(state: CatanState) = if (heirs(state).isEmpty()) "" else "You may give the old boot away"
}

internal val CatanState.fishery get() = own as Fishery

internal fun CatanState.fished(change: Fishery.() -> Fishery) = copy(own = fishery.change())

/** Whether [seat] can pay for [favor], and that would do anything, but not while everyone only builds. */
internal fun CatanState.isInReach(favor: Favor, seat: Seat): Boolean = !onlyBuilds && fishery.catches[seat.index].sum() >= price(favor, seat) && when (favor) {
    Favor.ROBBER -> robber != null
    Favor.THEFT -> (seats - seat).any { hand(it).isNotEmpty() }
    Favor.SUPPLY -> Resource.RAW.any { bank(it) > 0 }
    Favor.ROAD -> damaged(seat) != null || left(seat, Build.ROAD) > 0 && openSides(seat, Build.ROAD).isNotEmpty()
    Favor.DEVELOPMENT -> deck.isNotEmpty()
}

/** Of two players, whoever has fewer points pays a fish less. */
private fun CatanState.price(favor: Favor, seat: Seat) = favor.fish - if (isBehind(seat)) 1 else 0

private fun CatanState.granted(favor: Favor): CatanState = withdrawn().spending(price(favor, turn)).run {
    when (favor) {
        Favor.ROBBER -> copy(robber = null).telling("the robber leaves")
        Favor.THEFT -> takingFrom(seats)
        Favor.SUPPLY -> rewarding(listOf(turn), "for your fish")
        Favor.ROAD -> copy(phase = Phase.RoadBuilding(1, card = null))
        Favor.DEVELOPMENT -> drawing().telling("gets a development card")
    }
}

/** With [fish] of the mover's paid, for which there is no change: by the tokens that waste the least, and the fewest of those. */
private fun CatanState.spending(fish: Int): CatanState {
    val sets = fishery.catches[turn.index].fold(listOf(emptyList<Int>())) { sets, token -> sets + sets.map { it + token } }
    val paid = sets.filter { it.sum() >= fish }.minWith(compareBy({ it.sum() }, { it.size }))

    return parted(turn, paid).copy(notice = Notice("spends $fish fish", turn))
}

/** Whether [seat] may have one more, and there is any. */
private fun CatanState.hasRoom(seat: Seat) = fishery.run { catches[seat.index].size < FULL && (pool + spent).isNotEmpty() }

/** With the next token for [seat]. */
private fun CatanState.catching(seat: Seat): CatanState {
    val now = turnedOver()
    val token = now.fishery.pool.first()
    val left = now.fished { copy(pool = pool.drop(1)) }.turnedOver()

    return if (token == BOOT) left.fished { copy(boot = seat) }.copy(notice = Notice("catches the old boot", seat)) else left.fished { copy(catches = catches.with(seat, (catches[seat.index] + token).sorted())) }
}

/** With those spent mixed and face down again as soon as there are no others. */
private fun CatanState.turnedOver(): CatanState {
    if (fishery.pool.isNotEmpty()) return this
    val random = Random(seed)

    return fished { copy(pool = spent.shuffled(random), spent = emptyList()) }.copy(seed = random.nextLong())
}

/** On to what those that are [full] do, if there is a token to swap for. */
private fun CatanState.swapping(full: Set<Seat>) = if (full.isEmpty() || fishery.run { pool + spent }.isEmpty()) this else copy(phase = Swapping(full))

/** Each of those [due] a token that has as many as it may puts one of them with those spent for the next, or keeps what it has. */
@Serializable
internal data class Swapping(override val due: Set<Seat>) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat) = with(state) {
        fishery.catches[seat.index].distinct().map { token ->
            Move.Play(Piles.fish(seat), listOf(token - 1), Piles.spent).then { copy(notice = Notice("swaps a fish token", seat)).catching(seat).parted(seat, listOf(token)).swapping(due - seat) }
        } + Say.no.then { swapping(due - seat) }
    }

    override fun ask(state: CatanState, seat: Seat) = "Swap a fish token for the next?"
}

private fun CatanState.parted(seat: Seat, tokens: List<Int>) = fished { copy(spent = spent + tokens, catches = catches.with(seat, catches[seat.index].without(tokens))) }

/**
 * The island of a [box] with a lake in place of each desert, none on the coast, a fishing ground with each of the [numbers] wherever two lands meet at the
 * coast with no harbor, and so many [tokens] of each number of fish.
 */
internal class Shoals(private val box: Box, private val numbers: List<Int>, private val tokens: List<Int>) : Waters {
    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island {
        val island = generateSequence { box.layout.dealt(random, shuffled = false) }.first { it.deserts.all { hex -> hex.beside.all(it.land::contains) } }

        return island.copy(terrain = island.terrain + island.deserts.associateWith { Terrain.LAKE }, robber = null)
    }

    override fun begun(state: CatanState): CatanState = with(state) {
        val random = Random(seed)
        val harbored = island.harbors.keys.flatMap { it.ends }
        val notches = island.corners.filter { it !in harbored && it.hexes.count(island.land::contains) == 2 }
        val catches = seats.map { if (duel == null) emptyList() else STARTING_FISH }
        val pool = (tokens.flatMapIndexed { at, count -> List(count) { at + 1 } } + BOOT).without(catches.flatten())

        val lakes = island.land.filter { island.terrain[it] == Terrain.LAKE }

        copy(seed = random.nextLong(), duel = duel?.copy(tokens = emptyList()), own = Fishery(notches.zip(numbers.shuffled(random)).toMap(), lakes.zip(LAKES).toMap(), pool.shuffled(random), catches = catches))
    }
}
