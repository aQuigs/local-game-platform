package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.RestrictsSuspension
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * What [seat] is to pick one of [options] for. [silence] is what saying nothing comes to, for a question that they may decline or whose answer matters little:
 * it has a clock then, unless it is their turn. [cards] are what they are shown to pick from, or just to see, or everyone where it [isShownToAll], and [dice] the same, of which they pick one by its index.
 */
data class Question(val seat: Seat, val says: String, val options: List<Target>, val silence: Target? = null, val cards: List<Copy> = emptyList(), val dice: List<Int> = emptyList(), val isShownToAll: Boolean = false, val canGoBack: Boolean = false)

/** What was said since an effect began, which is said again each time it is run. */
sealed interface Said {
    data class Answered(val with: Target) : Said

    /** Something else that [by] did while a question was open. */
    data class Meanwhile(val by: Seat, val what: Action.Aside) : Said
}

/** The table after what was done [meanwhile], which no card has to do with. */
internal fun Table.after(meanwhile: Said.Meanwhile): Table = when (val what = meanwhile.what) {
    is Action.Gives -> with(meanwhile.by) { copy(cents = cents - what.cents) }.with(what.to) { copy(cents = cents + what.cents) }
    is Action.LetsGo -> copy(letting = if (what.isOn) letting + meanwhile.by else letting - meanwhile.by)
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
                is Said.Meanwhile -> table = table.after(next)

                null -> suspendCoroutineUninterceptedOrReturn<Unit> {
                    this.question = if (question.seat == table.active) question.copy(silence = null) else question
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
        val answer = ask(Question(by, says, targets, silence = targets.first().takeIf { isQuick }, cards = cards))

        return options[targets.indexOf(answer)]
    }

    suspend fun <T : Any> choose(aim: Aim<T>): T? = choose(every(aim), says = aim.asks)

    /** One of [options], or null where they would rather [not], for which they are shown [cards] even where there is nothing to pick. */
    suspend fun <T : Any> mayChoose(options: List<T>, says: String, by: Seat = me, cards: List<Copy> = emptyList(), isShownToAll: Boolean = false, not: Target = DONE): T? {
        if (options.isEmpty() && cards.isEmpty()) return null
        val answer = ask(Question(by, says, options.map(::target) + not, silence = not, cards = cards, isShownToAll = isShownToAll))

        return options.firstOrNull { target(it) == answer }
    }

    /** As many of [options] as they like, or up to so many, one at a time. */
    suspend fun <T : Any> chooseAny(options: List<T>, says: String, most: Int = options.size): List<T> {
        val chosen = mutableListOf<T>()

        repeat(minOf(most, options.size)) { chosen += mayChoose(options - chosen.toSet(), says) ?: return chosen }

        return chosen
    }

    suspend fun choosePlayer(of: List<Seat> = players, says: String = "Which player?"): Seat? = choose(of, says = says)
    suspend fun chooseMonster(): Thing? = choose(aMonster)
    suspend fun chooseNumber(from: IntRange): Int = checkNotNull(choose(from.toList(), says = "Which number?"))
    suspend fun chooseStock(): Stock = checkNotNull(choose(aDeck))

    // Cents and loot

    fun gain(cents: Int, who: Seat = me) {
        val more = changed(Coming.GAIN, cents, who.target)
        table = table.with(who) { copy(this.cents + more) }.run { if (more > 0) happens(Event.Gained(who)) else this }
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
        if (more == 0) return

        table = if (usesNext(Stat.LOOT_FROM_DISCARD) == null) {
            table.drawn(Stock.LOOT, more).let { (cards, left) -> left.with(who) { copy(hand = hand + cards) } }
        } else {
            table.with(who) { copy(hand = hand + discard(Stock.LOOT).takeLast(more).asReversed()) }.with(Stock.LOOT) { copy(discard = discard.dropLast(more)) }
        }
    }

    suspend fun discard(many: Int, who: Seat = me) {
        repeat(minOf(many, hand(who).size)) { discard(checkNotNull(choose(hand(who), by = who, says = "Discard which card?")), who) }
    }

    fun discard(card: Copy, who: Seat = me) {
        table = table.with(who) { copy(hand = hand - card) }.with(Stock.LOOT) { copy(discard = discard + card) }
    }

    /** All of it, and how many cards that was. */
    fun discardHand(who: Seat = me): Int = hand(who).onEach { discard(it, who) }.size

    fun giveLoot(card: Copy, from: Seat, to: Seat) {
        table = table.with(from) { copy(hand = hand - card) }.with(to) { copy(hand = hand + card) }
    }

    fun stealLootAtRandom(from: Seat) {
        if (hand(from).isNotEmpty()) giveLoot(table.random { hand(from).random(it) }.taken(), from, me)
    }

    suspend fun stealLoot(from: Seat) {
        choose(hand(from), says = "Steal which card?", cards = hand(from))?.let { giveLoot(it, from, me) }
    }

    /** Looks at the hand of [with], and may give one of their own for one of theirs. */
    suspend fun swapFromHand(with: Seat) {
        if (hand(me).isEmpty()) return look(hand(with), "Their hand")
        val taken = mayChoose(hand(with), "Take which card, for one of yours?", cards = hand(with)) ?: return
        val given = checkNotNull(choose(hand(me), says = "Give which card?"))

        giveLoot(taken, from = with, to = me)
        giveLoot(given, from = me, to = with)
    }

    fun handsToTheLeft() {
        val hands = table.seats.map { it.hand }
        table = table.copy(seats = table.seats.mapIndexed { index, player -> player.copy(hand = hands[(index - 1).mod(hands.size)]) })
    }

    // Health

    fun damage(who: Seat?, amount: Int, by: Seat? = doer, then: Cause? = cause.next) = damage(who?.target, amount, by = by, then = then)
    fun damage(who: Thing?, amount: Int) = damage(who?.target, amount)

    /** Puts [amount] of damage on the stack, for the dead too, which is [by] whoever its card says deals it: as combat damage where it passes on what was [like] that. */
    fun damage(who: Target?, amount: Int, like: Event.Hurt? = null, by: Seat? = doer, then: Cause? = cause.next) {
        if (who == null || amount <= 0) return
        table = table.pushed { Waiting.Hit(it, then ?: Cause(me), who, amount, source, by, isCombat = like?.isCombat == true, roll = like?.roll) }
    }

    /** One for each, to happen in turn order. What each of them takes is nobody's doing, unless the card says it is dealt. */
    fun everyoneIsHurt(amount: Int, who: List<Seat> = table.around(me), by: Seat? = null) = who.asReversed().forEach { damage(it, amount, by) }
    fun monstersAreHurt(amount: Int, but: Target? = null, by: Seat? = doer) = monsters.filter { it.target != but }.asReversed().forEach { damage(it.target, amount, by = by) }

    fun heal(who: Target, amount: Int) {
        if (who is Target.OfPlayer && table[who.seat].isDead) return
        table = table.with(who) { copy(hurt = (hurt - amount).coerceAtLeast(0)) }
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
    fun kill(who: Target?, by: Seat? = doer) {
        if (who is Target.OfPlayer && table[who.seat].isDead) return
        val hit = Event.Hurt(who ?: return, 0, by, source, isCombat = false, roll = null)
        table = table.hurt(who, table.mostHealth(who), hit)
    }

    /** Prevents so many [points] of the next damage to come to [who] this turn. */
    fun shield(who: Target, points: Int) = lasts(Lasting(cause, who, Stat.SHIELD, points, isOnce = true))
    fun shield(who: Seat, points: Int) = shield(who.target, points)

    fun boost(who: Target, atk: Int = 0, hp: Int = 0, dc: Int = 0, rolls: Int = 0) = listOf(Stat.ATTACK to atk, Stat.HEALTH to hp, Stat.DICE to dc, Stat.ROLL to rolls)
        .filter { (_, more) -> more != 0 }.forEach { (stat, more) -> lasts(Lasting(cause, who, stat, more)) }

    fun boost(who: Seat, atk: Int = 0, hp: Int = 0, rolls: Int = 0) = boost(who.target, atk, hp, rolls = rolls)

    fun boost(thing: Thing?, atk: Int = 0, dc: Int = 0) {
        if (thing != null) boost(thing.target, atk = atk, dc = dc)
    }

    fun lasts(lasting: Lasting) {
        table = table.copy(lasting = table.lasting + lasting)
    }

    /** What was done before to the next time that [stat] matters, which it now does: the first of them, where that was done more than once. */
    fun usesNext(stat: Stat): Lasting? = table.lasting.firstOrNull { it.what == stat }?.also { table = table.copy(lasting = table.lasting - it) }

    /** Ends all that had [stat] be more or less but once. */
    fun usesUp(stat: Stat) {
        table = table.copy(lasting = table.lasting.filterNot { it.isOnce && it.what == stat })
    }

    /** What that comes to, with the table as it left it. */
    fun <T> Pair<T, Table>.taken(): T = first.also { table = second }

    // Dice

    /** Throws a die, which counts once everyone has had a moment to change it. Its player throws it, unless they are slow to while others wait. */
    suspend fun roll(then: Cause? = cause.next) {
        val throws = Target.OfWord("Roll")
        ask(Question(me, "Roll the die", listOf(throws), silence = throws))

        throwsDie(then = then)
    }

    suspend fun throwsDie(fight: Int? = null, then: Cause? = null) {
        val several = usesNext(Stat.DICE_TO_PICK)
        val value = if (several == null) table.thrown().taken() else throwsSeveral(several.more, picker = several.cause.me)

        table = table.pushed { Waiting.Roll(it, then ?: Cause(me), value, fight, throws = if (several == null) 1 else 0) }
    }

    /** So [many] dice for all to see, of which [picker] says which one counts. */
    private suspend fun throwsSeveral(many: Int, picker: Seat): Int {
        val dice = List(many) { table.thrown().taken() }
        val picked = ask(Question(picker, "Which one counts?", dice.indices.map(Target::OfNumber), dice = dice, isShownToAll = true)) as Target.OfNumber

        return dice[picked.number]
    }

    fun rerollDie(roll: Waiting.Roll) = waits(roll.copy(value = table.thrown().taken(), throws = roll.throws + 1, hasBeenSeen = false))

    fun setDie(roll: Waiting.Roll, to: Int) {
        val value = to.coerceIn(Die.faces)
        if (value != roll.value) waits(roll.copy(value = value, hasBeenSeen = false))
    }

    fun turnDie(roll: Waiting.Roll, by: Int) = setDie(roll, roll.value + by)

    /** As that, which this then does no more to that roll. */
    fun turnDieOnce(roll: Waiting.Roll, by: Int) = turnDie(roll.copy(turnedBy = roll.turnedBy + setOfNotNull(source)), by)

    fun waits(now: Waiting) {
        table = table.copy(stack = table.stack.map { if (it.number == now.number) now else it })
    }

    // The stack

    /** Takes [waiting] away as if it had never been: a loot card goes to the discard, and whoever was dying lives. */
    fun cancel(waiting: Waiting) {
        table = table.copy(stack = table.stack - waiting)
        if (waiting is Waiting.Loot) waiting.cause.source?.let(table::thing)?.let(::putInDiscard)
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

        table = table.pushed { Waiting.Loot(it, Cause(me, null, part, aim, fixed(part.ability, aim, source = null))) }
    }

    /** Cancels everything, but for the rest of a death, and goes on to the end of the turn. */
    fun cutShort() {
        table.stack.filter { it !is Waiting.Step }.asReversed().forEach(::cancel)
        table.due.forEach { putAwayCurse(it.cause) }
        table = table.copy(due = emptyList()).withoutFight()
        if (table.turn.phase < Phase.END) table = table.ending()
    }

    /** Ends the attack that was said or is under way, which stays used. */
    fun cancelAttack() {
        if (!isAttacking) return
        val said = saidAttack
        table = table.run { if (said == null) this else copy(stack = stack - said, turn = attacked()) }.withoutFight()
    }

    /** What is about to happen, but for so much of the damage it is, or none of it. */
    fun prevent(most: Int = Int.MAX_VALUE) {
        val hit = coming as? Waiting.Hit ?: return
        if (hit.amount <= most) cancel(hit) else waits(hit.copy(amount = hit.amount - most))
    }

    fun preventDeath() {
        (coming as? Waiting.Dying)?.let(::cancel)
    }

    /** As that, and if it is the turn of whoever was to die, that ends. */
    fun preventDeathAndEndTurn() {
        val who = (coming as? Waiting.Dying)?.who
        preventDeath()
        if (who == whoeverTurnItIs.target) cutShort()
    }

    // Things

    fun treasure(many: Int = 1, who: Seat = me) {
        table.drawn(Stock.TREASURE, many).taken().forEach { gains(it, who) }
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
        if (thing.card.does.isSoulWhenDestroyed && thing.at is Spot.With) return false.also { becomeSoul(thing) }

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
        val of = item.at.seat
        if (destroy(item) && of != null) treasure(who = of)
    }

    fun randomPlayer(): Seat = table.random { players.random(it) }.taken()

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

    fun deactivate(thing: Thing) {
        table = table.with(thing.number) { copy(isUsed = true) }
    }

    /** All of theirs that is ever turned sideways, their character among it. */
    fun deactivateAll() = table.things(me).filter { it.isTapped }.forEach(::deactivate)

    /** Whether this has yet to do what it does once a turn, as it now does. */
    fun isFirstThisTurn(): Boolean {
        val thing = self?.takeUnless { it.isDone } ?: return false
        table = table.with(thing.number) { copy(isDone = true) }

        return true
    }

    fun wins(who: Seat) {
        table = table.copy(winners = setOf(who))
    }

    fun becomeSoul(thing: Thing?, losesAbilities: Boolean = false) {
        table = table.asSoul((thing ?: return).number, table.holder(thing)) { copy(isBlank = losesAbilities) }
    }

    /** What was used and destroyed, or an event that is over, comes back as a soul of theirs. */
    fun takeAsSoul() {
        val card = cause.copy ?: return
        val stock = checkNotNull(card.card.stock)
        if (card !in discard(stock)) return

        table = table.with(stock) { copy(discard = discard - card) }.placed(card, Spot.Between).let { (soul, left) -> left.asSoul(soul.number, me) }
    }

    /** Has this be a copy of [thing]. */
    fun copy(thing: Thing, forTheTurn: Boolean = false) {
        table = table.with((self ?: return).number) { copy(copying = thing.card, copiesTonight = forTheTurn) }
    }

    fun addCounters(thing: Thing?, many: Int) {
        table = table.with((thing ?: return).number) { copy(counters = counters + many) }
    }

    /** What [amount] of what is [coming] to [who] comes to, by all that changes it. */
    fun changed(coming: Coming, amount: Int, who: Target): Int = changedBy(table.changes(coming, who), amount)

    /** By each in turn, until nothing is left of it. */
    fun changedBy(changes: List<Changing>, amount: Int): Int = changes.fold(amount) { left, change -> if (left <= 0) left else change(this, left) }.coerceAtLeast(0)

    companion object {
        val DONE = Target.OfWord("Done")
        val NO = Target.OfWord("No")
    }
}

/** One thing that changes what comes to a player, as [name] says it. */
class Changing(val name: String, private val change: Doing.(Int) -> Int) {
    operator fun invoke(doing: Doing, amount: Int): Int = doing.change(amount)
}

private fun Doing.by(cause: Cause, change: Change, amount: Int) = Doing(table, cause).let { by -> change.change(by, amount).also { table = by.table } }

/** All that changes what is [coming] to [who]. */
fun Table.changes(coming: Coming, who: Target): List<Changing> {
    val printed = inPlay.filter { holder(it).target == who && it.at !is Spot.Slot }.flatMap { thing -> thing.card.does.changes.filter { it.of == coming && it.within == null }.map { thing to it } }
        .sortedBy { (_, change) -> change.order }.map { (thing, change) -> Changing(thing.card.name) { by(Cause(holder(thing), thing.number), change, it) } }

    return printed + lastingChanges(coming, who)
}

/** What was done before to change what is [coming] to [who], shields last. */
fun Table.lastingChanges(coming: Coming, who: Target): List<Changing> {
    val changes = lasting.filter { it.about == null || it.about == who }.flatMap { lasts ->
        val part = lasts.cause.part
        val said = part?.card?.does?.changes.orEmpty().filter { it.of == coming && it.within == part?.number }

        said.map { change ->
            Changing(checkNotNull(part).card.name) { amount ->
                by(Cause(lasts.cause.me, lasts.cause.source), change, amount).also { if (lasts.isOnce) table = table.copy(lasting = table.lasting - lasts) }
            }
        }
    }

    return changes + if (coming == Coming.DAMAGE) lasting.shields(who) else emptyList()
}
