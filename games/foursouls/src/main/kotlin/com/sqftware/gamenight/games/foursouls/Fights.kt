package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** The attacks that whoever's turn it is has left on anything, but for those on the deck alone. */
internal val Table.attacksLeft: Int get() = 1 + sum(Stat.ATTACKS, active.target) - turn.attacks

/** What may be attacked now: a monster, or the top of the deck. What must be comes before all else, a monster before the deck. */
internal fun Table.attackable(): List<Target> {
    val fought = if (attacksLeft > 0) monsters.filter { it.card.does.isAttackable }.map { it.target } else emptyList()
    val deck = listOf(Target.OfStock(Stock.MONSTERS)).filter { attacksLeft > 0 || turn.moreDeckAttacks > 0 }.filter { piles.getValue(Stock.MONSTERS).run { deck + discard }.isNotEmpty() }

    return fought.filter { it.number == turn.owedTo }.ifEmpty { deck.takeIf { turn.owedToDeck > 0 }.orEmpty() }.ifEmpty { fought + deck }
}

/** Whether an attack must come at once, before anything is bought: an additional one, not one that is only to be made this turn. */
private val Table.owesNow: Boolean get() = turn.owed > 0 && attackable().isNotEmpty()

/** Whether an attack must come before the turn may end. */
internal val Table.owesAttack: Boolean get() = owesNow || attackable().isNotEmpty() && (turn.owedToDeck > 0 || monsters.any { it.number == turn.owedTo && it.card.does.isAttackable && attacksLeft > 0 })

internal suspend fun Doing.attacks() {
    val at = ask(Question(me, "Attack what?", table.attackable().ifEmpty { return }))

    val turn = table.turn.run { copy(owed = (owed - 1).coerceAtLeast(0)) }

    if (at is Target.OfThing) {
        table = table.copy(turn = turn.run { copy(attacks = attacks + 1, owedTo = owedTo.takeIf { it != at.number }) })
        return fights(at.number)
    }

    val covers = checkNotNull(choose(table.monsters, says = "Put the new monster on which?"))
    val (turnedUp, left) = table.turnedUp(Stock.MONSTERS, covers.at as Spot.Slot)
    val counted = if (turn.moreDeckAttacks > 0) turn.copy(moreDeckAttacks = turn.moreDeckAttacks - 1) else turn.copy(attacks = turn.attacks + 1)
    table = left.copy(turn = counted.run { copy(deckAttacks = deckAttacks + 1, owedToDeck = (owedToDeck - 1).coerceAtLeast(0)) })
    if (table.thing(turnedUp.number)?.card?.does?.isAttackable == true) fights(turnedUp.number)
}

private fun Doing.fights(monster: Int) {
    table = table.run { copy(turn = turn.copy(fight = monster)) }.happens(Event.Attacks(me, monster))
}

/** What an attack roll that counted as [number] does: one of the two is hurt, by as much as the other hits for. */
internal fun Doing.strikes(fought: Int, number: Int) {
    val monster = table.monsters.firstOrNull { it.number == fought && table.turn.fight == fought } ?: return
    val does = monster.card.does

    if (number >= table.dice(monster)) {
        val amount = table.attack(me.target)
        if (amount > 0 && number !in does.unhurtBy) table = table.pushed { Waiting.Hit(it, Cause(me), monster.target, amount, from = null, isCombat = true, roll = number) }
    } else {
        val amount = does.hitsFor(table.attack(monster.target), number)
        if (amount > 0) table = table.pushed { Waiting.Hit(it, Cause(me), me.target, amount, from = fought, isCombat = true, roll = number) }
    }
}

/** With the fight over, and what of it was still to come gone. */
internal fun Table.withoutFight(): Table = copy(turn = turn.copy(fight = null), stack = stack.filterNot { it is Waiting.Roll && it.fight != null || it is Waiting.Hit && it.isCombat })

// The shop

internal val Table.purchasesLeft: Int get() = 1 + sum(Stat.PURCHASES, active.target) - turn.bought

internal val Table.canBuy: Boolean get() = !owesNow && purchasesLeft > 0 && affordable().isNotEmpty()

/** Only what lies in the shop is ever cheaper. */
private fun Table.price(of: Target): Int = (Table.PRICE - if (of is Target.OfThing) sum(Stat.DISCOUNT, active.target) else 0).coerceAtLeast(0)

private fun Table.affordable(): List<Target> {
    val deck = listOf(Target.OfStock(Stock.TREASURE)).filter { piles.getValue(Stock.TREASURE).run { deck + discard }.isNotEmpty() }

    return (shop.map { it.target } + deck).filter { price(it) <= this[active].cents }
}

internal suspend fun Doing.buys() {
    table = table.copy(turn = table.turn.copy(bought = table.turn.bought + 1))

    val what = ask(Question(me, "Buy which?", table.affordable().ifEmpty { return }))
    lose(table.price(what))
    if (what is Target.OfThing) table = table.with(what.number) { copy(at = Spot.With(me)) }.happens(Event.Arrived(what.number)) else treasure()
}
