package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.reached
import com.sqftware.gamenight.table.then
import kotlinx.serialization.Serializable

private val RANKS = listOf(Build.KNIGHT, Build.STRONG_KNIGHT, Build.MIGHTY_KNIGHT)

/** Of a [seat], as strong as its [rank], and of use only while it [isActive]. One that [isFresh] was activated in this part of a turn, and acts from the next on, and each is promoted once in one. */
@Serializable
data class Knight(val seat: Seat, val rank: Int = 1, val isActive: Boolean = false, val isFresh: Boolean = false, val isPromoted: Boolean = false) {
    val build get() = RANKS[rank - 1]
    val isGreatest get() = rank == RANKS.size

    val rested get() = copy(isFresh = false, isPromoted = false)

    /** Unless it was before, when it may still act. */
    val activated get() = if (isActive) this else copy(isActive = true, isFresh = true)

    val promoted get() = copy(rank = rank + 1, isPromoted = true)
}

internal fun CatanState.knightsOf(seat: Seat) = realm.knights.filterValues { it.seat == seat }

/** How strong the active knights of [seat] are together. */
internal fun CatanState.strength(seat: Seat) = knightsOf(seat).values.filter { it.isActive }.sumOf { it.rank }

internal fun CatanState.stationing(corner: Corner, knight: Knight) = ruled { copy(knights = knights + (corner to knight)) }

internal fun CatanState.dismissing(corner: Corner) = ruled { copy(knights = knights - corner) }

/** Where a knight of [seat] may be put: at any empty corner that a road of its comes to. */
internal fun CatanState.posts(seat: Seat = turn) = scenario.routes.flatMap { sidesOf(seat, it) }.flatMap { it.ends }.distinct().filter(::isEmpty)

internal fun CatanState.recruiting(seat: Seat = turn) = posts(seat).map { corner -> Spot(Build.KNIGHT, Piles.corner(corner), seat) { stationing(corner, Knight(seat)) } }

/** A knight of the next rank goes in the place of each that may be promoted: once in a turn, and to a mighty one only with a fortress. */
internal fun CatanState.promoting(seat: Seat = turn) = knightsOf(seat).filterValues { !it.isPromoted && (it.rank == 1 || it.rank == 2 && hasAbility(seat, Area.POLITICS)) }
    .map { (corner, knight) -> Spot(knight.promoted.build, Piles.corner(corner), seat) { stationing(corner, knight.promoted) } }

/** A touch on an inactive knight activates it for a card of grain. */
internal fun CatanState.activating(): List<Choice<CatanState>> = if (!affords(ACTIVATION)) emptyList() else knightsOf(turn).filterValues { !it.isActive }.map { (corner, knight) ->
    corner.touched.then { withdrawn().paid(ACTIVATION).stationing(corner, knight.activated).copy(notice = Notice("activates a knight", turn)) }
}

internal val ACTIVATION = listOf(Resource.GRAIN)

internal val Corner.touched get() = Piles.corner(this).touched

/** Every empty corner that the roads of [seat] lead to from this one, past nothing of anyone else's, and those that it could be if it were for a knight that [gives way][isFree]. */
private fun CatanState.roadsFrom(from: Corner, seat: Seat, isFree: (Corner) -> Boolean = ::isEmpty): List<Corner> {
    fun next(at: Corner) = if (at != from && isBlocked(at, seat)) emptyList() else island.sidesAt(at).filter { routes[it]?.seat == seat }.map { it.other(at) }

    return (from.reached(::next) - from).filter(isFree)
}

/** Where each knight of the mover's that may act could go, to an empty corner or in the place of a weaker one of another's. */
internal fun CatanState.marching(): Map<Corner, List<Corner>> = if (phase != Phase.Playing || !hasRolled || onlyBuilds) emptyMap() else {
    knightsOf(turn).filterValues { it.isActive && !it.isFresh }.mapValues { (from, knight) ->
        roadsFrom(from, turn) { at -> isEmpty(at) || realm.knights[at]?.let { it.seat != turn && it.rank < knight.rank } == true }
    }
}

/** Each moves, or if the robber is beside it drives that away, and is no longer active. */
internal fun CatanState.acting(): List<Choice<CatanState>> = marching().flatMap { (from, places) ->
    fun acts(to: PileId, acted: CatanState.(Knight) -> CatanState) = Move.Play(Piles.corner(from), listOf(0), to).then {
        val knight = realm.knights.getValue(from)

        withdrawn().dismissing(from).acted(knight.copy(isActive = false))
    }

    places.map { to -> acts(Piles.corner(to)) { marched(it, to) } } +
        listOfNotNull(robber?.takeIf { realm.hasLanded && it in from.hexes }?.let { hex -> acts(Piles.number(hex)) { stationing(from, it).copy(notice = Notice("drives the robber away", turn)).robbing() } })
}

private fun CatanState.marched(knight: Knight, to: Corner): CatanState {
    val other = realm.knights[to]
    val now = stationing(to, knight)

    return if (other == null) now.copy(notice = Notice("moves a knight", turn)).withLongestRoad() else now.displacing(other, to)
}

/** Another's [knight] goes from [from] to where its player likes along their own roads, or the mover if nobody plays it, at once where there is only one place, or with none to its supply. */
internal fun CatanState.displacing(knight: Knight, from: Corner): CatanState {
    val now = copy(notice = Notice("drives off ${oneOf("knight", knight.seat)}", turn))
    val places = roadsFrom(from, knight.seat)

    return when (places.size) {
        0 -> now.withLongestRoad()
        1 -> now.stationing(places.single(), knight).withLongestRoad()
        else -> now.copy(phase = Posting(knight, places, by = if (knight.seat in neutrals) turn else knight.seat))
    }
}

/** A [knight] is off the board until it is put on one of these [places], [by] its player as a rule, who may leave it there if it [isSpare]. */
@Serializable
internal data class Posting(val knight: Knight, val places: List<Corner>, val by: Seat = knight.seat, val isSpare: Boolean = false) : Phase.Aside {
    override val due get() = setOf(by)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        places.map { to -> Move.Play(Piles.placing(seat), listOf(0), Piles.corner(to)).then { stationing(to, knight).withLongestRoad() } } + if (isSpare) listOf(Say.done.then { this }) else emptyList()
    }

    override fun ask(state: CatanState, seat: Seat) = if (isSpare) "Place your knight" else if (seat == knight.seat) "Your knight is driven off: move it" else "Place the knight that you drove off"

    override fun piece(state: CatanState, seat: Seat) = state.token(knight)
}
