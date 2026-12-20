package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** The attacks [seat], whose turn it is, has left on anything, but for those on the deck alone. */
internal val Table.attacksLeft: Int get() = 1 + sum(Stat.ATTACKS, active.target) + turn.moreAttacks - turn.attacks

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

    if (at is Target.OfThing) return fights(checkNotNull(table.thing(at.number)))

    val slots = List(table.slots.getValue(Stock.MONSTERS)) { Spot.Slot(Stock.MONSTERS, it) }
    val covers = checkNotNull(choose(table.monsters, says = "Put the new monster on which?"))
    val (turnedUp, left) = table.turnedUp(Stock.MONSTERS, slots.first { it == covers.at })
    table = left.run {
        val onlyDeck = turn.moreDeckAttacks > 0
        copy(turn = turn.copy(moreDeckAttacks = turn.moreDeckAttacks - if (onlyDeck) 1 else 0, attacks = turn.attacks + if (onlyDeck) 0 else 1, deckAttacks = turn.deckAttacks + 1, owedToDeck = (turn.owedToDeck - 1).coerceAtLeast(0), owed = (turn.owed - 1).coerceAtLeast(0)))
    }

    val monster = table.thing(turnedUp.number) ?: return
    if (monster.card.does.isAttackable) table = table.copy(turn = table.turn.copy(fight = Fight(monster.number))).happens(Event.Attacks(me, monster.number))
}

private fun Doing.fights(monster: Thing) {
    table = table.run { copy(turn = turn.copy(attacks = turn.attacks + 1, owed = (turn.owed - 1).coerceAtLeast(0), owedTo = turn.owedTo.takeIf { it != monster.number }, fight = Fight(monster.number))) }.happens(Event.Attacks(me, monster.number))
}

/** What an attack roll that counted as [number] does: one of the two is hurt, by as much as the other hits for. */
internal fun Doing.strikes(fought: Int, number: Int) {
    val monster = table.monsters.firstOrNull { it.number == fought && table.turn.fight?.monster == fought } ?: return
    val does = monster.card.does

    if (number >= table.dice(monster)) {
        val amount = table.attack(me.target)
        if (amount > 0 && number !in does.unhurtBy) table = table.pushed { Waiting.Hit(it, me, monster.target, amount, from = null, isCombat = true, roll = number) }
    } else {
        val amount = does.hitsFor(table.attack(monster.target), number)
        if (amount > 0) table = table.pushed { Waiting.Hit(it, me, me.target, amount, from = fought, isCombat = true, roll = number) }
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
