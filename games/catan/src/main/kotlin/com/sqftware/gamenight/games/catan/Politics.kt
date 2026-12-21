package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with

/** What each politics card is for. */
internal val POLITICS = mapOf(
    Print.BISHOP to Use({ realm.hasLanded }) { copy(phase = Preaching) },
    Print.DESERTER to On("Choose whose knight deserts", { deserting() }, { it.touch }) { if (it is Deserting) deserting(it) else deserted((it as Weakest).at) },
    Print.DIPLOMAT to Use({ openRoads().isNotEmpty() }) { copy(phase = Recalling) },
    Print.INTRIGUE to On("Choose a knight to drive off", { intruders() }, { it.touched }) { ousted(it) },
    Print.SABOTEUR to Use({ sabotaged().isNotEmpty() }) { copy(phase = Phase.Discarding(sabotaged(), toRob = false)) },
    Print.SPY to On("Choose whose progress cards to see", { others.filter { heldBy(it).isNotEmpty() } }, Move::Point) { copy(phase = Spying(it)) },
    Print.WARLORD to Use({ knightsOf(turn).values.any { !it.isActive } }) { ruled { copy(knights = knights.mapValues { (_, knight) -> if (knight.seat == turn) knight.activated else knight }) } },
    Print.WEDDING to Use({ guests().isNotEmpty() }) {
        val (all, some) = guests().toList().partition { (seat, count) -> hand(seat).size == count }

        all.fold(this) { state, (seat) -> state.giving(seat, hand(seat)) }.feasting(some.toMap())
    },
)

/** The robber moves, and takes a card of everyone it comes to for the mover. */
internal data object Preaching : Phase.Aside {
    override val isOnLand get() = true

    override fun choices(state: CatanState, seat: Seat) = state.movingRobber { hex ->
        val victims = builtBy(hex).filter { it != turn && hand(it).isNotEmpty() }

        victims.fold(this) { now, other -> now.robbedOf(other) }.run { if (victims.isEmpty()) this else telling("$STOLE ${victims.named}") }
    }

    override fun ask(state: CatanState, seat: Seat) = "Move the robber"
}

/** Whose knight a Deserter may be, by what chooses it. */
internal sealed interface Deserter {
    val touch: Move
}

/** One of a color that nobody plays, for which it is always the weakest. */
private class Weakest(val at: Corner) : Deserter {
    override val touch get() = at.touched
}

private fun CatanState.deserting(): List<Deserter> = others.filter { knightsOf(it).isNotEmpty() }.map(::Deserting) +
    neutrals.map(::knightsOf).flatMap { all -> all.filterValues { it.rank == all.values.minOf(Knight::rank) }.keys }.map(::Weakest)

private fun CatanState.deserting(phase: Deserting) = knightsOf(phase.victim).keys.let { if (it.size == 1) deserted(it.single()) else copy(phase = phase) }

/** [victim] chooses which of its knights leaves. */
internal data class Deserting(val victim: Seat) : Phase.Aside, Deserter {
    override val touch get() = Move.Point(victim)

    override val due get() = setOf(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { knightsOf(victim).keys.map { corner -> corner.touched.then { deserted(corner) } } }

    override fun ask(state: CatanState, seat: Seat) = "Choose which knight deserts you"
}

/** The knight at [corner] goes to its supply, and the mover may put one as strong and as active on the board, or a basic one where it has none of those left. */
private fun CatanState.deserted(corner: Corner): CatanState {
    val knight = realm.knights.getValue(corner)
    val now = dismissing(corner).withLongestRoad().copy(notice = if (knight.seat in neutrals) Notice("takes ${oneOf("knight", knight.seat)}", turn) else Notice("loses a knight", knight.seat))
    val like = listOf(knight.rank, 1).map { Knight(turn, it, knight.isActive) }.firstOrNull { now.left(turn, it.build) > 0 }

    return if (like == null || now.posts().isEmpty()) now else now.copy(phase = Posting(like, now.posts(), isSpare = true))
}

/** An open road goes back to its player, and if that is the mover it may go somewhere else. */
internal data object Recalling : Phase.Aside {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        openRoads().map { side -> Piles.side(side).touched.then { recalled(side) } }
    }

    private fun CatanState.recalled(side: Side): CatanState {
        val owner = routes.getValue(side).seat
        val now = copy(routes = routes - side, notice = Notice(if (owner == turn) "takes up a road" else "removes ${oneOf("road", owner)}", turn))

        return if (owner == turn) now.copy(phase = Relaying) else now.withLongestRoad()
    }

    override fun ask(state: CatanState, seat: Seat) = "Choose an open road"
}

/** The Longest Road is not looked at until the road is down again. */
internal data object Relaying : Phase.Aside {
    override fun spots(state: CatanState) = state.laying(Build.ROAD).map { spot -> spot.then { now, _ -> now.withLongestRoad() } }

    override fun choices(state: CatanState, seat: Seat) = listOf(Say.done.then { state.withLongestRoad() })

    override fun ask(state: CatanState, seat: Seat) = "Place the road again, or leave it"
}

/** Where a knight of another's stands on a road of the mover's. */
private fun CatanState.intruders() = realm.knights.filter { (corner, knight) -> knight.seat != turn && island.sidesAt(corner).any { routes[it]?.seat == turn } }.keys

private fun CatanState.ousted(corner: Corner) = dismissing(corner).displacing(realm.knights.getValue(corner), corner)

/** Half the cards of each with as many points as the mover, or more. */
private fun CatanState.sabotaged() = others.filter { points(it) >= points(turn) }.associateWith { hand(it).size / 2 }.filterValues { it > 0 }

/** One of the progress cards of [victim], or none. */
internal data class Spying(val victim: Seat) : Taking {
    override val pile get() = Piles.held(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        heldBy(victim).mapIndexed { at, card ->
            Move.Play(Piles.heldOut, listOf(at), Piles.held(turn)).then {
                parting(victim, at).run { copy(held = held.with(turn, heldBy(turn) + card), notice = Notice("takes a progress card from ${victim.named}", turn)) }
            }
        } + Say.no.then { this }
    }

    override fun ask(state: CatanState, seat: Seat) = "Take a card from ${victim.named}"
}

/** Two cards, or as many as they have, from each with more points than the mover. */
private fun CatanState.guests() = others.filter { points(it) > points(turn) }.associateWith { minOf(2, hand(it).size) }.filterValues { it > 0 }

private fun CatanState.feasting(owed: Map<Seat, Int>) = if (owed.isEmpty()) this else copy(phase = Giving(owed))

/** Each gives the mover so many cards that it has [owed] since a wedding. */
internal data class Giving(val owed: Map<Seat, Int>) : Phase.Aside {
    override val due get() = owed.keys

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        listOf(
            Move.Play(Piles.hand(seat), hand(seat).indices.toList(), Piles.hand(turn), most = owed.getValue(seat)).then { play ->
                giving(seat, play.positions.map(hand(seat)::get)).feasting(owed.less(seat, play.positions.size))
            },
        )
    }

    override fun ask(state: CatanState, seat: Seat) = owed.getValue(seat).let { "Give ${state.turn.named} ${if (it == 1) "a card" else "$it cards"}" }
}
