package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named

/** The attacks that whoever's turn it is has left on anything, but for those on the deck alone. */
internal val Table.attacksLeft: Int get() = 1 + sum(Stat.ATTACKS, active.target) - turn.attacks

/** The monsters that are to be attacked once a turn, and have yet to be. */
private val Table.dueMonsters: Set<Int> get() = monsters.filter { it.card.does.mustBeAttacked && it.number !in turn.attacked }.map { it.number }.toSet()

/** The players that may be attacked, with what it takes to hit each: by what was done for an attack to come, or else by the last to come of all that lets them be. */
private val Table.openPlayers: Map<Seat, Int> get() {
    val lets = inPlay.filter { holder(it) == active }.sortedByDescending { it.number }.flatMap { thing -> thing.cards.mapNotNull { it.does.attacksPlayers }.map { Scope(this, Cause(active, thing.number)) to it } }

    return around().filter { !this[it].isDead }.associateWith { seat ->
        lasting.lastOrNull { it.what == Stat.ATTACKED_AT && it.about == seat.target }?.more ?: lets.firstOrNull { (scope, attacks) -> seat != active && attacks.whom(scope, seat) }?.second?.dice
    }.filterValues { it != null }.mapValues { (_, dice) -> checkNotNull(dice) }
}

/** What may be attacked now: a monster or whatever else can be, or the top of the deck. What a card has them attack comes before all else, then whatever else must be. */
internal fun Table.attackable(): List<Target> {
    val named = turn.owedTo.flatten()
    val fought = if (attacksLeft > 0) bodies.filter { it.card.does.isAttackable } + openPlayers.keys.map(::character) else emptyList()
    val deck = listOf(Target.OfStock(Stock.MONSTERS)).filter { attacksLeft > 0 || turn.moreDeckAttacks > 0 }.filter { piles.getValue(Stock.MONSTERS).run { deck + discard }.isNotEmpty() }

    fun these(numbers: Collection<Int>) = fought.filter { it.number in numbers }.map { it.foeTarget }

    return these(named).ifEmpty { these(dueMonsters) + deck.takeIf { owesDeck }.orEmpty() }.ifEmpty { fought.map { it.foeTarget } + deck }
}

/** Whether an attack must come at once, before anything is bought: an additional one, not one that is only to be made this turn. */
private val Table.owesNow: Boolean get() = turn.owed > 0 && canAttack

private val Table.owesDeck: Boolean get() = turn.owedToDeck > 0 || turn.deckAttacks == 0 && inPlay.any { thing -> thing.says { it.mustAttackDeck } }

/** Whether there is anything to attack, and they have what it takes to be allowed to. */
internal val Table.canAttack: Boolean get() = this[active].cents >= attackTax * (seats.size - 1) && attackable().isNotEmpty()

/** What they pay each of the others to attack. */
private val Table.attackTax: Int get() = inPlay.sumOf { thing -> thing.cards.sumOf { it.does.attackTax(Scope(this, Cause(holder(thing), thing.number)), active) } }

internal fun Table.taxed(): Table = attackTax.let { tax -> if (tax == 0) this else around().drop(1).fold(this) { table, other -> table.given(tax, from = active, to = other) } }

/** Whether an attack must come before the turn may end. */
internal val Table.owesAttack: Boolean get() {
    if (!canAttack) return false
    val isIdle = turn.attacks + turn.deckAttacks == 0

    return owesNow || owesDeck || attackable().any { body(it)?.number in turn.owedTo.flatten() + dueMonsters } || isIdle && (things(active) + rooms).any { it.card.does.mustAttack }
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

    table.body(at)?.let { foe ->
        val dice = (at as? Target.OfPlayer)?.let { table.openPlayers.getValue(it.seat) }
        table = table.copy(turn = table.attacked().run { copy(owedTo = owedTo.filterNot { foe.number in it }) }, lasting = table.lasting.filterNot { it.what == Stat.ATTACKED_AT && it.about == at })
        return fights(foe.number, dice ?: 0)
    }

    val covers = checkNotNull(choose(every(aSlotToCover), says = "Put the new monster on which?"))
    val (turnedUp, left) = table.turnedUp(Stock.MONSTERS, covers.at as Spot.Slot)
    table = left.copy(turn = table.attacked(onDeck = true))
    if (table.thing(turnedUp.number)?.card?.does?.isAttackable == true) fights(turnedUp.number, isFromDeck = true)
}

/** The monster that is attacked in the end, once whoever has a say in it has had it. That is never one that must be attacked for another. */
private suspend fun Doing.turnedAside(at: Target.OfThing): Target.OfThing {
    val others = table.attackable().filter { it.isMonster }.map { it as Target.OfThing } - at
    val by = table.nextWith(me, Does::turnsAttacks)
    if (by == null || !at.isMonster || at.number in table.turn.owedTo.flatten()) return at

    return mayChoose(others, "Have ${me.named} attack another one?", by = by, not = Doing.NO) ?: at
}

private fun Doing.fights(foe: Int, dice: Int = 0, isFromDeck: Boolean = false) {
    val (helps, others) = table.lasting.partition { it.what == Stat.HELPS }
    val helpers = helps.map { (it.about as Target.OfPlayer).seat }

    table = table.run { copy(turn = turn.copy(fight = Fight(foe, dice, helpers, sharers = helpers), attacked = turn.attacked + foe), lasting = others) }.happens(Event.Attacks(me, foe, isFromDeck))
}

/** Has [who] roll as well after each roll of this attack. */
fun Doing.joinsAttack(who: Seat) {
    table = table.run { copy(turn = turn.copy(fight = turn.fight?.run { copy(helpers = helpers + who) })) }
}

/** With all who help whoever's turn it is to roll in turn, [after] a roll of theirs. */
internal fun Table.withHelpersToRoll(after: Waiting.Roll): Table {
    val fight = turn.fight?.takeIf { it.foe == after.fight && after.by == active } ?: return this
    val all = foe?.card?.does?.isFoughtByAll == true

    return copy(turn = turn.copy(fight = fight.copy(toRoll = around().drop(1).filter { all || it in fight.helpers })))
}

/** What an attack roll that counted as [number] does: one of the two is hurt, by as much as the other hits for. */
internal fun Doing.fightsOn(fought: Int, number: Int) {
    val foe = table.foe?.takeIf { it.number == fought } ?: return
    if (number >= table.dice(foe)) return strike(foe, number)

    val amount = foe.card.does.hitsFor(table.attack(foe.foeTarget), number)
    if (amount > 0 && !isUnhurt(me, number)) table = table.pushed { Waiting.Hit(it, Cause(me), me.target, amount, from = fought, doer = foe.at.seat?.takeIf { foe.isPlayers }, isCombat = true, roll = number) }
    if (number == foe.card.does.hurtByMiss) strike(foe, number)
}

private fun Doing.isUnhurt(who: Seat, number: Int) = items(who).any { item -> item.says { number in it.unhurtBy } }

/** Has their attack hurt [foe], by an attack roll that counted as [number]. */
private fun Doing.strike(foe: Thing, number: Int) {
    val amount = items(me).flatMap { it.cards }.fold(table.attack(me.target)) { attack, card -> card.does.hitsFor(attack, number) }
    val isUnhurt = when {
        foe.isPlayers -> isUnhurt(table.holder(foe), number)
        foe.card.does.isUnhurtEveryOtherTime -> table.turn.rolls.count { it.fight == foe.number } % 2 == 1
        else -> number in foe.card.does.unhurtBy
    }

    if (amount > 0 && !isUnhurt) table = table.pushed { Waiting.Hit(it, Cause(me), foe.foeTarget, amount, from = null, doer = me, isCombat = true, roll = number) }
}

/** Has the attack be over once its last roll has hurt whom it hurts. */
fun Doing.endAttackAfterDamage() {
    table = table.run { copy(turn = turn.copy(fight = turn.fight?.copy(isEnding = true))) }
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
    lose(table.price(what), isPrice = true)
    if (what !is Target.OfThing) return treasure().also { table = table.happens(Event.Bought(me, null)) }

    usesUp(Stat.DISCOUNT)
    table = table.run { copy(turn = turn.copy(hasShopped = true)) }.with(what.number) { copy(at = Spot.With(me)) }.happens(Event.Bought(me, what.number))
}
