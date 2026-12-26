package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import kotlinx.serialization.Serializable

/** Something that waits to happen, which everyone may respond to first. */
@Serializable
sealed interface Waiting {
    val number: Int

    /** On whose behalf it happens, and what of a card does, if anything. */
    val cause: Cause
    val by: Seat get() = cause.me

    /** A loot card that is played, or a copy of one, which comes from no thing. */
    @Serializable
    data class Loot(override val number: Int, override val cause: Cause) : Waiting

    /** An ability that was used. */
    @Serializable
    data class Use(override val number: Int, override val cause: Cause) : Waiting

    /** One that went off by itself. */
    @Serializable
    data class WentOff(override val number: Int, override val cause: Cause) : Waiting

    /**
     * A die that shows [value] after so many [throws], none where it was picked from several, in the [fight] with the monster of that number if it is for one. What may turn it but
     * once and has is among [turnedBy]. Whoever is [next] throws one of their own after it, for the same card. Once it [has landed][hasLanded],
     * it may be [turned]. Of all that makes it another number, which is its [tale], everyone has seen so many steps [told]: each card as it comes, and then what that does.
     */
    @Serializable
    data class Roll(
        override val number: Int, override val cause: Cause, val value: Int, val fight: Int? = null, val throws: Int = 1, val turnedBy: Set<Int> = emptySet(), val hasBeenSeen: Boolean = false,
        val next: List<Seat> = emptyList(), val hasLanded: Boolean = false, val turned: List<Turned> = emptyList(), val tale: List<Turned> = emptyList(), val told: Int = 0,
    ) : Waiting {
        val thrownAs: Int get() = turned.firstOrNull()?.from ?: value
        val isTold: Boolean get() = told == tale.size * 2
        val isFalling: Boolean get() = throws > 0 && !hasLanded

        /** What it was last seen to become, or as it was thrown. */
        val shown: Int get() = if (told < 2) thrownAs else tale[told / 2 - 1].to
    }

    /** Damage that comes [from] a thing and is some player's doing, where that is so. */
    @Serializable
    data class Hit(
        override val number: Int, override val cause: Cause, val who: Target, val amount: Int, val from: Int?, val doer: Seat? = null, val isCombat: Boolean = false, val roll: Int? = null, val hasBeenSeen: Boolean = false,
    ) : Waiting

    @Serializable
    data class Dying(override val number: Int, override val cause: Cause, val who: Target, val killer: Seat?, val roll: Int?, val hasBeenSeen: Boolean = false) : Waiting

    /** What whoever's turn it is says they will do, before they pick what to do it to. */
    @Serializable
    data class Declared(override val number: Int, override val cause: Cause, val what: Declaration) : Waiting

    /** Part of the rest of a death, which nobody responds to. The [slot] is where that [monster] lay, which is not filled before it is over. */
    @Serializable
    data class Step(override val number: Int, override val cause: Cause, val what: Rest, val who: Target, val monster: Card? = null, val slot: Spot? = null, val roll: Int? = null) : Waiting
}

/** That a [card], if it is one, makes a roll of [from] one of [to], by adding so [many], or 0 where it does something else. It is no more than a 6 and no less than a 1. */
@Serializable
data class Turned(val card: Card?, val many: Int, val from: Int, val to: Int) {
    val isCut: Boolean get() = from + many !in Die.faces

    /** The same, done to a roll of [number] instead. */
    fun after(number: Int) = copy(from = number, to = if (many == 0) to else (number + many).coerceIn(Die.faces))
}

/** This tale as it goes on from one that everyone has [seen], or from the start where that would come to another number. */
private fun List<Turned>.after(seen: List<Turned>): List<Turned> {
    val new = toMutableList()
    for (old in seen) new.remove(new.firstOrNull { it.card == old.card && it.many == old.many } ?: return this)

    val all = new.fold(seen) { tale, next -> tale + next.after(tale.lastOrNull()?.to ?: next.from) }
    return if (all.lastOrNull()?.to == lastOrNull()?.to) all else this
}

enum class Declaration(val word: String, val told: String) { ATTACK("Attack", "is about to attack"), BUY("Buy", "is about to buy something"), END(endTurn.word, "ends their turn") }

/** What follows a death: a monster's rewards and what remains of it, or a player's penalty. What waits for either to be paid comes right after. */
enum class Rest { REWARDS, PENALTY, PAID, REMAINS }

/** An ability that has gone off, and is yet to go on the stack. */
@Serializable
data class Due(val cause: Cause, val isTheGames: Boolean)

/**
 * A moment for everyone to respond to the top of the stack, with a [number] that no other has. It has closed once all have said OK, as whoever can't respond or lets things go does at once.
 * Those who are [holding] have said to wait, for as long as they like. It starts anew each time that ends, which [turns] counts.
 */
@Serializable
data class Window(val number: Int, val okayed: Set<Seat>, val holding: Set<Seat> = emptySet(), val turns: Int = 0)

/** The table with all that has gone off with [event] due to go on the stack. */
fun Table.happens(event: Event): Table {
    fun Thing.goesOff(): List<Due> {
        val scope = scopeOf(this, event)

        return cards.flatMap { card ->
            card.does.abilities.filter { it.within == null && it.moment?.isNow?.invoke(scope) == true && it.onlyIf(scope) }.map { Due(Cause(scope.me, number, Part(card, it.number), event = event, copy = copy), isTheGames = at.seat == null) }
        }
    }
    // What is not in play, as a monster that is dying or is a soul, has something to say only to its own coming and going, but for a bonus soul
    val gone = things.filter { (it.at == Spot.Aside && !it.isBlank || event == Event.Arrived(it.number) || event == Event.Paid(it.target)) && it !in inPlay }
    val lasting = lasting.filter { it.what == null }.flatMap { lasts ->
        val part = lasts.cause.part ?: return@flatMap emptyList()
        val scope = Scope(this, lasts.cause.copy(event = event))

        part.card.does.abilities.filter { it.within == part.number && it.moment?.isNow?.invoke(scope) == true }.map { lasts to Due(lasts.cause.copy(part = Part(part.card, it.number), event = event), isTheGames = false).takeIf { _ -> it.onlyIf(scope) } }
    }

    val tallied = tallied(event)
    return tallied.copy(due = tallied.due + (inPlay + gone).flatMap { it.goesOff() } + lasting.mapNotNull { it.second }, lasting = this.lasting - lasting.map { it.first }.filter { it.isOnce }.toSet())
}

/** With whatever [event] adds to a goal, and that something is reached once enough of them are met. */
private fun Table.tallied(event: Event): Table = inPlay.fold(this) { table, thing ->
    val goals = thing.card.does.goals ?: return@fold table
    val scope = scopeOf(thing, event)
    val now = thing.copy(tally = goals.each.mapIndexed { index, (many, moment) -> minOf(many, thing.tally.getOrElse(index) { 0 } + if (moment.isNow(scope)) 1 else 0) })

    table.with(thing.number) { copy(tally = now.tally) }.run { if (thing.isStuck && !now.isStuck) happens(Event.Reached(thing.number)) else this }
}

/** What [seat] could answer the top of the stack with, by all that everyone can see. */
fun Table.canRespond(seat: Seat): Boolean = this[seat].hand.isNotEmpty() && mayPlayLoot(seat) || uses(seat).isNotEmpty()

/** The table as far as it goes without anyone: to a question, a moment to respond, something to see, a choice for whoever's turn it is, or the end. */
fun Table.settled(): Table = generateSequence(this) { it.next() }.last()

/** The table with the first thing there is to do done, or null while it waits for someone. */
internal fun Table.next(): Table? {
    if (isShowing || winners.isNotEmpty() || opening != null || asked != null) return null
    if (won != null) return copy(isShowing = true)

    checked()?.let { return it }
    dying()?.let { return it }
    filled()?.let { return it }
    if (due.isNotEmpty()) return run(nextDue())

    val top = stack.lastOrNull() ?: return if (rounds.isEmpty()) nextPhase() else copy(rounds = emptyMap())
    if (top is Waiting.Step) return copy(stack = stack.dropLast(1)).run(Act.Happens(top))
    if (window == null) return (top as? Waiting.Roll)?.let(::telling) ?: opened(top)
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

/** The table with more seen of what makes [roll] another number, or null once all of that has been. */
private fun Table.telling(roll: Waiting.Roll): Table? {
    val tale = taleOf(roll).after(roll.tale)
    val now = if (roll.tale != tale) roll.copy(tale = tale, told = tale.zip(roll.tale).takeWhile { (now, before) -> now == before }.size * 2) else if (!roll.isTold) roll.copy(told = roll.told + 1) else return null

    return copy(stack = stack.dropLast(1) + now, isShowing = tale.isNotEmpty())
}

/** The roll that everyone is seeing the tale of, rather than a soul that was won since. */
internal val Table.telling: Waiting.Roll? get() = (stack.lastOrNull() as? Waiting.Roll)?.takeIf { isShowing && won == null && it.tale.isNotEmpty() }

/** Who played it, if it is a play. */
internal val Waiting.player: Seat? get() = by.takeIf { this is Waiting.Loot || this is Waiting.Use || this is Waiting.Declared }

/** Opens a window for [top], or shows it for a moment where nobody could respond, but for a declaration, which nobody then need see, or a roll that everyone just saw change. */
private fun Table.opened(top: Waiting): Table {
    val asked = around().filter { it != top.player && it !in letting && canRespond(it) }

    val isSeen = top is Waiting.Declared || top is Waiting.Roll && top.tale.isNotEmpty()
    val now = if (top is Waiting.Roll) top.copy(hasLanded = true) else top

    return copy(stack = stack.dropLast(1) + now, window = Window(born, (around() - asked.toSet()).toSet()), born = born + 1, isShowing = asked.isEmpty() && !isSeen)
}

/** Wins, bonus souls, and what losing health at its most takes off. */
private fun Table.checked(): Table? {
    val won = around().filter { score(it) >= Table.SOULS }.toSet()
    if (won.isNotEmpty()) return copy(winners = won)

    for (soul in things.filter { it.at == Spot.Aside }) {
        val goesTo = around().firstOrNull { seat -> soul.card.does.goesTo?.let { Scope(this, Cause(seat, soul.number)).it(seat) } == true && canGainSouls(seat) }
        if (goesTo != null) return gainedSoul(soul.number, goesTo)

        val isReached = !soul.isBlank && soul.card.does.reaches?.invoke(Scope(this, Cause(active, soul.number))) == true
        if (isReached) return happens(Event.Reached(soul.number)).with(soul.number) { copy(isBlank = true) }
    }

    withGoldenOnes()?.let { return it }

    val changed = (around().map { it.target } + bodies.map { it.target }).filter { body(it)?.most != mostHealth(it) }
    if (changed.isEmpty()) return null

    return changed.fold(this) { table, of -> mostHealth(of).let { now -> table.with(of) { copy(hurt = (hurt - (most - now).coerceAtLeast(0)).coerceAtLeast(0), most = now) } } }
}

/** With what has the abilities of all with gold counters on them having those there are now, or null where it has. */
private fun Table.withGoldenOnes(): Table? {
    val golden = inPlay.filter { it.gold > 0 }
    val with = inPlay.fold(this) { table, thing ->
        val lent = thing.gained.filter { it.until != null }
        val now = lent + if (thing.card.does.hasWhatGoldHas) (golden - thing).map { Borrowed(it.card) } else emptyList()

        if (now == thing.gained) table else table.with(thing.number) { copy(gained = now) }
    }

    return with.takeIf { it !== this }
}

/** Whether nothing keeps [seat] from winning any. */
fun Table.canGainSouls(seat: Seat): Boolean = inPlay.none { thing -> thing.says { it.gainsNoSouls } && (thing.at.seat ?: seat) == seat }

fun Table.gainedSoul(number: Int, seat: Seat): Table = asSoul(number, seat).happens(Event.GainedSoul(seat))

/** The deaths of whatever has no health left put on the stack, a player's lowest, or null where there are none. */
private fun Table.dying(): Table? {
    val dying = stack.filterIsInstance<Waiting.Dying>().map { it.who }
    // The last on the stack happens first: monsters, then players in turn
    val deaths = (around().filter { !this[it].isDead }.map { it.target }.asReversed() + bodies.map { it.target }).filter { it !in dying && health(it) == 0 }
    if (deaths.isEmpty()) return null

    return deaths.fold(this) { table, who ->
        val hit = body(who)?.lastHit
        table.pushed { Waiting.Dying(it, Cause((who as? Target.OfPlayer)?.seat ?: active), who, hit?.by, hit?.roll) }
    }
}

/** Puts what [waiting] makes of its number on the stack. Whatever was being responded to is so again once that is over. */
fun Table.pushed(waiting: (Int) -> Waiting): Table = copy(stack = stack + waiting(born), born = born + 1, window = null)

/** The first empty slot filled, but for that of a monster whose death is not over, or null where none is empty. */
private fun Table.filled(): Table? {
    for (stock in slots.keys.sorted()) {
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

    return if (copy.card.isEvent) drawn.wentOff(copy) else drawn.laid(copy, slot)
}

/** With [copy] in [slot], or in one more of its own if nothing may lie over or under it. A room that comes as the turn ends can't be used in it. */
internal fun Table.laid(copy: Copy, slot: Spot.Slot): Pair<Thing, Table> {
    if (slot.stock != Stock.MONSTERS) return placed(copy, slot) { copy(isDone = slot.stock == Stock.ROOMS && turn.phase >= Phase.END) }.let { (thing, table) -> thing to table.happens(Event.Arrived(thing.number)) }
    if (!copy.card.isIndomitable) return placed(copy, slot)
    val many = slots.getValue(slot.stock)

    return copy(slots = slots + (slot.stock to many + 1)).placed(copy, slot.copy(number = many))
}

/** With [event] gone off, a curse among them, which waits to be given to someone. */
internal fun Table.wentOff(event: Copy): Pair<Thing, Table> {
    val (thing, table) = placed(event, Spot.Between)
    val gone = table.happens(Event.Arrived(thing.number))

    return thing to if (event.card.isCurse) gone else gone.without(thing.number).with(Stock.MONSTERS) { copy(discard = discard + event) }
}
