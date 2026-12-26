package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.named
import kotlinx.serialization.Serializable

/** One thing that happens from beginning to end, with all it asks on the way. */
@Serializable
sealed interface Act {
    val cause: Cause

    /** Puts what has gone off for [seat] on the stack, or what has for the game, which whoever's turn it is orders. */
    @Serializable
    data class Places(val seat: Seat, val areTheGames: Boolean) : Act {
        override val cause get() = Cause(seat)
    }

    /** The top of the stack, already off it, happens. */
    @Serializable
    data class Happens(val waiting: Waiting) : Act {
        override val cause get() = waiting.cause
    }

    @Serializable
    data class Plays(val seat: Seat, val card: Copy) : Act {
        override val cause get() = Cause(seat, copy = card)
    }

    @Serializable
    data class Uses(val seat: Seat, val thing: Int) : Act {
        override val cause get() = Cause(seat, thing)
    }

    /** The first turn begins, once [seat] has picked an item to start with if they are Eden. */
    @Serializable
    data class Starts(val seat: Seat) : Act {
        override val cause get() = Cause(seat)
    }

    @Serializable
    data class RollsAttack(val seat: Seat) : Act {
        override val cause get() = Cause(seat)
    }

    /** The end of the turn begins, as it does at once for whoever died in theirs. */
    @Serializable
    data class EndsPhase(val seat: Seat) : Act {
        override val cause get() = Cause(seat)
    }

    /** Their hand is cut to size, and they may leave the room where a monster died. */
    @Serializable
    data class LeavesRoom(val seat: Seat) : Act {
        override val cause get() = Cause(seat)
    }

    @Serializable
    data class EndsTurn(val seat: Seat) : Act {
        override val cause get() = Cause(seat)
    }
}

internal suspend fun Doing.happens(act: Act) = when (act) {
    is Act.Places -> places(act.areTheGames)
    is Act.Happens -> happens(act.waiting)
    is Act.Plays -> plays(act.card)
    is Act.Uses -> uses(checkNotNull(self))
    is Act.Starts -> starts()
    is Act.RollsAttack -> rollsAttack()
    is Act.EndsPhase -> endsPhase()
    is Act.LeavesRoom -> leavesRoom()
    is Act.EndsTurn -> endsTurn()
}

/** Whoever attacks said so. Anyone who only helps is asked to. */
private suspend fun Doing.rollsAttack() {
    val fight = checkNotNull(table.turn.fight)
    if (me in fight.toRoll) {
        asksToRoll(me, "Roll to attack")
        table = table.run { copy(turn = turn.copy(fight = fight.copy(toRoll = fight.toRoll - me))) }
    }

    throwsDie(fight = fight.foe)
}

/** The one picked first is to happen first, so it goes on top. */
private suspend fun Doing.places(areTheGames: Boolean) {
    val (mine, others) = table.due.partition { it.isTheGames == areTheGames && (areTheGames || it.cause.me == me) }
    table = table.copy(due = others)

    val left = mine.toMutableList()
    val order = mutableListOf<Due>()
    while (left.distinctBy { it.cause.part }.size > 1) {
        val cards = left.mapNotNull { Scope(table, it.cause).cardHere }.distinctBy { it.card }
        val first = choose(cards, says = "Which happens first?", isQuick = true)
        order += left.first { it.cause.part?.card == first?.card }.also(left::remove)
    }

    (order + left).asReversed().forEach { puts(it.cause) }
}

/** Puts one that has gone off on the stack, aimed, unless its player would rather not or it has nothing to be aimed at. */
private suspend fun Doing.puts(due: Cause) {
    val part = checkNotNull(due.part)
    val scope = Scope(table, due)
    val by = part.ability.by(scope)
    val aim = part.ability.aim
    val offered = part.ability.may?.replace("#", due.fixed.joinToString())
    val may = offered?.let { "${part.card.name}: you may $it" }
    if (aim != null && scope.targets(aim).isEmpty() || (table.rounds[due.source to part] ?: 0) >= Table.ROUNDS) return

    val answer = when {
        aim != null && may != null -> asksAim(part, aim, by, "$may. ", or = Doing.NO, from = scope)
        aim != null -> asksAim(part, aim, by, from = scope)
        may != null -> ask(Question(by, may, listOf(Target.OfWord(offered.replaceFirstChar(Char::uppercase)), Doing.NO), silence = Doing.NO, about = scope.cardHere))
        else -> null
    }

    if (answer != Doing.NO) table = table.pushed { Waiting.WentOff(it, due.copy(me = by, aim = if (aim == null) due.aim else answer)) }
}

/** Plays [card] from their hand, at the cost of a loot play unless they [must], as something that already happens has them do. */
internal suspend fun Doing.plays(card: Copy, must: Boolean = false) {
    val part = picked(card.card, table.playable(me, card.card), canGoBack = !must)
    val aim = part?.let { aimed(it, canGoBack = !must) }
    part?.ability?.price?.let { price -> price.pay(this) }

    table = table.with(me) { copy(hand = hand - card) }
    table = table.with(me) { copy(hasPlayed = true) }
    if (!must) table = if (table.lootPlaysLeft(me) > 0) table.with(me) { copy(played = played + 1) } else table.with(me.target) { copy(isUsed = true) }.with(me) { copy(hasUsed = true) }

    val (thing, placed) = table.placed(card, Spot.Between)
    val cause = Cause(me, thing.number, part, aim, listOfNotNull(paid) + fixed(part?.ability, aim, thing.number), copy = card)
    table = placed.pushed { Waiting.Loot(it, cause) }.let { it.happens(Event.PlayedLoot(me, it.stack.last().number)) }
}

private suspend fun Doing.uses(thing: Thing) {
    val part = checkNotNull(picked(thing.card, table.usable(me, thing)))
    val aim = aimed(part)
    val isItem = thing in items(me)

    if (part.ability.how == How.TAPPED) deactivate(thing)
    part.ability.price?.let { price -> price.pay(this) }

    table = table.with(me) { copy(hasUsed = true) }.pushed { Waiting.Use(it, Cause(me, thing.number, part, aim, listOfNotNull(paid) + fixed(part.ability, aim, thing.number), copy = thing.copy)) }
    if (isItem) table = table.happens(Event.Used(me, thing.number))
}

/** The one of [parts] that the player of [card] picks, by its word, after the name of its card where that is another, or null where it only becomes an item. */
private suspend fun Doing.picked(card: Card, parts: List<Part>, canGoBack: Boolean = true): Part? {
    if (parts.size < 2) return parts.firstOrNull()
    val words = parts.associateBy { part -> Target.OfWord(listOfNotNull(part.card.name.takeIf { part.card != card }, part.ability.word).joinToString(": ")) }

    return words.getValue(ask(Question(me, "${card.name}: which one?", words.keys.toList(), canGoBack = canGoBack)) as Target.OfWord)
}

private suspend fun Doing.aimed(part: Part, canGoBack: Boolean = true): Target? = part.ability.aim?.let { asksAim(part, it, me, canGoBack = canGoBack) }

/** As for a copy, which can't be put back, or null where there is nothing to aim it at. */
internal suspend fun Doing.aimsAnew(part: Part, aim: Aim<*>): Target? = if (targets(aim).isEmpty()) null else asksAim(part, aim, me, "${part.card.name} again: ")

/** One of the targets of [aim] as seen [from] what is aimed, or that [or] none, and where those are two each, one after the other. */
private suspend fun Doing.asksAim(
    part: Part, aim: Aim<*>, by: Seat, before: String = "${part.card.name}: ", canGoBack: Boolean = false, or: Target? = null, from: Scope = this,
): Target {
    val about = Scope(table, from.cause.copy(part = part)).cardHere
    val targets = from.targets(aim)
    val says = before + aim.asks.replaceFirstChar(Char::lowercase)
    val pairs = targets.filterIsInstance<Target.OfBoth>()
    val first = ask(Question(by, says, (if (pairs.isEmpty()) targets else pairs.map { it.one }.distinct()) + listOfNotNull(or), silence = or, canGoBack = canGoBack, about = about))
    if (pairs.isEmpty() || first == or) return first

    return Target.OfBoth(first, ask(Question(by, "And the other?", pairs.filter { it.one == first }.map { it.other }, canGoBack = canGoBack, about = about)))
}

internal fun Doing.fixed(ability: Ability?, aim: Target?, source: Int?): List<Int> {
    val fixes = ability?.fixes ?: return emptyList()

    return Scope(table, Cause(me, source)).run { fixes(ability.aim?.let { checkNotNull(read(it, aim)) } ?: Unit) }
}

private suspend fun Doing.happens(waiting: Waiting) = when (waiting) {
    is Waiting.Loot -> resolves(waiting)
    is Waiting.Use -> follows()
    is Waiting.WentOff -> wentOff()
    is Waiting.Roll -> counts(waiting)
    is Waiting.Hit -> hits(waiting)
    is Waiting.Dying -> dies(waiting)
    is Waiting.Step -> goesOn(waiting)

    is Waiting.Declared -> when (waiting.what) {
        Declaration.ATTACK -> attacks()
        Declaration.BUY -> buys()
        Declaration.END -> endsPhase()
    }
}

private suspend fun Doing.wentOff() {
    table = table.run { copy(rounds = rounds + (cause.source to cause.part).let { it to (rounds[it] ?: 0) + 1 }) }

    follows()
    putAwayCurse(cause)
}

/** Does what its [cause] says, unless what that was aimed at is gone, or what was to happen has changed since. */
private suspend fun Doing.follows(with: Int? = null) {
    val ability = cause.part?.ability ?: return
    if (event is Event.AboutTo && ability.moment?.isNow?.invoke(this) == false) return
    val aimed = ability.aim?.let { read(it, cause.aim) ?: return }

    ability.effect(this, aimed ?: with ?: Unit)
}

private suspend fun Doing.resolves(loot: Waiting.Loot) {
    follows()

    val card = self?.takeIf { it.at == Spot.Between } ?: return
    if (card.card.isTrinket) gains(card, me) else putInDiscard(card)
}

/** The highest of the low rolls. */
private const val MIDDLING = 3

/** What [roll] comes to, by all that adds to it. */
internal fun Table.countedAs(roll: Waiting.Roll): Int = taleOf(roll).lastOrNull()?.to ?: roll.value

/**
 * All that has made [roll] another number since it was thrown, and does as it counts: what adds to it, then whatever else changes it. What adds does so all at once,
 * so of a high roll what takes off is told first, and last of a low one, for as little as can be to be cut short on the way.
 */
internal fun Table.taleOf(roll: Waiting.Roll): List<Turned> {
    val added = adding(Stat.ROLL, roll.by.target) + if (roll.fight == null) emptyList() else adding(Stat.ATTACK_ROLL, roll.by.target)
    val steps = added.sortedBy { (_, many) -> many < 0 == roll.value <= MIDDLING }.fold(emptyList<Turned>()) { tale, (card, many) -> tale + Turned(card, many, 0, 0).after(tale.lastOrNull()?.to ?: roll.value) }
    val sum = steps.dropLast(1) + listOfNotNull(steps.lastOrNull()?.copy(to = (roll.value + added.sumOf { it.second }).coerceIn(Die.faces)))
    val doing = Doing(this, roll.cause)

    return changes(Coming.ROLL, roll.by.target).fold(roll.turned + sum) { tale, change ->
        val number = tale.lastOrNull()?.to ?: roll.value
        val now = doing.changedBy(listOf(change), number)

        if (now == number) tale else tale + Turned(change.card, 0, number, now)
    }
}

private suspend fun Doing.counts(roll: Waiting.Roll) {
    val number = table.countedAs(roll)
    val rolled = Event.Rolled(roll.by, number, roll.fight)

    if (roll.fight != null) {
        fightsOn(roll.fight, number)
        usesUp(Stat.ATTACK_ROLL)
        table = table.withHelpersToRoll(after = roll)
    }
    table = table.run { copy(turn = turn.copy(rolls = turn.rolls + rolled)) }.happens(rolled)
    asMarked(number)?.let { follows(it) }
    rollEach(roll.next, then = cause.copy(fixed = cause.fixed + number))
}

/** The roll that its card says something of for a roll of [number], which is another where Magic Marker changed that, or null where it now says nothing. */
private fun Doing.asMarked(number: Int): Int? {
    val changed = table.marks(source).filter { it.cause.fixed.first() == Marked.ROLL.ordinal }.associate { it.cause.fixed.last().let { was -> was to was + it.more } }
    if (changed.isEmpty()) return number

    val rows = Marked.rollsIn(checkNotNull(cause.part).card.text).associateWith { row -> (changed[row.first] ?: row.first)..(changed[row.last] ?: row.last) }
    val row = rows.filterValues { number in it }.keys.let { fitting -> fitting.firstOrNull { it != rows[it] } ?: fitting.firstOrNull() }

    return if (row != null) number.coerceIn(row) else number.takeIf { rows.keys.none { number in it } }
}

/** The damage comes, to the dead too, but for what is prevented of it. In whichever order comes out best, whoever takes it chooses where that differs. */
private suspend fun Doing.hits(hit: Waiting.Hit) {
    if (hit.who is Target.OfThing && !table.isThere(hit.who)) return
    val amount = changedBy(ordered(table.changes(Coming.DAMAGE, hit.who, hit.asEvent), hit), hit.amount)
    if (amount == 0) return

    val hurt = hit.asEvent.copy(amount = amount)
    table = table.hurt(hit.who, amount, hurt).happens(hurt)
    follows(amount)
}

private suspend fun Doing.ordered(changes: List<Changing>, hit: Waiting.Hit): List<Changing> {
    val left = changes.toMutableList()
    val order = mutableListOf<Changing>()
    val whose = (hit.who as? Target.OfPlayer)?.seat ?: table.active

    // Tried on a table of their own, since some use themselves up
    fun comesTo(order: List<Changing>) = Doing(table, cause).run { changedBy(order, hit.amount) to table }
    while (left.size > 1) {
        val ways = left.permuted().map { it.first().option to comesTo(order + it) }
        if (ways.distinctBy { (_, end) -> end }.size == 1) break

        // Whoever says nothing is hurt the least, and keeps the most
        val best = ways.sortedWith(compareBy({ (_, end) -> end.first }, { (_, end) -> -end.second.lasting.size }))
        val option = choose(best.map { (first) -> first }.distinct(), by = whose, says = "What changes the damage first?", isQuick = true)
        order += left.first { it.option == option }.also(left::remove)
    }

    return order + left
}

/** In every order there is, or as they lie where those are too many to try. */
private fun <T> List<T>.permuted(): List<List<T>> = when {
    size < 2 || size > 4 -> listOf(this)
    else -> flatMapIndexed { at, first -> filterIndexed { index, _ -> index != at }.permuted().map { listOf(first) + it } }
}

private val Waiting.Hit.asEvent get() = Event.Hurt(who, amount, doer, from, isCombat, roll)

private suspend fun Doing.dies(dying: Waiting.Dying) {
    if (!table.isThere(dying.who)) return
    val died = table.happens(Event.Died(dying.who, dying.killer, dying.roll))

    when (val who = dying.who) {
        is Target.OfPlayer -> {
            table = died.with(who.seat) { copy(isDead = true) }.next(dying, Rest.PENALTY, Rest.PAID)
            if (who.seat == table.active) table = table.withoutFight().run { copy(stack = stack.filter { it !is Waiting.Declared }) }
        }

        is Target.OfThing -> {
            val body = checkNotNull(table.thing(who.number))
            // What can't be destroyed stays, as good as new
            val stays = table.isEternal(body)
            val left = died.with(who.number) { if (stays) copy(hurt = 0) else copy(at = Spot.Between) }
            val paid = body.card.does.paysTo(this, dying.killer)
            val sharers = table.turn.fight?.takeIf { it.foe == who.number }?.sharers.orEmpty()

            table = left.next(dying, Rest.PAID, Rest.REMAINS, to = paid.first(), monster = body)
            for (seat in (paid + sharers).distinct().asReversed()) table = table.next(dying, Rest.REWARDS, to = seat, monster = body)
            if (table.turn.foe == who.number) table = table.withoutFight()
            if (body.card.kind == Kind.MONSTER) table = table.run { copy(turn = turn.copy(hasMonsterDied = true)) }
            if (table.wipesShop && body.card.isBoss) table.shop.forEach(::putInDiscard)
        }

        else -> error("$who can't die")
    }
}

/** The [steps] of a death on the stack, the first to come first, below whatever it sets off. */
private fun Table.next(dying: Waiting.Dying, vararg steps: Rest, to: Seat = dying.by, monster: Thing? = null): Table =
    steps.reversed().fold(this) { table, step -> table.pushed { Waiting.Step(it, Cause(to, copy = monster?.copy), step, dying.who, monster?.card, monster?.at, dying.roll) } }

private suspend fun Doing.goesOn(step: Waiting.Step) {
    when (step.what) {
        Rest.REWARDS -> paysRewards(checkNotNull(step.monster), (step.who as Target.OfThing).number, step.roll)
        Rest.PENALTY -> paysForDying()
        Rest.PAID -> table = table.happens(Event.Paid(step.who))

        Rest.REMAINS -> {
            val monster = table.thing((step.who as Target.OfThing).number) ?: return
            if (monster.at != Spot.Between) return
            if (monster.card.souls == 0) return putInDiscard(monster)

            val goesTo = if (monster.card.does.givesSoulAway && me == table.active) choosePlayer(others, says = "Who gains this soul?") else me
            if (goesTo == null || !table.canGainSouls(goesTo)) return putInDiscard(monster)
            table = table.without(monster.number).placed(monster.copy, Spot.Between).let { (soul, left) -> left.gainedSoul(soul.number, goesTo).happens(Event.Arrived(soul.number)) }
        }
    }
}

/** How many times over all rewards are paid. */
internal val Table.rewardTimes: Int get() = 1 shl sum(Stat.REWARDS, active.target)

/** What a [monster] pays, wherever it has gone since. A reward that is rolled comes once its die has counted. */
private suspend fun Doing.paysRewards(monster: Card, number: Int, roll: Int?) {
    val times = table.rewardTimes * if (roll != null && roll == monster.does.doublesRewardsOn) 2 else 1
    monster.rewards.filter { it.many != null }.forEach { pays(it.of, checkNotNull(it.many) * times) }

    monster.does.paysRolled?.let { roll(then = Cause(me, number, Part(monster, it), fixed = listOf(times))) }
}

fun Doing.pays(prize: Prize, many: Int) = when (prize) {
    Prize.CENTS -> gain(many)
    Prize.LOOT -> loot(many)
    Prize.TREASURE -> treasure(many)
}

private suspend fun Doing.paysForDying() {
    val taker = table.nextWith(me, Does::takesPenalties)

    table.things(me).filter { it.card.isCurse }.forEach { curse -> destroy(curse) }
    val isGiven = !isMyTurn && table.sum(Stat.GIVES_ITEM, me.target) > 0
    val item = choose(items(me).nonEternal, by = taker ?: me, says = if (isGiven) "You died: give ${whoeverTurnItIs.named} which item?" else "You died: destroy which item?")
    if (isGiven) pass(item, to = whoeverTurnItIs) else destroy(item)

    when {
        items(me).anySays { it.losesNothingDying } -> Unit

        taker == null -> {
            discard(1)
            lose(1)
        }

        else -> {
            val had = cents(me)
            if (!losesNothing(me)) choose(hand(me), says = "You died: lose which card?")?.let { giveLoot(it, me, taker) }
            lose(1)
            gain(had - cents(me), taker)
        }
    }

    deactivateAll()
}

/** Whether it can still be hurt or killed. */
private fun Table.isThere(who: Target): Boolean = when (who) {
    is Target.OfPlayer -> !this[who.seat].isDead
    is Target.OfThing -> bodies.any { it.number == who.number }
    else -> false
}

/** With [amount] less health, by a [hit] of none where that is no damage. */
fun Table.hurt(who: Target, amount: Int, hit: Event.Hurt): Table {
    val most = mostHealth(who)

    return with(who) { copy(hurt = minOf(most, hurt + amount), timesHurt = timesHurt + hit.amount.coerceAtMost(1), lastHit = hit) }
}

/** With at least 1 health, as whoever's death was called off has, unless they are gone. */
fun Table.revived(who: Target): Table {
    if (body(who) == null) return this
    val most = (mostHealth(who) - 1).coerceAtLeast(0)

    return with(who) { copy(hurt = minOf(most, hurt)) }
}

/** What the shields of [who] do to damage, each of which is used up by it. */
fun List<Lasting>.shields(who: Target): List<Changing> = filter { it.about == who && it.what == Stat.SHIELD }.map { shield ->
    Changing(shield.cause.part?.card) { amount ->
        table = table.copy(lasting = table.lasting - shield, due = table.due + listOfNotNull(shield.cause.next).map { Due(it, isTheGames = false) })

        amount - shield.more
    }
}

/** Whether what was done before stops all of [hit], so that nothing has anything to say to it. */
fun Table.isShieldedFrom(hit: Waiting.Hit): Boolean = Doing(this, Cause(hit.by)).changedBy(lastingChanges(Coming.DAMAGE, hit.who), hit.amount) == 0
