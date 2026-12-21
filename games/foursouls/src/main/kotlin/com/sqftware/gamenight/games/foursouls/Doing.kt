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
 * The card it is [about], if any, is there for them to read.
 */
data class Question(val seat: Seat, val says: String, val options: List<Target>, val silence: Target? = null, val cards: List<Copy> = emptyList(), val dice: List<Int> = emptyList(), val isShownToAll: Boolean = false, val canGoBack: Boolean = false, val about: Copy? = null)

/** What was said since an effect began, which is said again each time it is run. */
sealed interface Said {
    data class Answered(val with: Target) : Said

    /** Something else that [by] did while a question was open. */
    data class Meanwhile(val by: Seat, val what: Action.Aside) : Said
}

/** The table after what was done [meanwhile], which no card has to do with. */
internal fun Table.after(meanwhile: Said.Meanwhile): Table = when (val what = meanwhile.what) {
    is Action.Gives -> given(what.cents, from = meanwhile.by, to = what.to)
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

    /** How much was paid for it, where that was up to its player. */
    var paid: Int? = null

    /** What it has got to, and has yet to hear the answer of. */
    var question: Question? = null
        private set

    suspend fun ask(question: Question): Target {
        while (true) {
            when (val next = said.getOrNull(heard++)) {
                is Said.Answered -> return next.with
                is Said.Meanwhile -> table = table.after(next)

                null -> suspendCoroutineUninterceptedOrReturn<Unit> {
                    this.question = question.copy(silence = question.silence.takeIf { question.seat != table.active }, about = question.about ?: cardHere)
                    COROUTINE_SUSPENDED
                }
            }
        }
    }

    // Asking

    /** One of [options], for which nobody is asked where there is only one, or null where there is none. */
    suspend fun <T : Any> choose(options: List<T>, by: Seat = me, says: String = "Which one?", cards: List<Copy> = emptyList(), isQuick: Boolean = false, about: Copy? = null): T? {
        if (options.size < 2) return options.firstOrNull()
        val targets = options.map(::target)
        val answer = ask(Question(by, says, targets, silence = targets.first().takeIf { isQuick }, cards = cards, about = about))

        return options[targets.indexOf(answer)]
    }

    suspend fun <T : Any> choose(aim: Aim<T>): T? = choose(every(aim), says = aim.asks)

    /** One of [options], or null where they would rather [not], for which they are shown [cards] even where there is nothing to pick. */
    suspend fun <T : Any> mayChoose(options: List<T>, says: String, by: Seat = me, cards: List<Copy> = emptyList(), isShownToAll: Boolean = false, not: Target = DONE, about: Copy? = null): T? {
        if (options.isEmpty() && cards.isEmpty()) return null
        val answer = ask(Question(by, says, options.map(::target) + not, silence = not, cards = cards, isShownToAll = isShownToAll, about = about))

        return options.firstOrNull { target(it) == answer }
    }

    /** As many of [options] as they like, or up to so many, one at a time. */
    suspend fun <T : Any> chooseAny(options: List<T>, says: String, most: Int = options.size): List<T> {
        val chosen = mutableListOf<T>()

        repeat(minOf(most, options.size)) { chosen += mayChoose(options - chosen.toSet(), says) ?: return chosen }

        return chosen
    }

    /** Whether [by] would like to do [what]. */
    suspend fun wants(what: String, says: String, by: Seat = me, not: String = "No"): Boolean = mayChoose(listOf(what), says, by = by, not = Target.OfWord(not)) != null

    suspend fun choosePlayer(of: List<Seat> = players, says: String = "Which player?"): Seat? = choose(of, says = says)
    suspend fun chooseMonster(): Thing? = choose(aMonster)
    suspend fun chooseNumber(from: IntRange, says: String = "Which number?"): Int = checkNotNull(choose(from.toList(), says = says))
    suspend fun chooseStock(aim: Aim<Stock> = aDeck): Stock = checkNotNull(choose(aim))

    // Cents and loot

    fun gain(cents: Int, who: Seat = me) {
        val isShared = cents > 0 && table.inPlay.anySays { it.sharesGains }
        for (seat in if (isShared) table.around(who) else listOf(who)) gains(cents, seat)
    }

    private fun gains(cents: Int, who: Seat) {
        val more = changed(Coming.GAIN, marked(Marked.CENTS, cents), who.target)
        table = table.with(who) { copy(this.cents + more) }.run { if (more > 0) happens(Event.Gained(who)) else this }
    }

    /** As a [price], that nothing keeps them from paying. */
    fun lose(cents: Int, who: Seat = me, isPrice: Boolean = false) {
        if (isPrice || !losesNothing(who)) table = table.with(who) { copy((this.cents - cents).coerceAtLeast(0)) }
    }

    fun losesNothing(who: Seat) = items(who).anySays { it.losesNothing }

    fun stealCents(from: Seat, cents: Int) {
        val taken = minOf(cents, cents(from))
        table = table.with(from) { copy(this.cents - taken) }.with(me) { copy(this.cents + taken) }
    }

    fun loot(many: Int, who: Seat = me) {
        val more = changed(Coming.LOOT, marked(Marked.LOOT, many), who.target)
        if (more == 0) return

        val had = hand(who).size
        table = if (usesNext(Stat.LOOT_FROM_DISCARD) == null) {
            table.drawn(Stock.LOOT, more).let { (cards, left) -> left.with(who) { copy(hand = hand + cards) } }
        } else {
            table.with(who) { copy(hand = hand + discard(Stock.LOOT).takeLast(more).asReversed()) }.with(Stock.LOOT) { copy(discard = discard.dropLast(more)) }
        }
        if (hand(who).size > had) table = table.happens(Event.Looted(who))
    }

    suspend fun discard(many: Int, who: Seat = me, isPrice: Boolean = false) {
        if (isPrice || !losesNothing(who)) repeat(minOf(many, hand(who).size)) { discard(checkNotNull(choose(hand(who), by = who, says = "Discard which card?")), who) }
    }

    fun discard(card: Copy, who: Seat = me) {
        table = table.with(who) { copy(hand = hand - card) }.with(Stock.LOOT) { copy(discard = discard + card) }
    }

    /** All of it, and how many cards that was. */
    fun discardHand(who: Seat = me): Int = if (losesNothing(who)) 0 else hand(who).onEach { discard(it, who) }.size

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
        table = table.pushed { Waiting.Hit(it, then ?: Cause(me), who, marked(Marked.DAMAGE, amount), source, by, isCombat = like?.isCombat == true, roll = like?.roll) }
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
    suspend fun roll(by: Seat = me, then: Cause? = cause.next, next: List<Seat> = emptyList()) {
        asksToRoll(by, "Roll the die")
        throwsDie(by, then = then, next = next)
    }

    /** As that, one after the other, each of which counts before the next is thrown. What has counted so far is fixed for each. */
    suspend fun rollEach(who: List<Seat>, then: Cause? = cause.next) {
        if (who.isNotEmpty()) roll(who.first(), then, next = who.drop(1))
    }

    suspend fun asksToRoll(by: Seat, says: String) {
        val throws = Target.OfWord("Roll")
        ask(Question(by, says, listOf(throws), silence = throws))
    }

    suspend fun throwsDie(by: Seat = me, fight: Int? = null, then: Cause? = null, next: List<Seat> = emptyList()) {
        val (value, isPicked) = thrown(by)

        table = table.pushed { Waiting.Roll(it, then?.copy(me = by) ?: Cause(by), value, fight, throws = if (isPicked) 0 else 1, next = next) }
    }

    /** What a throw of [by] comes to, and whether that was picked from several dice. */
    private suspend fun thrown(by: Seat): Pair<Int, Boolean> {
        val several = usesNext(Stat.DICE_TO_PICK)

        return when {
            several != null -> throwsSeveral(several.more, picker = several.cause.me) to true
            monsters.any { it.card.does.doublesDice } -> throwsSeveral(2, picker = toTheLeft(by)) to true
            else -> table.thrown().taken() to false
        }
    }

    /** So [many] dice for all to see, of which [picker] says which one counts. */
    private suspend fun throwsSeveral(many: Int, picker: Seat): Int {
        val dice = List(many) { table.thrown().taken() }
        val picked = ask(Question(picker, "Which one counts?", dice.indices.map(Target::OfNumber), dice = dice, isShownToAll = true)) as Target.OfNumber

        return dice[picked.number]
    }

    /** Throws [roll] again, as two dice for [picker] to pick from if there is one. */
    suspend fun rerollDie(roll: Waiting.Roll, picker: Seat? = null) {
        val (value, isPicked) = if (picker == null) thrown(roll.by) else throwsSeveral(2, picker) to true

        waits(roll.copy(value = value, throws = if (isPicked) 0 else roll.throws + 1, hasBeenSeen = false, hasLanded = false, turned = emptyList(), tale = emptyList(), told = 0))
    }

    fun setDie(roll: Waiting.Roll, to: Int) {
        if (to != roll.value) turns(roll, to, 0)
    }

    /** A 6 stays one with more added to it, which everyone sees too. */
    fun turnDie(roll: Waiting.Roll, by: Int) = turns(roll, (roll.value + by).coerceIn(Die.faces), by)

    private fun turns(roll: Waiting.Roll, to: Int, by: Int) {
        val turned = Turned(cardHere?.card, by, roll.value, to)
        waits(roll.copy(value = to, hasBeenSeen = roll.hasBeenSeen && to == roll.value, turned = roll.turned + turned))
    }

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
    suspend fun cutShort() {
        table.stack.filter { it !is Waiting.Step }.asReversed().forEach(::cancel)
        table.due.forEach { putAwayCurse(it.cause) }
        table = table.copy(due = emptyList()).withoutFight()
        if (table.turn.phase < Phase.END) endsPhase()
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
    suspend fun preventDeathAndEndTurn() {
        val who = (coming as? Waiting.Dying)?.who
        preventDeath()
        if (who == whoeverTurnItIs.target) cutShort()
    }

    // Things

    fun treasure(many: Int = 1, who: Seat = me) {
        table.drawn(Stock.TREASURE, changed(Coming.TREASURE, marked(Marked.TREASURE, many), who.target)).taken().forEach {
            gains(it, who)
            table = table.happens(Event.GainedTreasure(who))
        }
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
    suspend fun destroy(thing: Thing?): Boolean {
        if (thing == null || thing.isEternal || table.thing(thing.number) == null) return false
        if (thing.at is Spot.With && thing.cards.any { it.does.wouldBeDestroyed(this, thing) }) return false

        table = table.happens(Event.Destroyed(thing.number, counters(thing)))
        if (thing in table.bodies) kill(thing.target) else putInDiscard(thing)
        return true
    }

    /** With whatever it kept under it. A bonus soul has no discard to go to, nor does what is in no deck. */
    fun putInDiscard(thing: Thing) {
        table = table.without(thing.number)
        thing.copy.card.takeUnless { it.isOutside }?.stock?.let { stock -> table = table.with(stock) { copy(discard = discard + thing.copy) } }
        table.things.filter { it.at == Spot.Under(thing.number) }.forEach(::putInDiscard)
    }

    fun steal(thing: Thing?) = pass(thing, me)

    fun pass(thing: Thing?, to: Seat) {
        val number = (thing ?: return).number
        table = if (thing.isSoul) table.asSoul(number, to) else table.with(number) { copy(at = Spot.With(to)) }
    }

    /** Destroys it, and whoever had it has the next treasure instead, as the shop does by itself. */
    suspend fun reroll(item: Thing) {
        val of = item.at.seat
        if (destroy(item) && of != null) treasure(who = of)
    }

    fun randomPlayer(of: List<Seat> = players): Seat = table.random { of.random(it) }.taken()

    /** The one of [options] that more players pick than any other, if there is one, each in turn. */
    suspend fun <T : Any> vote(options: List<T>, says: String, who: List<Seat> = table.around(me)): T? {
        val votes = who.mapNotNull { choose(options, by = it, says = says) }.groupingBy { it }.eachCount()

        return votes.filterValues { it == votes.values.max() }.keys.singleOrNull()
    }

    fun swap(one: Thing?, other: Thing) {
        if (one == null) return

        table = table.with(one.number) { copy(at = other.at) }.with(other.number) { copy(at = one.at) }
    }

    fun recharge(thing: Thing?) {
        if (thing == null || thing.number != source && thing.says { it.staysUsed }) return
        table = table.with(thing.number) { copy(isUsed = false) }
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
        if (card !in discard(stock) || !table.canGainSouls(me)) return

        table = table.with(stock) { copy(discard = discard - card) }.placed(card, Spot.Between).let { (soul, left) -> left.gainedSoul(soul.number, me) }
    }

    /** Has [who] win the bonus soul that this is, anew. */
    fun wonBy(who: Seat?) {
        val soul = self?.takeIf { it.at == Spot.Aside } ?: return
        if (who != null && table.canGainSouls(who)) table = table.without(soul.number).placed(soul.copy, Spot.Between).let { (won, left) -> left.gainedSoul(won.number, who) }
    }

    /** Has this be a copy of [thing], [until] then or for good. */
    fun copy(thing: Thing, until: Until? = null) {
        table = table.with((self ?: return).number) { copy(copying = Borrowed(thing.card, until)) }
    }

    /** Turns it over, if it has another side: still the same thing, with all that is on it. */
    fun flip(thing: Thing?) {
        val other = thing?.copy?.card?.otherSide ?: return
        table = table.with(thing.number) { copy(copy = Copy(other)) }.happens(Event.Flipped(thing.number))
    }

    /** Puts so [many] on it, one at a time, or takes them off, those of gold last. */
    fun addCounters(thing: Thing?, many: Int) {
        val number = (thing ?: return).number
        if (many < 0) table = table.with(number) { minOf(counters, -many).let { plain -> copy(counters = counters - plain, gold = (gold + many + plain).coerceAtLeast(0)) } }

        repeat(many) { table = table.with(number) { copy(counters = counters + 1) }.run { happens(Event.Counted(number, counters(thing(number)))) } }
    }

    /** Puts one of gold on it. */
    fun gild(thing: Thing) {
        table = table.with(thing.number) { copy(gold = gold + 1) }.run { happens(Event.Counted(thing.number, counters(thing(thing.number)))) }
    }

    fun levelUp(by: Int = 1, thing: Thing? = self) {
        table = table.with((thing ?: return).number) { copy(levels = levels + by) }
    }

    /** What this says is so [many] of [what], or what Magic Marker made of that. */
    private fun marked(what: Marked, many: Int): Int = many + table.marks(source).filter { it.cause.fixed == listOf(what.ordinal, many) }.sumOf { it.more }

    /** What [amount] of what is [coming] to [who] comes to, by all that changes it. */
    private fun changed(coming: Coming, amount: Int, who: Target): Int = changedBy(table.changes(coming, who), amount)

    /** By each in turn, until nothing is left of it. */
    fun changedBy(changes: List<Changing>, amount: Int): Int = changes.fold(amount) { left, change -> if (left <= 0) left else change(this, left) }.coerceAtLeast(0)

    companion object {
        val DONE = Target.OfWord("Done")
        val NO = Target.OfWord("No")
    }
}

/** What of a card's text Magic Marker may change, as [found] in it. */
enum class Marked(private val found: Regex, val word: (Int) -> String) {
    CENTS(Regex("[Gg]ains? (\\d+)¢"), { "$it¢" }),
    LOOT(Regex("[Ll]oots? (\\d+)"), { "Loot $it" }),
    TREASURE(Regex("[Gg]ains? \\+(\\d+) treasure"), { "+$it treasure" }),
    DAMAGE(Regex("(?:[Dd]eals?|[Tt]akes?) (\\d+) damage"), { "$it damage" }),
    ROLL(Regex("(\\d)(?:-(\\d))?: "), { "A roll of $it" }),
    ;

    companion object {
        /** The rolls that [text] says something of. */
        fun rollsIn(text: String): List<IntRange> = ROLL.found.findAll(text).map { (it.groupValues[1].toInt())..(it.groupValues[2].ifEmpty { it.groupValues[1] }.toInt()) }.toList()
    }

    fun numbersIn(text: String): List<Int> = found.findAll(text).flatMap { it.groupValues.drop(1).filter(String::isNotEmpty).map(String::toInt) }.distinct().sorted().toList()
}

/** One thing that changes what comes to a player, as its [card] says it, if one does. */
class Changing(val card: Card?, private val change: Doing.(Int) -> Int) {
    /** What it is picked by. */
    val option: Any get() = card?.let(::Copy) ?: "Shield"

    operator fun invoke(doing: Doing, amount: Int): Int = doing.change(amount)
}

private fun Doing.by(cause: Cause, change: Change, amount: Int) = Doing(table, cause).let { by -> change.change(by, amount).also { table = by.table } }

/** All that changes what is [coming] to [who], as [event] tells of it. */
fun Table.changes(coming: Coming, who: Target, event: Event? = null): List<Changing> {
    val theirs = inPlay.filter { holder(it).target == who && it.at !is Spot.Slot }
    // What a thing says itself comes before what it has of another
    val printed = (theirs.map { it to it.card } + theirs.flatMap { thing -> thing.gained.map { thing to it.card } }).flatMap { (thing, card) -> card.does.changes.filter { it.of == coming && it.within == null }.map { thing to it } }
        .sortedBy { (_, change) -> change.order }.map { (thing, change) -> Changing(thing.card) { by(Cause(holder(thing), thing.number, event = event), change, it) } }

    return printed + lastingChanges(coming, who)
}

/** What was done before to change what is [coming] to [who], shields last. */
fun Table.lastingChanges(coming: Coming, who: Target): List<Changing> {
    val changes = lasting.filter { it.about == null || it.about == who }.flatMap { lasts ->
        val part = lasts.cause.part
        val said = part?.card?.does?.changes.orEmpty().filter { it.of == coming && it.within == part?.number }

        said.map { change ->
            Changing(checkNotNull(part).card) { amount ->
                by(Cause(lasts.cause.me, lasts.cause.source), change, amount).also { if (lasts.isOnce) table = table.copy(lasting = table.lasting - lasts) }
            }
        }
    }

    return changes + if (coming == Coming.DAMAGE) lasting.shields(who) else emptyList()
}
