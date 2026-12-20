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
    Print.DESERTER to Against("Choose whose knight deserts", { others.filter { knightsOf(it).isNotEmpty() } }) { other ->
        knightsOf(other).keys.let { if (it.size == 1) deserted(it.single()) else copy(phase = Deserting(other)) }
    },
    Print.DIPLOMAT to Use({ openRoads().isNotEmpty() }) { copy(phase = Recalling) },
    Print.INTRIGUE to Use({ intruders().isNotEmpty() }) { intruders().let { if (it.size == 1) ousted(it.single()) else copy(phase = Plotting) } },
    Print.SABOTEUR to Use({ sabotaged().isNotEmpty() }) { copy(phase = Phase.Discarding(sabotaged(), toRob = false)) },
    Print.SPY to Against("Choose whose progress cards to see", { others.filter { heldBy(it).isNotEmpty() } }) { copy(phase = Spying(it)) },
    Print.WARLORD to Use({ knightsOf(turn).values.any { !it.isActive } }) { ruled { copy(knights = knights.mapValues { (_, knight) -> if (knight.seat == turn) knight.activated else knight }) } },
    Print.WEDDING to Use({ guests().isNotEmpty() }) { guests().toList().fold(copy(phase = Phase.Playing)) { state, (seat, count) -> state.married(seat, count) } },
)

/** The robber moves, and takes a card of everyone it comes to for the mover. */
internal data object Preaching : Using {
    override val isOnLand get() = true

    override fun choices(state: CatanState, seat: Seat) = state.movingRobber { hex -> builtBy(hex).filter { it != turn && hand(it).isNotEmpty() }.fold(this) { now, other -> now.robbedOf(other) }.copy(phase = Phase.Playing) }

    override fun ask(state: CatanState, seat: Seat) = "Move the robber"
}

/** [victim] chooses which of its knights leaves. */
internal data class Deserting(val victim: Seat) : Using {
    override val due get() = setOf(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { knightsOf(victim).keys.map { corner -> corner.touched.then { deserted(corner) } } }

    override fun ask(state: CatanState, seat: Seat) = "Choose which knight deserts you"
}

/** The knight at [corner] goes to its supply, and the mover may put one as strong and as active on the board, or a basic one where it has none of those left. */
private fun CatanState.deserted(corner: Corner): CatanState {
    val knight = realm.knights.getValue(corner)
    val now = dismissing(corner).withLongestRoad().copy(phase = Phase.Playing, notice = Notice("loses a knight", knight.seat))
    val like = listOf(knight.rank, 1).map { Knight(turn, it, knight.isActive) }.firstOrNull { now.left(turn, it.build) > 0 }

    return if (like == null || now.posts().isEmpty()) now else now.copy(phase = Enlisting(like))
}

internal data class Enlisting(override val knight: Knight) : Using, Posting {
    override fun spots(state: CatanState) = state.posting(knight).map { spot -> spot.then { now, _ -> now.copy(phase = Phase.Playing).withLongestRoad() } }

    override fun choices(state: CatanState, seat: Seat) = listOf(Say.done.then { state.copy(phase = Phase.Playing) })

    override fun ask(state: CatanState, seat: Seat) = "Place your knight"
}

/** An open road goes back to its player, and if that is the mover it may go somewhere else. */
internal data object Recalling : Using {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        openRoads().map { side -> Piles.side(side).touched.then { recalled(side) } }
    }

    private fun CatanState.recalled(side: Side): CatanState {
        val owner = routes.getValue(side).seat
        val now = copy(routes = routes - side, notice = Notice(if (owner == turn) "takes up a road" else "removes a road of ${owner.named}", turn))

        return if (owner == turn) now.copy(phase = Relaying) else now.copy(phase = Phase.Playing).withLongestRoad()
    }

    override fun ask(state: CatanState, seat: Seat) = "Choose an open road"
}

/** The Longest Road is not looked at until the road is down again. */
internal data object Relaying : Using {
    override fun spots(state: CatanState) = state.laying(Build.ROAD).map { spot -> spot.then { now, _ -> now.relaid() } }

    override fun choices(state: CatanState, seat: Seat) = listOf(Say.done.then { state.relaid() })

    private fun CatanState.relaid() = copy(phase = Phase.Playing).withLongestRoad()

    override fun ask(state: CatanState, seat: Seat) = "Place the road again, or leave it"
}

/** Where a knight of another's stands on a road of the mover's. */
private fun CatanState.intruders() = realm.knights.filter { (corner, knight) -> knight.seat != turn && island.sidesAt(corner).any { routes[it]?.seat == turn } }.keys

private fun CatanState.ousted(corner: Corner) = dismissing(corner).displacing(realm.knights.getValue(corner), corner)

/** The mover chooses which of those is driven off. */
internal data object Plotting : Using {
    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) { intruders().map { corner -> corner.touched.then { ousted(corner) } } }

    override fun ask(state: CatanState, seat: Seat) = "Choose a knight to drive off"
}

/** Half the cards of each with as many points as the mover, or more. */
private fun CatanState.sabotaged() = others.filter { points(it) >= points(turn) }.associateWith { hand(it).size / 2 }.filterValues { it > 0 }

/** One of the progress cards of [victim], or none. */
internal data class Spying(val victim: Seat) : Taking {
    override val pile get() = Piles.held(victim)

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        heldBy(victim).mapIndexed { at, card ->
            Move.Play(Piles.offered, listOf(at), Piles.held(turn)).then {
                copy(
                    held = held.with(victim, heldBy(victim).filterIndexed { index, _ -> index != at }).with(turn, heldBy(turn) + card),
                    phase = Phase.Playing, notice = Notice("takes a progress card from ${victim.named}", turn),
                )
            }
        } + Say.no.then { copy(phase = Phase.Playing) }
    }

    override fun ask(state: CatanState, seat: Seat) = "Take a card from ${victim.named}"
}

/** Two cards, or as many as they have, from each with more points than the mover. */
private fun CatanState.guests() = others.filter { points(it) > points(turn) }.associateWith { minOf(2, hand(it).size) }.filterValues { it > 0 }

/** [seat] gives so many cards, at once where that is all it has. */
private fun CatanState.married(seat: Seat, count: Int): CatanState = if (hand(seat).size == count) giving(seat, hand(seat)) else copy(phase = Giving((phase as? Giving)?.owed.orEmpty() + (seat to count)))

/** Each gives the mover so many cards that it has [owed] since a wedding. */
internal data class Giving(val owed: Map<Seat, Int>) : Using {
    override val due get() = owed.keys

    override fun choices(state: CatanState, seat: Seat): List<Choice<CatanState>> = with(state) {
        listOf(
            Move.Play(Piles.hand(seat), hand(seat).indices.toList(), Piles.hand(turn), most = owed.getValue(seat)).then { play ->
                val left = owed.less(seat, play.positions.size)

                giving(seat, play.positions.map(hand(seat)::get)).copy(phase = if (left.isEmpty()) Phase.Playing else Giving(left))
            },
        )
    }

    override fun ask(state: CatanState, seat: Seat) = owed.getValue(seat).let { "Give ${state.turn.named} ${if (it == 1) "a card" else "$it cards"}" }
}
