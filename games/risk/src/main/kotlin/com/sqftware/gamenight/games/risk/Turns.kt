package com.sqftware.gamenight.games.risk

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import kotlin.math.min
import kotlin.random.Random

/** On the [nth] territory of the 14 that nobody's 40 armies have. */
internal fun neutral(nth: Int) = Army(owner = null, count = if (nth < 12) 3 else 2)

/** Once both of two players have claimed one, another goes to nobody. */
internal fun RiskState.claimed(territory: Territory): RiskState {
    val random = Random(seed)
    val claimed = armies + (territory to Army(turn))
    val nobodys = (unclaimed - territory).takeIf { reserves.size == 2 && claimed.size % 3 == 2 }?.random(random)

    return copy(
        armies = claimed + listOfNotNull(nobodys).associateWith { neutral(claimed.size / 3) },
        turn = contenders.seats.inTurnAfter(turn).first(),
        seed = random.nextLong(),
        notice = Notice("claims ${territory.title}", turn),
    ).reserving(turn, Reserve(reserve(turn).left - 1))
}

/** [seat] puts so many [armies] on [territory], or takes back the last one it did. */
internal fun RiskState.placed(seat: Seat, territory: Territory, armies: Int = 1): RiskState {
    val (left, placed) = reserve(seat)
    val now = changed(territory, armies)
    if (armies < left) return now.reserving(seat, Reserve(left - armies, if (armies > 0) placed + territory else placed.dropLast(1)))

    val done = now.reserving(seat, Reserve())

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
    val traded = holding(turn, hand(turn).filterIndexed { position, _ -> position !in positions })
        .reserving(turn, reserve(turn).run { copy(left = left + worth) })
        .copy(traded = traded + set, sets = sets + 1, notice = Notice("trades a set for $worth", turn))

    return if (held == null) traded else traded.changed(held, 2).copy(notice = Notice("trades a set for $worth, and 2 in ${held.title}", turn))
}

internal fun RiskState.attacked(route: Route, blitz: Int = 0) = rolled(route, blitz).copy(notice = Notice("attacks ${route.to.title} from ${route.from.title}", turn))

/** The losses are taken off. A blitz goes on, with ever more rolls at once, for even a long one to be over soon. */
internal fun RiskState.fought(blitz: Int): RiskState =
    generateSequence(this) { state -> (state.phase as? Phase.Rolled)?.let { state.resolved(it) } }.take(2 + (blitz - 4).coerceAtLeast(0)).last()

internal fun RiskState.moved(route: Route, armies: Int = 1) = changed(route.from, -armies).changed(route.to, armies)

/** More may follow along [route], if any are left to. */
internal fun RiskState.entering(route: Route, least: Int, isLast: Boolean) = if (count(route.from) > 1) copy(phase = Phase.Moving(route, least, isLast)) else settled(isLast)

/** Once all have moved that are to. */
internal fun RiskState.settled(isLast: Boolean) = when {
    isLast -> turnOver()
    hand(turn).size > FULL_HAND -> copy(phase = Phase.Placing(isStart = false))
    else -> copy(phase = Phase.Attacking())
}

internal fun RiskState.turnOver() = (if (hasTaken) drawn() else this).begun(contenders.stillIn.inTurnAfter(turn).first())

private fun RiskState.begun(seat: Seat): RiskState {
    val armies = income(seat)

    return copy(turn = seat, phase = Phase.Placing(isStart = true), hasTaken = false, notice = Notice("gets $armies armies", seat)).reserving(seat, Reserve(armies))
}

private fun RiskState.drawn(): RiskState {
    val random = Random(seed)
    val (cards, left) = if (deck.isEmpty()) traded.shuffled(random) to emptyList() else deck to traded

    return holding(turn, hand(turn) + cards.take(1)).copy(deck = cards.drop(1), traded = left, seed = random.nextLong())
}

private fun RiskState.rolled(route: Route, blitz: Int): RiskState {
    val random = Random(seed)

    fun roll(dice: Int) = List(dice) { Die.faces.random(random) }.sortedDescending()

    return copy(
        attack = roll(min(MOST_DICE, count(route.from) - 1)),
        defense = roll(min(2, count(route.to))),
        rolls = rolls + 1,
        seed = random.nextLong(),
        phase = Phase.Rolled(route, blitz),
    )
}

private fun RiskState.resolved(roll: Phase.Rolled): RiskState {
    val (route, blitz) = roll
    val pairs = attack.zip(defense)
    val killed = pairs.count { (ours, theirs) -> ours > theirs }
    val lost = pairs.size - killed
    val fought = changed(route.from, -lost).changed(route.to, -killed).copy(notice = Notice("kills $killed, loses $lost", turn))
    val left = fought.count(route.from)

    return when {
        fought.count(route.to) == 0 -> fought.taken(route)
        blitz > 0 && left > MOST_DICE -> fought.rolled(route, blitz + 1)
        else -> fought.copy(phase = Phase.Attacking(route.takeIf { left > 1 }))
    }
}

private fun RiskState.taken(route: Route): RiskState {
    val loser = owner(route.to)
    val taken = copy(armies = armies + (route.to to Army(turn, 0)), hasTaken = true, phase = Phase.Attacking(), notice = Notice("takes ${route.to.title}", turn)).moved(route, attack.size)
    val now = (if (loser != null && taken.ownedBy(loser).isEmpty()) taken.without(loser, route.to) else taken).wonIfEnough()

    return if (now.contenders.outcome == null) now.entering(route, least = attack.size, isLast = false) else now
}

/** [loser] is out, having lost its [last]. */
private fun RiskState.without(loser: Seat, last: Territory) = holding(turn, hand(turn) + hand(loser)).holding(loser, emptyList())
    .copy(contenders = contenders.without(setOf(loser)), notice = Notice("takes ${last.title}, and ${loser.named} is out", turn))

/** The others then place by how many they hold. */
private fun RiskState.wonIfEnough(): RiskState {
    if (!rules[Risk.thirty] || ownedBy(turn).size < 30) return this

    return copy(contenders = (contenders.stillIn - turn).groupBy { ownedBy(it).size }.toSortedMap().values.fold(contenders) { left, seats -> left.without(seats.toSet()) })
}

private fun RiskState.changed(territory: Territory, by: Int) = copy(armies = armies + (territory to armies.getValue(territory).run { copy(count = count + by) }))

private fun RiskState.holding(seat: Seat, cards: List<RiskCard>) = copy(hands = hands.mapIndexed { index, hand -> if (index == seat.index) cards else hand })

private fun RiskState.reserving(seat: Seat, reserve: Reserve) = copy(reserves = reserves.mapIndexed { index, old -> if (index == seat.index) reserve else old })
