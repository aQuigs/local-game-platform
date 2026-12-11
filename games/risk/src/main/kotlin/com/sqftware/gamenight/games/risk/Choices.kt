package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.then

internal object Say {
    val undo = Move.Say("Undo")
    val restHere = Move.Say("Rest here")
    val blitz = Move.Say("Blitz")
    val fortify = Move.Say("Fortify")
    val back = Move.Say("Back")
    val done = Move.Say("Done")
    val moveAll = Move.Say("Move all")
}

internal object Piles {
    val attack = PileId("attack")
    val defense = PileId("defense")

    /** The last set traded. */
    val set = PileId("set")

    fun hand(seat: Seat) = PileId("hand", seat)
}

internal fun RiskState.choices(seat: Seat): List<Choice<RiskState>> = when {
    phase is Phase.Setup && unclaimed.isEmpty() -> placing(seat)
    seat != turn -> emptyList()
    else -> when (phase) {
        is Phase.Setup -> unclaimed.map { touching(it, "Claim") { claimed(it) } }
        is Phase.Placing -> (if (phase.isStart || mustTrade) trading() else emptyList()) + if (mustTrade) emptyList() else placing(turn)
        is Phase.Attacking -> attacking(phase.route)
        is Phase.Moving -> moving(phase)
        Phase.Fortifying -> fortifying()
        is Phase.Rolled -> emptyList()
    }
}

private fun RiskState.placing(seat: Seat): List<Choice<RiskState>> {
    val (left, placed) = reserve(seat)
    if (left == 0) return emptyList()

    val again = placed.lastOrNull()?.let { last -> listOf(Say.undo.then { placed(seat, last, -1) }, Say.restHere.then { placed(seat, last, left) }) }

    return ownedBy(seat).map { touching(it, "Place") { placed(seat, it) } } + again.orEmpty()
}

private fun RiskState.trading(): List<Choice<RiskState>> {
    val hand = hand(turn)
    val threes = hand.indices.flatMap { a -> (a + 1..hand.lastIndex).flatMap { b -> (b + 1..hand.lastIndex).map { c -> listOf(a, b, c) } } }

    return threes.filter { hand.slice(it).isSet }.map { positions ->
        Move.Play(Piles.hand(turn), positions, Piles.set, word = "Trade for ${worth(hand.slice(positions))}").then { traded(positions) }
    }
}

private fun RiskState.attacking(route: Route?): List<Choice<RiskState>> = buildList {
    for (from in armed) {
        for (to in from.neighbors.filter { owner(it) != turn }) add(going(from, to) { attacked(it) })
    }

    if (route != null) {
        add(Move.Roll(Piles.attack).then { attacked(route) })
        if (count(route.from) > MOST_DICE) add(Say.blitz.then { attacked(route, blitz = 1) })
    }

    if (armed.any { from -> from.neighbors.any { owner(it) == turn } }) add(Say.fortify.then { copy(phase = Phase.Fortifying) })
    add(endTurn.then { turnOver() })
}

private fun RiskState.moving(phase: Phase.Moving): List<Choice<RiskState>> {
    val (from, to) = phase.route

    return listOfNotNull(
        touching(to) { moved(phase.route) }.takeIf { count(from) > 1 },
        touching(from) { moved(Route(to, from)) }.takeIf { count(to) > phase.least },
        Say.done.then { settled(phase.isLast) },
        Say.moveAll.then { moved(phase.route, count(from) - 1).settled(phase.isLast) }.takeIf { count(from) > 1 },
    )
}

private fun RiskState.fortifying(): List<Choice<RiskState>> =
    armed.flatMap { from -> reach(from).map { to -> going(from, to) { moved(it).entering(it, least = count(to), isLast = true) } } } +
        Say.back.then { copy(phase = Phase.Attacking()) } + endTurn.then { turnOver() }

private fun touching(territory: Territory, word: String? = null, effect: () -> RiskState) = Move.Flip(territory.pile, territory.pile, word).then { effect() }

private fun going(from: Territory, to: Territory, effect: (Route) -> RiskState) = Move.Play(from.pile, listOf(0), to.pile).then { effect(Route(from, to)) }
