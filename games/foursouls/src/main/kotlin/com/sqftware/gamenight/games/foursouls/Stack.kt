package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** Something that waits to happen, which everyone may respond to first. */
sealed interface Waiting {
    val number: Int
    val by: Seat

    /** On whose behalf it happens, and what of a card does. */
    val cause: Cause get() = Cause(by)

    /** A loot card that is played, or a copy of one, which has no [thing]. */
    data class Loot(override val number: Int, val thing: Int?, override val cause: Cause) : Waiting {
        override val by get() = cause.me
    }

    /** An ability that was used. */
    data class Use(override val number: Int, override val cause: Cause) : Waiting {
        override val by get() = cause.me
    }

    /** One that went off by itself. */
    data class WentOff(override val number: Int, override val cause: Cause) : Waiting {
        override val by get() = cause.me
    }

    /** A die that shows [value] after so many [throws], in the [fight] with the monster of that number if it is for one, and else for what [then] says. */
    data class Roll(override val number: Int, override val by: Seat, val value: Int, val fight: Int?, val then: Cause?, val throws: Int = 1, val hasBeenSeen: Boolean = false) : Waiting {
        override val cause get() = then ?: super.cause
    }

    data class Hit(
        override val number: Int, override val by: Seat, val who: Target, val amount: Int, val from: Int?, val isCombat: Boolean = false, val roll: Int? = null,
        val then: Cause? = null, val hasBeenSeen: Boolean = false,
    ) : Waiting {
        override val cause get() = then ?: super.cause
    }

    data class Dying(override val number: Int, override val by: Seat, val who: Target, val killer: Seat?, val roll: Int?, val hasBeenSeen: Boolean = false) : Waiting

    /** What whoever's turn it is says they will do, before they pick what to do it to. */
    data class Declared(override val number: Int, override val by: Seat, val what: Declaration) : Waiting

    /** Part of the rest of a death, which nobody responds to. The [slot] is where that [monster] lay, which is not filled before it is over. */
    data class Step(override val number: Int, override val by: Seat, val what: Rest, val who: Target, val monster: Card? = null, val slot: Spot? = null, val roll: Int? = null) : Waiting
}

enum class Declaration { ATTACK, BUY, END }

/** What follows a monster's death, and a player's. */
enum class Rest { REWARDS, AFTER_REWARDS, REMAINS, PENALTY, AFTER_PENALTY }

/** An ability that has gone off, and is yet to go on the stack. */
data class Due(val cause: Cause, val isTheGames: Boolean)

/**
 * A moment for everyone to respond to the top of the stack, with a [number] that no other has. It has closed once all have said OK, as whoever can't respond or lets things go does at once.
 * Those who are [holding] have said to wait, for as long as they like. It starts anew each time that ends, which [turns] counts.
 */
data class Window(val number: Int, val okayed: Set<Seat>, val holding: Set<Seat> = emptySet(), val turns: Int = 0)

/** The table with all that has gone off with [event] due to go on the stack. */
fun Table.happens(event: Event): Table {
    fun Thing.goesOff(card: Card = this.card): List<Due> {
        val scope = Scope(this@happens, Cause(holder(this), number, event = event))

        return card.does.abilities.filter { it.within == null && it.moment?.isNow?.invoke(scope) == true && it.onlyIf(scope) }
            .map { Due(Cause(scope.me, number, Part(card, it.number), event = event), isTheGames = at !is Spot.With && at !is Spot.SoulOf) }
    }
    // What lies between two places is nobody's yet, or no longer: it has something to say only to its own coming and going
    val gone = things.filter { it.at == Spot.Between && (event == Event.Arrived(it.number) || event == Event.Paid(it.target)) }
    val lasting = lasting.flatMap { lasts ->
        val part = lasts.cause.part ?: return@flatMap emptyList()
        val scope = Scope(this, lasts.cause.copy(event = event))

        part.card.does.abilities.filter { it.within == part.number && it.moment?.isNow?.invoke(scope) == true }.map { lasts to Due(lasts.cause.copy(part = Part(part.card, it.number), event = event), isTheGames = false).takeIf { _ -> it.onlyIf(scope) } }
    }

    return copy(due = due + (inPlay + gone).flatMap { it.goesOff() } + lasting.mapNotNull { it.second }, lasting = this.lasting - lasting.map { it.first }.filter { it.isOnce }.toSet())
}

/** What [seat] could answer the top of the stack with, by all that everyone can see. */
fun Table.canRespond(seat: Seat): Boolean = this[seat].hand.isNotEmpty() && mayPlayLoot(seat) || uses(seat).isNotEmpty()

/** The table as far as it goes without anyone: to a question, a moment to respond, something to see, a choice for whoever's turn it is, or the end. */
fun Table.settled(): Table = generateSequence(this) { it.next() }.last()

/** The table with the first thing there is to do done, or null while it waits for someone. */
internal fun Table.next(): Table? {
    if (isShowing || winners.isNotEmpty() || opening != null || away.size == seats.size) return null
    if (asked != null) return if (asked.question.seat in away) answeredFor(asked) else null
    if (won != null) return copy(isShowing = true)

    checked()?.let { return it }
    dying()?.let { return it }
    filled()?.let { return it }
    if (due.isNotEmpty()) return run(nextDue())

    val top = stack.lastOrNull() ?: return nextPhase()
    if (top is Waiting.Step) return copy(stack = stack.dropLast(1)).run(Act.Happens(top))
    if (window == null) return opened(top)
    if (window.okayed.size < seats.size) return null

    return copy(window = null).aboutTo(top) ?: copy(window = null, stack = stack.dropLast(1)).run(Act.Happens(top))
}

/** The table with whatever has something to say to [top] before it happens due to say it, or null where nothing has, or has already. */
private fun Table.aboutTo(top: Waiting): Table? {
    val seen = when (top) {
        is Waiting.Roll -> top.copy(hasBeenSeen = true).takeIf { !top.hasBeenSeen }
        is Waiting.Hit -> top.copy(hasBeenSeen = true).takeIf { !top.hasBeenSeen && !isShieldedFrom(top) }
        is Waiting.Dying -> top.copy(hasBeenSeen = true).takeIf { !top.hasBeenSeen }
        else -> null
    } ?: return null

    return copy(stack = stack.dropLast(1) + seen).happens(Event.AboutTo(top.number)).takeIf { it.due.size > due.size }
}

/** What has gone off for the game comes first, then each player's in turn. */
private fun Table.nextDue(): Act = if (due.any { it.isTheGames }) Act.Places(active, areTheGames = true) else Act.Places(around().first { seat -> due.any { it.cause.me == seat } }, areTheGames = false)

/** Opens a window for [top], or shows it for a moment where nobody could respond, but for a declaration, which nobody then need see. */
private fun Table.opened(top: Waiting): Table {
    val doer = top.by.takeIf { top is Waiting.Loot || top is Waiting.Use || top is Waiting.Declared }
    val asked = around().filter { it != doer && it !in letting && it !in away && canRespond(it) }

    return copy(window = Window(born, (around() - asked.toSet()).toSet()), born = born + 1, isShowing = asked.isEmpty() && top !is Waiting.Declared)
}

/** Wins, bonus souls, and what losing health at its most takes off. */
private fun Table.checked(): Table? {
    val won = around().filter { score(it) >= Table.SOULS }.toSet()
    if (won.isNotEmpty()) return copy(winners = won)

    for (soul in things.filter { it.at == Spot.Aside }) {
        val goesTo = around().firstOrNull { seat -> soul.card.does.goesTo?.let { Scope(this, Cause(seat, soul.number)).it(seat) } == true } ?: continue

        return asSoul(soul.number, goesTo)
    }

    val players = around().filter { this[it].most != mostHealth(it.target) }
    val fought = monsters.filter { it.most != mostHealth(it.target) }
    if (players.isEmpty() && fought.isEmpty()) return null

    fun left(hurt: Int, before: Int, now: Int) = (hurt - (before - now).coerceAtLeast(0)).coerceAtLeast(0)
    val table = players.fold(this) { table, seat -> mostHealth(seat.target).let { now -> table.with(seat) { copy(hurt = left(hurt, most, now), most = now) } } }

    return fought.fold(table) { on, monster -> mostHealth(monster.target).let { now -> on.with(monster.number) { copy(hurt = left(hurt, most, now), most = now) } } }
}

/** The deaths of whatever has no health left put on the stack, a monster's above a player's, or null where there are none. */
private fun Table.dying(): Table? {
    val dying = stack.filterIsInstance<Waiting.Dying>().map { it.who }
    val players = around().filter { !this[it].isDead && it.target !in dying && health(it.target) == 0 }
    val fought = monsters.filter { it.target !in dying && health(it.target) == 0 }
    if (players.isEmpty() && fought.isEmpty()) return null

    // The last on the stack happens first: monsters, then players in turn
    val deaths = players.asReversed().map { it to Waiting.Dying(0, it, it.target, this[it].lastHit?.by, this[it].lastHit?.roll) } + fought.map { active to Waiting.Dying(0, active, it.target, it.lastHit?.by, it.lastHit?.roll) }

    return deaths.fold(this) { table, (_, death) -> table.pushed { death.copy(number = it) } }
}

/** Puts what [waiting] makes of its number on the stack. Whatever was being responded to is so again once that is over. */
fun Table.pushed(waiting: (Int) -> Waiting): Table = copy(stack = stack + waiting(born), born = born + 1, window = null)

/** The first empty slot filled, but for that of a monster whose death is not over, or null where none is empty. */
private fun Table.filled(): Table? {
    for (stock in listOf(Stock.TREASURE, Stock.MONSTERS)) {
        if (piles.getValue(stock).run { deck + discard }.isEmpty()) continue
        val slot = (0 until slots.getValue(stock)).map { Spot.Slot(stock, it) }.firstOrNull { spot -> things.none { it.at == spot } && stack.none { it is Waiting.Step && it.slot == spot } } ?: continue

        return turnedUp(stock, slot).second
    }

    return null
}

/** The top card of [stock], which has one, put in [slot]: an event goes to the discard as it goes off, so what lay there is not covered. */
fun Table.turnedUp(stock: Stock, slot: Spot.Slot): Pair<Thing, Table> {
    val (cards, drawn) = drawn(stock, 1)
    val copy = cards.single()
    if (!copy.card.isEvent) return drawn.placed(copy, slot)

    val (thing, table) = drawn.placed(copy, Spot.Between)
    val gone = table.happens(Event.Arrived(thing.number))

    // A curse waits to be given to someone
    return thing to if (copy.card.isCurse) gone else gone.without(thing.number).with(stock) { copy(discard = discard + copy) }
}
