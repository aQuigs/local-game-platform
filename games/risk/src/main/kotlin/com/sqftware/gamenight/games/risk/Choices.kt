package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.then

internal object Say {
    val undo = Move.Say("Undo")
    val restHere = Move.Say("Rest here")
    val roll = Move.Say("Roll")
    val blitz = Move.Say("Blitz")
    val fortify = Move.Say("Fortify")
    val back = Move.Say("Back")
    val done = Move.Say("Done")
    val moveHalf = Move.Say("Move half")
    val moveAll = Move.Say("Move all")

    fun dice(count: Int) = Move.Say(if (count == 1) "1 die" else "$count dice")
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
    seat != mover -> emptyList()
    else -> when (phase) {
        is Phase.Setup -> unclaimed.map { touching(it, "Claim") { claimed(it) } }
        is Phase.Placing if mustTrade -> trading()
        is Phase.Placing -> (if (phase.isStart) trading() else emptyList()) + placing(turn)
        is Phase.Attacking -> attacking(phase.route)
        is Phase.Moving -> moving(phase)
        is Phase.Fortifying -> fortifying(phase)
        is Phase.Rolled -> (1..2).map { dice -> Say.dice(dice).then { defended(dice) } }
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

    return hand.indices.toList().choose(3).filter { hand.slice(it).isSet }.map { positions ->
        Move.Play(Piles.hand(turn), positions, Piles.set, word = "Trade for ${worth(hand.slice(positions))}").then { traded(positions) }
    }
}

private fun RiskState.attacking(route: Route?): List<Choice<RiskState>> = buildList {
    for (from in armed) {
        for (to in from.neighbors.filter { owner(it) != turn }) add(going(from, to) { attacked(it) })
    }

    if (route != null) {
        // A word, since a roll's button is last, where the next may be one that can't be taken back
        add(Say.roll.then { attacked(route) })
        if (count(route.from) > MOST_DICE) add(Say.blitz.then { attacked(route, blitz = 1) })
    }

    if (canAttack) add(Move.Flip(Piles.attack, Piles.attack, word = "Change dice").then { readied(if (dice > 1) dice - 1 else MOST_DICE) })
    if (armed.any { reach(it).isNotEmpty() }) add(Say.fortify.then { copy(phase = Phase.Fortifying(route)) })
    add(endTurn.then { turnOver() })
}

private fun RiskState.moving(phase: Phase.Moving): List<Choice<RiskState>> {
    val (from, to) = phase.route

    return listOfNotNull(
        touching(to) { moved(phase.route) }.takeIf { count(from) > 1 },
        touching(from) { movedBack(phase) }.takeIf { count(to) > phase.least },
        Say.moveHalf.then { moved(phase.route, count(from) / 2).movedIn(phase) }.takeIf { count(from) > 3 },
        Say.moveAll.then { moved(phase.route, count(from) - 1).movedIn(phase) }.takeIf { count(from) > 1 },
        Say.done.then { movedIn(phase) },
    )
}

private fun RiskState.fortifying(phase: Phase.Fortifying): List<Choice<RiskState>> =
    armed.flatMap { from -> reach(from).map { to -> going(from, to) { fortified(it, phase) } } } +
        Say.back.then { copy(phase = Phase.Attacking(phase.route)) } + endTurn.then { turnOver() }

private fun touching(territory: Territory, word: String? = null, effect: () -> RiskState) = Move.Flip(territory.pile, territory.pile, word).then { effect() }

private fun going(from: Territory, to: Territory, effect: (Route) -> RiskState) = Move.Play(from.pile, listOf(0), to.pile).then { effect(Route(from, to)) }
