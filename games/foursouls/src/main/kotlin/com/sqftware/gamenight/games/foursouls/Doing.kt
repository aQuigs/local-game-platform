package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.RestrictsSuspension
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * What [seat] is to pick one of [options] for. [silence] is what saying nothing comes to, for a question with a clock: one asked off its player's turn that
 * they may decline, or whose answer matters little. [cards] are what they are shown to pick from, or just to see, or everyone where it [isShownToAll].
 */
data class Question(val seat: Seat, val says: String, val options: List<Target>, val silence: Target? = null, val cards: List<Copy> = emptyList(), val isShownToAll: Boolean = false, val canGoBack: Boolean = false)

/** What was said since an effect began, which is said again each time it is run. */
sealed interface Said {
    data class Answered(val with: Target) : Said

    /** Something else that was done while a question was open. */
    data class Meanwhile(val what: Aside) : Said
}

/** What anyone may do at any time, which no card has to do with. */
sealed interface Aside {
    data class Gives(val from: Seat, val to: Seat, val cents: Int) : Aside
    data class LetsGo(val seat: Seat, val isOn: Boolean) : Aside
    data class Leaves(val away: Set<Seat>) : Aside
}

fun Table.after(aside: Aside): Table = when (aside) {
    is Aside.Gives -> with(aside.from) { copy(cents = cents - aside.cents) }.with(aside.to) { copy(cents = cents + aside.cents) }
    is Aside.LetsGo -> copy(letting = if (aside.isOn) letting + aside.seat else letting - aside.seat)
    is Aside.Leaves -> copy(away = aside.away)
}

/** That [act] has got as far as [question], having begun [from] a table and heard what was [said] since. */
data class Asked(val question: Question, val act: Act, val from: Table, val said: List<Said>)

/** The table once [act] is over, or as it is when that comes to something not yet [said]. */
fun Table.run(act: Act, said: List<Said> = emptyList()): Table {
    val doing = Doing(this, act.cause, said)
    val all: suspend Doing.() -> Unit = { happens(act) }
    val isAsking = all.startCoroutineUninterceptedOrReturn(doing, NeverResumed) == COROUTINE_SUSPENDED

    return if (isAsking) doing.table.copy(asked = Asked(checkNotNull(doing.question), act, this, said)) else doing.table
}

/** An effect that asks is begun again with the answer, and never gone on with, since a table may be answered in more than one way. */
private object NeverResumed : Continuation<Unit> {
    override val context = EmptyCoroutineContext

    override fun resumeWith(result: Result<Unit>) = error("An effect was gone on with")
}

/** The [table] while something happens to it, and all that a card can do. */
@RestrictsSuspension
class Doing(override var table: Table, cause: Cause, private val said: List<Said> = emptyList()) : Scope(table, cause) {
    private var heard = 0

    /** What it has got to, and has yet to hear the answer of. */
    var question: Question? = null
        private set

    suspend fun ask(question: Question): Target {
        while (true) {
            when (val next = said.getOrNull(heard++)) {
                is Said.Answered -> return next.with
                is Said.Meanwhile -> table = table.after(next.what)

                null -> suspendCoroutineUninterceptedOrReturn<Unit> {
                    this.question = question
                    COROUTINE_SUSPENDED
                }
            }
        }
    }

    // Asking

    /** One of [options], for which nobody is asked where there is only one, or null where there is none. */
    suspend fun <T : Any> choose(options: List<T>, by: Seat = me, says: String = "Which one?", cards: List<Copy> = emptyList(), isQuick: Boolean = false): T? {
        if (options.size < 2) return options.firstOrNull()
        val targets = options.map(::target)
        val answer = ask(Question(by, says, targets, silence = targets.first().takeIf { isQuick && by != table.active }, cards = cards))

        return options[targets.indexOf(answer)]
    }

    /** As many of [options] as they like, one at a time. */
    suspend fun <T : Any> chooseAny(options: List<T>, says: String): List<T> {
        val chosen = mutableListOf<T>()

        while (chosen.size < options.size) {
            val left = options - chosen.toSet()
            val answer = ask(Question(me, says, left.map(::target) + DONE, silence = DONE.takeIf { !isMyTurn }))
            chosen += left.firstOrNull { target(it) == answer } ?: break
        }

        return chosen
    }

    suspend fun choosePlayer(of: List<Seat> = players, says: String = "Which player?"): Seat? = choose(of, says = says)
    suspend fun chooseMonster(): Thing? = choose(monsters, says = "Which monster?")
    suspend fun chooseNumber(from: IntRange): Int = checkNotNull(choose(from.toList(), says = "Which number?"))
    suspend fun chooseStock(): Stock = checkNotNull(choose(Stock.entries, says = "Which deck?"))

    /** The place in [words] of the one they pick. */
    suspend fun pick(vararg words: String, says: String = "Which one?", cards: List<Copy> = emptyList()): Int = words.indexOf(choose(words.toList(), says = says, cards = cards))

    // Cents and loot

    fun gain(cents: Int, who: Seat = me) {
        val more = changed(Coming.GAIN, cents, who.target)
        table = table.with(who) { copy(this.cents + more) }
    }

    fun lose(cents: Int, who: Seat = me) {
        table = table.with(who) { copy((this.cents - cents).coerceAtLeast(0)) }
    }

    fun stealCents(from: Seat, cents: Int) {
        val taken = minOf(cents, cents(from))
        table = table.with(from) { copy(this.cents - taken) }.with(me) { copy(this.cents + taken) }
    }

    fun loot(many: Int, who: Seat = me) {
        val more = changed(Coming.LOOT, many, who.target)
        val fromDiscard = table.lasting.firstOrNull { it.what == Stat.LOOT_FROM_DISCARD }.takeIf { more > 0 }

        table = if (fromDiscard == null) {
            table.drawn(Stock.LOOT, more).let { (cards, left) -> left.with(who) { copy(hand = hand + cards) } }
        } else {
            table.copy(lasting = table.lasting - fromDiscard).with(who) { copy(hand = hand + discard(Stock.LOOT).takeLast(more).asReversed()) }.with(Stock.LOOT) { copy(discard = discard.dropLast(more)) }
        }
    }

    suspend fun discard(many: Int, who: Seat = me) {
        repeat(minOf(many, hand(who).size)) { discard(checkNotNull(choose(hand(who), by = who, says = "Discard which card?")), who) }
    }

    fun discard(card: Copy, who: Seat = me) {
        table = table.with(who) { copy(hand = hand - card) }.with(Stock.LOOT) { copy(discard = discard + card) }
    }

    fun giveLoot(card: Copy, from: Seat, to: Seat) {
        table = table.with(from) { copy(hand = hand - card) }.with(to) { copy(hand = hand + card) }
    }

    fun stealLootAtRandom(from: Seat) {
        if (hand(from).isEmpty()) return
        val (card, left) = table.random { hand(from).random(it) }
        table = left
        giveLoot(card, from, me)
    }

    /** One they pick, having looked. */
    suspend fun stealLoot(from: Seat) {
        choose(hand(from), says = "Steal which card?", cards = hand(from))?.let { giveLoot(it, from, me) }
    }

    /** Looks at the hand of [with], and may give one of their own for one of theirs. */
    suspend fun swapFromHand(with: Seat) {
        if (hand(me).isEmpty()) return look(hand(with), "Their hand")
        val taken = ask(Question(me, "Take which card, for one of yours?", hand(with).map(::target) + DONE, silence = DONE.takeIf { !isMyTurn }, cards = hand(with))) as? Target.OfCard ?: return
        val given = checkNotNull(choose(hand(me), says = "Give which card?"))

        giveLoot(taken.copy, from = with, to = me)
        giveLoot(given, from = me, to = with)
    }

    fun handsToTheLeft() {
        val hands = table.seats.map { it.hand }
        table = table.copy(seats = table.seats.mapIndexed { index, player -> player.copy(hand = hands[(index - 1).mod(hands.size)]) })
    }

    // Health

    fun damage(who: Seat?, amount: Int, then: Cause? = following) = damage(who?.target, amount, then = then)
    fun damage(who: Thing?, amount: Int) = damage(who?.target, amount)

    /** Puts [amount] of damage on the stack, for the dead too: as combat damage where it passes on what was [like] that. */
    fun damage(who: Target?, amount: Int, like: Event.Hurt? = null, then: Cause? = following) {
        if (who == null || amount <= 0) return
        table = table.pushed { Waiting.Hit(it, me, who, amount, source, isCombat = like?.isCombat == true, roll = like?.roll, then = then) }
    }

    /** One for each, to happen in turn order. */
    fun everyoneIsHurt(amount: Int, who: List<Seat> = table.around(me)) = who.asReversed().forEach { damage(it, amount) }

    fun heal(who: Target, amount: Int) {
        table = when (who) {
            is Target.OfPlayer -> if (table[who.seat].isDead) table else table.with(who.seat) { copy(hurt = (hurt - amount).coerceAtLeast(0)) }
            is Target.OfThing -> table.with(who.number) { copy(hurt = (hurt - amount).coerceAtLeast(0)) }
            else -> return
        }
    }

    fun heal(thing: Thing?, amount: Int) {
        if (thing != null) heal(thing.target, amount)
    }

    /** Whether they had it to pay, which is no damage. */
    fun payHealth(amount: Int): Boolean {
        if (table[me].isDead || health(me) < amount) return false
        table = table.hurt(me.target, amount, Event.Hurt(me.target, 0, me, source, isCombat = false, roll = null))

        return true
    }

    /** Leaves them no health, of which they then die unless something stops it. */
    fun kill(who: Target?) {
        if (who is Target.OfPlayer && table[who.seat].isDead) return
        val hit = Event.Hurt(who ?: return, 0, me, source, isCombat = false, roll = null)
        table = table.hurt(who, table.mostHealth(who), hit)
    }

    fun shield(who: Target, shield: Shield) {
        table = table.copy(lasting = table.lasting + Lasting(following ?: cause, who, shield = shield, isOnce = shield.points == 0))
    }

    fun shield(who: Seat, points: Int) = shield(who.target, Shield(points = points))

    fun boost(who: Target, atk: Int = 0, hp: Int = 0, dc: Int = 0, rolls: Int = 0) = listOf(Stat.ATTACK to atk, Stat.HEALTH to hp, Stat.DICE to dc, Stat.ROLL to rolls)
        .filter { (_, more) -> more != 0 }.forEach { (stat, more) -> lasts(Lasting(cause, who, stat, more)) }

    fun boost(who: Seat, atk: Int = 0, hp: Int = 0, rolls: Int = 0) = boost(who.target, atk, hp, rolls = rolls)

    fun boost(thing: Thing?, atk: Int = 0, dc: Int = 0) {
        if (thing != null) boost(thing.target, atk = atk, dc = dc)
    }

    fun lasts(lasting: Lasting) {
        table = table.copy(lasting = table.lasting + lasting)
    }

    // Dice

    /** Throws a die, which counts once everyone has had a moment to change it. Its player throws it, unless they are slow to while others wait. */
    suspend fun roll(then: Cause? = following) {
        val throws = Target.OfWord("Roll")
        ask(Question(me, "Roll the die", listOf(throws), silence = throws.takeIf { !isMyTurn }))

        throwsDie(then = then)
    }

    fun throwsDie(fight: Int? = null, then: Cause? = null) {
        val (value, left) = table.random { it.nextInt(1, 7) }
        table = left.pushed { Waiting.Roll(it, me, value, fight, then) }
    }

    fun rerollDie(roll: Waiting.Roll) {
        val (value, left) = table.random { it.nextInt(1, 7) }
        table = left
        waits(roll.copy(value = value, throws = roll.throws + 1, hasBeenSeen = false))
    }

    fun setDie(roll: Waiting.Roll, to: Int) {
        if (to.coerceIn(1, 6) != roll.value) waits(roll.copy(value = to.coerceIn(1, 6), hasBeenSeen = false))
    }

    fun turnDie(roll: Waiting.Roll, by: Int) = setDie(roll, roll.value + by)

    private fun waits(now: Waiting) {
        table = table.copy(stack = table.stack.map { if (it.number == now.number) now else it })
    }

    // The stack

    /** Takes [waiting] away as if it had never been: a loot card goes to the discard, and whoever was dying lives. */
    fun cancel(waiting: Waiting) {
        table = table.copy(stack = table.stack - waiting)
        if (waiting is Waiting.Loot && waiting.thing != null) table.thing(waiting.thing)?.let(::putInDiscard)
        if (waiting is Waiting.WentOff) putAwayCurse(waiting.cause)
        if (waiting is Waiting.Dying) table = table.revived(waiting.who)
    }

    /** A curse that has turned up, for whom that was to say, goes to the discard if it is still nobody's. */
    fun putAwayCurse(cause: Cause) {
        cause.source?.let(table::thing)?.takeIf { it.at == Spot.Between && it.card.isCurse }?.let(::putInDiscard)
    }

    /** Puts a copy of the loot card just played on top of it, aimed anew. */
    suspend fun copyLoot() {
        val loot = playedLoot ?: return
        val part = checkNotNull(loot.cause.part)
        val aim = part.ability.aim?.let { aimsAnew(part, it) ?: return }

        table = table.pushed { Waiting.Loot(it, null, Cause(me, null, part, aim, fixed(part.ability, aim, source = null))) }
    }

    /** Cancels everything, but for the rest of a death, and goes on to the end of the turn. */
    fun cutShort() {
        table.stack.filter { it !is Waiting.Step }.asReversed().forEach(::cancel)
        table.due.forEach { putAwayCurse(it.cause) }
        table = table.copy(due = emptyList()).withoutFight()
        if (table.turn.phase < Phase.END) ends()
    }

    /** What is about to happen, but for so much of the damage it is, or none of it. */
    fun prevent(most: Int = Int.MAX_VALUE) {
        val hit = coming as? Waiting.Hit ?: return
        if (hit.amount <= most) cancel(hit) else waits(hit.copy(amount = hit.amount - most))
    }

    fun preventDeath() {
        (coming as? Waiting.Dying)?.let(::cancel)
    }

    // Things

    fun treasure(many: Int = 1, who: Seat = me) {
        val (cards, left) = table.drawn(Stock.TREASURE, many)
        table = left
        cards.forEach { gains(it, who) }
    }

    /** As it is, from where it lay out of play. */
    fun gains(thing: Thing, who: Seat) {
        table = table.without(thing.number)
        gains(thing.copy, who)
    }

    /** Puts [card] into play with [who]. */
    fun gains(card: Copy, who: Seat, change: Thing.() -> Thing = { this }) {
        table = table.placed(card, Spot.With(who), change).let { (thing, table) -> table.happens(Event.Arrived(thing.number)) }
    }

    /** Whether it was destroyed, which it is not once it is gone, as a card that destroyed itself first is. */
    fun destroy(thing: Thing?): Boolean {
        if (thing == null || thing.isEternal || table.thing(thing.number) == null) return false
        if (thing.card.does.isSoulWhenDestroyed && thing.seat != null) return false.also { becomeSoul(thing) }

        putInDiscard(thing)
        return true
    }

    /** A bonus soul has no discard to go to. */
    fun putInDiscard(thing: Thing) {
        table = table.without(thing.number)
        thing.copy.card.stock?.let { stock -> table = table.with(stock) { copy(discard = discard + thing.copy) } }
    }

    fun steal(thing: Thing?) = pass(thing, me)

    fun pass(thing: Thing?, to: Seat) {
        val number = (thing ?: return).number
        table = if (thing.isSoul) table.asSoul(number, to) else table.with(number) { copy(at = Spot.With(to)) }
    }

    /** Destroys it, and whoever had it has the next treasure instead, as the shop does by itself. */
    fun reroll(item: Thing) {
        val of = item.seat
        if (destroy(item) && of != null) treasure(who = of)
    }

    fun randomPlayer(): Seat = table.random { players.random(it) }.let { (seat, left) -> seat.also { table = left } }

    /** The one of [options] that more players pick than any other, if there is one, each in turn. */
    suspend fun <T : Any> vote(options: List<T>, says: String): T? {
        val votes = table.around(me).mapNotNull { choose(options, by = it, says = says) }.groupingBy { it }.eachCount()

        return votes.filterValues { it == votes.values.max() }.keys.singleOrNull()
    }

    fun swap(one: Thing?, other: Thing) {
        if (one == null) return

        table = table.with(one.number) { copy(at = other.at) }.with(other.number) { copy(at = one.at) }
    }

    fun recharge(thing: Thing?) {
        table = table.with((thing ?: return).number) { copy(isUsed = false) }
    }

    fun becomeSoul(thing: Thing?, losesAbilities: Boolean = false) {
        table = table.asSoul((thing ?: return).number, table.holder(thing)) { copy(isBlank = losesAbilities) }
    }

    /** What was used and destroyed comes back as a soul of theirs. */
    fun takeAsSoul() {
        val card = cause.copy ?: return
        if (card !in discard(Stock.TREASURE)) return

        table = table.with(Stock.TREASURE) { copy(discard = discard - card) }.placed(card, Spot.Between).let { (soul, left) -> left.asSoul(soul.number, me) }
    }

    /** Has this be a copy of [thing]. */
    fun copy(thing: Thing, forTheTurn: Boolean = false) {
        table = table.with((self ?: return).number) { copy(copying = thing.card, copiesTonight = forTheTurn) }
    }

    fun addCounters(thing: Thing?, many: Int) {
        table = table.with((thing ?: return).number) { copy(counters = counters + many) }
    }

    /** What [cause] sets off once what it does now is over. */
    private val following: Cause? get() = cause.part?.run { ability.then?.let { cause.copy(part = Part(card, it)) } }

    /** What [amount] of what is [coming] to [who] comes to, by all that changes it. */
    fun changed(coming: Coming, amount: Int, who: Target): Int = changedBy(table.changes(coming, who), amount)

    /** By each in turn, until nothing is left of it. */
    fun changedBy(changes: List<Changing>, amount: Int): Int = changes.fold(amount) { left, change -> if (left <= 0) left else change(this, left) }.coerceAtLeast(0)

    companion object {
        val DONE = Target.OfWord("Done")
        val NO = Target.OfWord("No")
        val BACK = Target.OfWord("Put it back")
    }
}

/** One thing that changes what comes to a player, as [name] says it. */
class Changing(val name: String, private val change: Doing.(Int) -> Int) {
    operator fun invoke(doing: Doing, amount: Int): Int = doing.change(amount)
}

/** All that changes what is [coming] to [who]. */
fun Table.changes(coming: Coming, who: Target): List<Changing> {
    fun Doing.by(me: Seat, source: Int?, change: Change, amount: Int) = Doing(table, Cause(me, source)).let { by -> change.change(by, amount).also { table = by.table } }

    val printed = inPlay.filter { holder(it).target == who && it.at !is Spot.Slot }.flatMap { thing -> thing.card.does.changes.filter { it.of == coming && it.within == null }.map { thing to it } }
        .sortedBy { (_, change) -> change.isLast }.map { (thing, change) -> Changing(thing.card.name) { by(holder(thing), thing.number, change, it) } }
    val lasting = lasting.filter { it.about == null || it.about == who }.flatMap { lasts ->
        val part = lasts.cause.part
        val said = part?.card?.does?.changes.orEmpty().filter { it.of == coming && it.within == part?.number }

        said.map { change ->
            Changing(checkNotNull(part).card.name) { amount ->
                by(lasts.cause.me, lasts.cause.source, change, amount).also { if (lasts.isOnce) table = table.copy(lasting = table.lasting - lasts) }
            }
        }
    }

    return printed + lasting + if (coming == Coming.DAMAGE) this.lasting.shields(who) else emptyList()
}
