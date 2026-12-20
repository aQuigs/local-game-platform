package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.without
import kotlin.random.Random

/** The token with no fish on it but the old boot. */
internal const val BOOT = 0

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

/**
 * The fishing [grounds], each around a corner of the coast with the number that it yields on, and the tokens, by how many fish each shows: those face
 * down, the next first, those [spent], and what each seat has caught. Whoever has the [boot] needs a point more to win.
 */
data class Fishery(val grounds: Map<Corner, Int>, val pool: List<Int>, val spent: List<Int> = emptyList(), val catches: List<List<Int>>, val boot: Seat? = null) : Own {
    override fun won(state: CatanState, seat: Seat) = super.won(state, seat)?.takeIf { seat != boot || state.points(seat) > state.scenario.winning }

    /** The last settlement that a seat starts with earns it a token as well, if there are fish by it. */
    override fun reached(state: CatanState, before: CatanState): CatanState {
        val placing = before.phase as? Phase.Placing ?: return state
        val settled = (state.buildings.keys - before.buildings.keys).singleOrNull()

        return if (settled == null || before.turn in placing.later || waters(state, settled).isEmpty()) state else state.catching(before.turn)
    }

    /**
     * Before the lands give anything, each settlement by fish with the number rolled catches a token, and each city two, but nobody any where there are too few
     * for all. A seat with as many as it may have can swap one instead.
     */
    override fun unfolded(state: CatanState): CatanState {
        val owed = state.fromRoller.associateWith { seat -> state.buildings.entries.filter { it.value.seat == seat }.sumOf { (corner, building) -> waters(state, corner).count { state.roll in it } * if (building.isCity) 2 else 1 } }
        val caught = owed.mapValues { (seat, count) -> minOf(count, FULL - catches[seat.index].size) }
        if (caught.values.sum() > pool.size + spent.size) return state.telling("there are too few fish for everyone").produced()

        val now = caught.entries.fold(state) { all, (seat, count) -> generateSequence(all) { it.catching(seat) }.elementAt(count) }.produced()

        return now.swapping(owed.keys.filterTo(mutableSetOf()) { owed.getValue(it) > caught.getValue(it) })
    }

    /** The numbers that each ground and lake by [corner] yields on, but for a lake with the robber on it. */
    private fun waters(state: CatanState, corner: Corner): List<Set<Int>> =
        grounds.filterKeys { notch -> state.island.shore(notch).any { corner in it.ends } }.values.map(::setOf) +
            corner.hexes.filter { it != state.robber }.mapNotNull { state.island.terrain[it]?.numbers?.ifEmpty { null } }

    /** To spend fish, and to give the boot to anyone with at least as many points that all can see. */
    override fun choices(state: CatanState): List<Choice<CatanState>> = with(state) {
        if (!hasRolled || onlyBuilds) return emptyList()

        Favor.entries.filter { isInReach(it, turn) }.map { favor -> Piles.favor(favor).touched.then { granted(favor) } } +
            heirs(state).map { seat -> Move.Play(Piles.boot(turn), listOf(0), Piles.hand(seat)).then { copy(own = copy(boot = seat), notice = Notice("gives ${seat.named} the old boot", turn)) } }
    }

    private fun heirs(state: CatanState) = if (boot == state.turn) state.others.filter { state.publicPoints(it) >= state.publicPoints(state.turn) } else emptyList()

    override fun ask(state: CatanState) = if (heirs(state).isEmpty()) "" else "You may give the old boot away"
}

internal val CatanState.fishery get() = own as Fishery

/** Whether [seat] can pay for [favor], and that would do anything. */
internal fun CatanState.isInReach(favor: Favor, seat: Seat): Boolean = fishery.catches[seat.index].sum() >= favor.fish && when (favor) {
    Favor.ROBBER -> robber != null
    Favor.THEFT -> (seats - seat).any { hand(it).isNotEmpty() }
    Favor.SUPPLY -> Resource.RAW.any { bank(it) > 0 }
    Favor.ROAD -> left(seat, Build.ROAD) > 0 && openSides(seat, Build.ROAD).isNotEmpty()
    Favor.DEVELOPMENT -> deck.isNotEmpty()
}

private fun CatanState.granted(favor: Favor): CatanState = withdrawn().spending(favor.fish).run {
    when (favor) {
        Favor.ROBBER -> copy(robber = null).telling("the robber leaves")
        Favor.THEFT -> takingFrom(seats)
        Favor.SUPPLY -> copy(phase = Phase.YearOfPlenty(1, card = null))
        Favor.ROAD -> copy(phase = Phase.RoadBuilding(1, card = null))
        Favor.DEVELOPMENT -> drawing().telling("gets a development card")
    }
}

/** With [fish] of the mover's paid, for which there is no change: by the tokens that waste the least, and the fewest of those. */
private fun CatanState.spending(fish: Int): CatanState {
    val sets = fishery.catches[turn.index].fold(listOf(emptyList<Int>())) { sets, token -> sets + sets.map { it + token } }
    val paid = sets.filter { it.sum() >= fish }.minWith(compareBy({ it.sum() }, { it.size }))

    return copy(own = fishery.run { copy(spent = spent + paid, catches = catches.with(turn, catches[turn.index].without(paid))) }, notice = Notice("spends $fish fish", turn))
}

/** With the next token for [seat], of those spent once there are no others. */
private fun CatanState.catching(seat: Seat): CatanState {
    val random = Random(seed)
    val now = if (fishery.pool.isEmpty()) copy(seed = random.nextLong(), own = fishery.copy(pool = fishery.spent.shuffled(random), spent = emptyList())) else this
    val token = now.fishery.pool.first()
    val left = now.fishery.run { copy(pool = pool.drop(1)) }

    return if (token == BOOT) now.copy(own = left.copy(boot = seat), notice = Notice("catches the old boot", seat)) else now.copy(own = left.copy(catches = left.catches.with(seat, (left.catches[seat.index] + token).sorted())))
}

/** On to what those that are [full] do, if there is a token to swap for. */
private fun CatanState.swapping(full: Set<Seat>) = if (full.isEmpty() || fishery.run { pool + spent }.isEmpty()) this else copy(phase = Swapping(full))

/** Each of those [due] a token that has as many as it may puts one of them with those spent for the next, or keeps what it has. */
internal data class Swapping(override val due: Set<Seat>) : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat) = with(state) {
        fishery.catches[seat.index].distinct().map { token ->
            Move.Play(Piles.fish(seat), listOf(token - 1), Piles.spent).then { catching(seat).copy(notice = Notice("swaps a fish token", seat)).run { parted(seat, token) }.swapping(due - seat) }
        } + Say.no.then { swapping(due - seat) }
    }

    override fun ask(state: CatanState, seat: Seat) = "Swap a fish token for the next?"
}

private fun CatanState.parted(seat: Seat, token: Int) = copy(own = fishery.run { copy(spent = spent + token, catches = catches.with(seat, catches[seat.index] - token)) })

/**
 * The island of a [box] with a lake in place of each desert, none on the coast, a fishing ground with each of the [numbers] wherever two lands meet at the
 * coast with no harbor, and so many [tokens] of each number of fish.
 */
internal class Shoals(private val box: Box, private val numbers: List<Int>, private val tokens: List<Int>) : Waters {
    override val hasPirate get() = false

    override fun dealt(random: Random, isVaried: Boolean): Island {
        val island = generateSequence { box.layout.dealt(random, shuffled = false) }.first { it.deserts.all { hex -> hex.beside.all(it.land::contains) } }

        return island.copy(terrain = island.terrain + island.deserts.zip(listOf(Terrain.LAKE, Terrain.FAR_LAKE)), robber = null)
    }

    override fun begun(state: CatanState): CatanState = with(state) {
        val random = Random(seed)
        val harbored = island.harbors.keys.flatMap { it.ends }
        val notches = island.corners.filter { it !in harbored && it.hexes.count(island.land::contains) == 2 }
        val pool = tokens.flatMapIndexed { at, count -> List(count) { at + 1 } } + BOOT

        copy(seed = random.nextLong(), own = Fishery(notches.zip(numbers.shuffled(random)).toMap(), pool.shuffled(random), catches = seats.map { emptyList() }))
    }
}
