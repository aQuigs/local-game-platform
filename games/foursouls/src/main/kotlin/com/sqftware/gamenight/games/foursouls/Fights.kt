package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named

/** The attacks that whoever's turn it is has left on anything, but for those on the deck alone. */
internal val Table.attacksLeft: Int get() = 1 + sum(Stat.ATTACKS, active.target) - turn.attacks

/** The monsters that are to be attacked once a turn, and have yet to be. */
private val Table.dueMonsters: Set<Int> get() = monsters.filter { it.card.does.mustBeAttacked && it.number !in turn.attacked }.map { it.number }.toSet()

/** What may be attacked now: a monster, or the top of the deck. What a card has them attack comes before all else, then whatever else must be. */
internal fun Table.attackable(): List<Target> {
    val fought = if (attacksLeft > 0) monsters.filter { it.card.does.isAttackable }.map { it.target } else emptyList()
    val deck = listOf(Target.OfStock(Stock.MONSTERS)).filter { attacksLeft > 0 || turn.moreDeckAttacks > 0 }.filter { piles.getValue(Stock.MONSTERS).run { deck + discard }.isNotEmpty() }

    return fought.filter { it.number in turn.owedTo }.ifEmpty { fought.filter { it.number in dueMonsters } + deck.takeIf { turn.owedToDeck > 0 }.orEmpty() }.ifEmpty { fought + deck }
}

/** Whether an attack must come at once, before anything is bought: an additional one, not one that is only to be made this turn. */
private val Table.owesNow: Boolean get() = turn.owed > 0 && attackable().isNotEmpty()

/** Whether an attack must come before the turn may end. */
internal val Table.owesAttack: Boolean get() {
    val open = attackable().ifEmpty { return false }
    val isIdle = turn.attacks + turn.deckAttacks == 0

    return owesNow || turn.owedToDeck > 0 || open.any { it is Target.OfThing && it.number in turn.owedTo + dueMonsters } || isIdle && things(active).any { it.card.does.mustAttack }
}

/** The turn with one more attack made, of those on the deck alone where there are no others. */
internal fun Table.attacked(onDeck: Boolean = false): Turn = turn.run {
    val isExtra = moreDeckAttacks > 0 && (onDeck || attacksLeft <= 0)

    copy(
        owed = (owed - 1).coerceAtLeast(0), attacks = attacks + if (isExtra) 0 else 1, moreDeckAttacks = moreDeckAttacks - if (isExtra) 1 else 0,
        deckAttacks = deckAttacks + if (onDeck) 1 else 0, owedToDeck = (owedToDeck - if (onDeck) 1 else 0).coerceAtLeast(0),
    )
}

internal suspend fun Doing.attacks() {
    val at = ask(Question(me, "Attack what?", table.attackable().ifEmpty { return })).let { if (it is Target.OfThing) turnedAside(it) else it }

    if (at is Target.OfThing) {
        table = table.copy(turn = table.attacked().run { copy(owedTo = if (at.number in owedTo) emptySet() else owedTo) })
        return fights(at.number)
    }

    val covers = checkNotNull(choose(table.monsters, says = "Put the new monster on which?"))
    val (turnedUp, left) = table.turnedUp(Stock.MONSTERS, covers.at as Spot.Slot)
    table = left.copy(turn = table.attacked(onDeck = true))
    if (table.thing(turnedUp.number)?.card?.does?.isAttackable == true) fights(turnedUp.number)
}

/** The monster that is attacked in the end, once whoever has a say in it has had it. That is never one that must be attacked for another. */
private suspend fun Doing.turnedAside(at: Target.OfThing): Target.OfThing {
    val others = table.attackable().filterIsInstance<Target.OfThing>() - at
    val by = table.around(me).drop(1).firstOrNull { seat -> items(seat).any { it.card.does.turnsAttacks } }
    if (by == null || others.isEmpty() || at.number in table.turn.owedTo) return at

    return ask(Question(by, "Have ${me.named} attack another one?", others + Doing.NO, silence = Doing.NO)) as? Target.OfThing ?: at
}

private fun Doing.fights(monster: Int) {
    table = table.run { copy(turn = turn.copy(fight = monster, attacked = turn.attacked + monster)) }.happens(Event.Attacks(me, monster))
}

/** What an attack roll that counted as [number] does: one of the two is hurt, by as much as the other hits for. Whether it hit. */
internal fun Doing.fightsOn(fought: Int, number: Int): Boolean {
    val monster = table.monsters.firstOrNull { it.number == fought && table.turn.fight == fought } ?: return true
    val isHit = number >= table.dice(monster)
    if (isHit) return true.also { strike(monster, number) }

    val amount = monster.card.does.hitsFor(table.attack(monster.target), number)
    if (amount > 0 && items(me).none { number in it.card.does.unhurtBy }) table = table.pushed { Waiting.Hit(it, Cause(me), me.target, amount, from = fought, isCombat = true, roll = number) }

    return false
}

/** Has their attack hurt [monster], by an attack roll that counted as [number]. */
fun Doing.strike(monster: Thing, number: Int) {
    val amount = items(me).fold(table.attack(me.target)) { attack, item -> item.card.does.hitsFor(attack, number) }
    if (amount > 0 && number !in monster.card.does.unhurtBy) table = table.pushed { Waiting.Hit(it, Cause(me), monster.target, amount, from = null, doer = me, isCombat = true, roll = number) }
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
    if (what !is Target.OfThing) return treasure()

    // What makes but one cheaper is used up by it
    table = table.run { copy(turn = turn.copy(hasShopped = true), lasting = lasting.filterNot { it.what == Stat.DISCOUNT && it.isOnce }) }
        .with(what.number) { copy(at = Spot.With(me)) }.happens(Event.Arrived(what.number))
}
