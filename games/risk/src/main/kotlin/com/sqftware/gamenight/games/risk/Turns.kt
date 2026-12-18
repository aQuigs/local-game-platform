package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** On the [nth] territory of the 14 that nobody's 40 armies have. */
internal fun neutral(nth: Int) = Army(owner = null, count = if (nth < 12) 3 else 2)

internal fun RiskState.dealtOn(): RiskState? = when {
    deal.isEmpty() -> null
    armies.size == deal.size -> copy(deal = emptyList())
    else -> copy(armies = armies + deal[armies.size])
}

/** Once both of two players have claimed one, another goes to nobody. */
internal fun RiskState.claimed(territory: Territory): RiskState {
    val random = Random(seed)
    val claimed = armies + (territory to Army(turn))
    val nobodys = (unclaimed - territory).takeIf { reserves.size == 2 && claimed.size % 3 == 2 }?.random(random)

    return copy(
        armies = claimed + listOfNotNull(nobodys).associateWith { neutral(claimed.size / 3) },
        reserves = reserves.with(turn, Reserve(reserve(turn).left - 1)),
        turn = contenders.seats.inTurnAfter(turn).first(),
        seed = random.nextLong(),
        notice = Notice("claims ${territory.title}", turn),
    )
}

/** [seat] puts so many [armies] on [territory], or takes back the last one it did. */
internal fun RiskState.placed(seat: Seat, territory: Territory, armies: Int = 1): RiskState {
    val (left, placed) = reserve(seat)
    val now = changed(territory, armies)
    if (armies < left) return now.copy(reserves = reserves.with(seat, Reserve(left - armies, if (armies > 0) placed + territory else placed.dropLast(1))))

    val done = now.copy(reserves = reserves.with(seat, Reserve()))

    return when {
        phase !is Phase.Setup -> done.copy(phase = Phase.Attacking())
        done.reserves.all { it.left == 0 } -> done.begun(phase.first)
        else -> done
    }
}

internal fun RiskState.traded(positions: List<Int>): RiskState {
    val set = hand(turn).slice(positions)
    val worth = worth(set)
    val held = set.firstNotNullOfOrNull { card -> card.territory?.takeIf { owner(it) == turn } }
    val traded = copy(
        hands = hands.with(turn, hand(turn).filterIndexed { position, _ -> position !in positions }),
        reserves = reserves.with(turn, reserve(turn).run { copy(left = left + worth) }),
        traded = traded + set,
        sets = sets + 1,
        notice = Notice("trades a set for $worth", turn),
    )

    return if (held == null) traded else traded.changed(held, 2).copy(notice = Notice("trades a set for $worth, and 2 in ${held.title}", turn))
}

/** So many [dice] lie ready for the next attack. */
internal fun RiskState.readied(dice: Int) = copy(dice = dice, attack = emptyList(), defense = emptyList())

internal fun RiskState.attacked(route: Route, blitz: Int = 0) = rolled(Phase.Rolled(route, blitz)).copy(notice = Notice("attacks ${route.to.title} from ${route.from.title}", turn))

/** The losses are taken off. A blitz goes on, with ever more rolls at once, for even a long one to be over soon. */
internal fun RiskState.fought(blitz: Int): RiskState =
    generateSequence(this) { state -> state.battle?.let { state.resolved(it) } }.take(max(2, blitz - 2)).last()

internal fun RiskState.moved(route: Route, armies: Int = 1) = changed(route.from, -armies).changed(route.to, armies)

/** The first army fortifies along [route]. */
internal fun RiskState.fortified(route: Route, phase: Phase.Fortifying) = moved(route).copy(phase = Phase.Moving(route, least = count(route.to), phase))

/** One army goes back, and with the last of those that fortify so does the turn. */
internal fun RiskState.movedBack(phase: Phase.Moving): RiskState {
    val (route, least, fortifying) = phase
    val back = moved(Route(route.to, route.from))

    return if (fortifying != null && back.count(route.to) == least) back.copy(phase = fortifying) else back
}

/** Once all have moved that are to. */
internal fun RiskState.movedIn(phase: Phase.Moving) = if (phase.fortifying == null) settled() else turnOver()

private fun RiskState.settled() = copy(phase = if (hand(turn).size > FULL_HAND) Phase.Placing(isStart = false) else Phase.Attacking())

internal fun RiskState.turnOver() = (if (hasTaken) drawn() else this).begun(contenders.stillIn.inTurnAfter(turn).first())

private fun RiskState.begun(seat: Seat): RiskState {
    val armies = income(seat)

    return copy(turn = seat, phase = Phase.Placing(isStart = true), hasTaken = false, reserves = reserves.with(seat, Reserve(armies)), notice = Notice("gets $armies armies", seat)).readied(MOST_DICE)
}

private fun RiskState.drawn(): RiskState {
    val random = Random(seed)
    val (cards, left) = if (deck.isEmpty()) traded.shuffled(random) to emptyList() else deck to traded

    return copy(hands = hands.with(turn, hand(turn) + cards.take(1)), deck = cards.drop(1), traded = left, seed = random.nextLong())
}

private fun RiskState.rolled(roll: Phase.Rolled): RiskState {
    val random = Random(seed)
    val (from, to) = roll.route
    val attacked = copy(attack = random.dice(min(dice, count(from) - 1)), defense = emptyList(), rolls = rolls + 1, seed = random.nextLong(), phase = roll)

    return if (attacked.defender == null) attacked.defended(min(2, count(to))) else attacked
}

internal fun RiskState.defended(dice: Int): RiskState {
    val random = Random(seed)

    return copy(defense = random.dice(dice), seed = random.nextLong())
}

private fun Random.dice(count: Int) = List(count) { Die.faces.random(this) }.sortedDescending()

private fun RiskState.resolved(roll: Phase.Rolled): RiskState {
    val (route, blitz) = roll
    val kills = wins.count { it }
    val losses = wins.size - kills
    val killed = roll.killed + kills
    val lost = roll.lost + losses
    val fought = changed(route.from, -losses).changed(route.to, -kills)
    val left = fought.count(route.from)

    return when {
        fought.count(route.to) == 0 -> fought.taken(route)
        blitz > 0 && left > MOST_DICE -> fought.rolled(Phase.Rolled(route, blitz + 1, killed, lost))
        else -> fought.copy(phase = Phase.Attacking(route.takeIf { left > 1 }), notice = Notice("kills $killed, loses $lost", turn))
    }
}

private fun RiskState.taken(route: Route): RiskState {
    val loser = owner(route.to)
    val taken = copy(armies = armies + (route.to to Army(turn, 0)), hasTaken = true, phase = Phase.Attacking(), notice = Notice("takes ${route.to.title}${loser?.let { " from ${it.named}" }.orEmpty()}", turn)).moved(route, attack.size)
    val now = if (loser != null && taken.ownedBy(loser).isEmpty()) taken.without(loser, route.to) else taken

    return when {
        now.outcome != null -> now
        now.count(route.from) > 1 -> now.copy(phase = Phase.Moving(route, least = attack.size))
        else -> now.settled()
    }
}

/** [loser] is out, having lost its [last]. */
private fun RiskState.without(loser: Seat, last: Territory) = copy(
    hands = hands.with(turn, hand(turn) + hand(loser)).with(loser, emptyList()),
    contenders = contenders.without(setOf(loser)),
    notice = Notice("takes ${last.title}, and ${loser.named} is out", turn),
)

private fun RiskState.changed(territory: Territory, by: Int) = copy(armies = armies + (territory to armies.getValue(territory).run { copy(count = count + by) }))
