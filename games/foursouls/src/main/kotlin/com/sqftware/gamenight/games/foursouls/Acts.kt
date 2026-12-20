package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** One thing that happens from beginning to end, with all it asks on the way. */
sealed interface Act {
    val cause: Cause

    /** Puts what has gone off for [seat] on the stack, or what has for the game, which whoever's turn it is orders. */
    data class Places(val seat: Seat, val areTheGames: Boolean) : Act {
        override val cause get() = Cause(seat)
    }

    /** The top of the stack, already off it, happens. */
    data class Happens(val waiting: Waiting) : Act {
        override val cause get() = waiting.cause
    }

    data class Plays(val seat: Seat, val card: Copy) : Act {
        override val cause get() = Cause(seat)
    }

    data class Uses(val seat: Seat, val thing: Int) : Act {
        override val cause get() = Cause(seat, thing)
    }

    /** What a turn does by itself, for whoever's it is. */
    data class Turns(val seat: Seat, val step: TurnStep) : Act {
        override val cause get() = Cause(seat)
    }
}

enum class TurnStep { STARTING_ITEM, LOOT, HAND }

internal suspend fun Doing.happens(act: Act) = when (act) {
    is Act.Places -> places(act.areTheGames)
    is Act.Happens -> happens(act.waiting)
    is Act.Plays -> plays(act.card)
    is Act.Uses -> uses(checkNotNull(self))

    is Act.Turns -> when (act.step) {
        TurnStep.STARTING_ITEM -> picksStartingItem()
        TurnStep.LOOT -> lootStep()
        TurnStep.HAND -> handStep()
    }
}

/** The one picked first is to happen first, so it goes on top. */
private suspend fun Doing.places(areTheGames: Boolean) {
    val (mine, others) = table.due.partition { it.isTheGames == areTheGames && (areTheGames || it.cause.me == me) }
    table = table.copy(due = others)

    val left = mine.toMutableList()
    val order = mutableListOf<Due>()
    while (left.distinctBy { it.cause.part }.size > 1) {
        val names = left.map { checkNotNull(it.cause.part).card.name }.distinct()
        val name = choose(names, says = "Which happens first?", isQuick = true)
        order += left.first { it.cause.part?.card?.name == name }.also(left::remove)
    }

    (order + left).asReversed().forEach { puts(it.cause) }
}

/** Puts one that has gone off on the stack, aimed, unless its player would rather not or it has nothing to be aimed at. */
private suspend fun Doing.puts(due: Cause) {
    val ability = checkNotNull(due.part).ability
    val scope = Scope(table, due)
    val by = ability.by(scope)
    val targets = ability.aim?.let(scope::targets)
    if (targets?.isEmpty() == true) return

    val aim = when {
        ability.may != null -> {
            val yes = targets ?: listOf(Target.OfWord(ability.may.replaceFirstChar(Char::uppercase)))
            val answer = ask(Question(by, "${due.part.card.name}: you may ${ability.may}", yes + Doing.NO, silence = Doing.NO.takeIf { by != table.active }))

            if (answer == Doing.NO) return
            answer.takeIf { targets != null }
        }

        targets != null -> ask(Question(by, "${due.part.card.name}: ${ability.aim.asks.replaceFirstChar(Char::lowercase)}", targets))
        else -> null
    }

    table = table.pushed { Waiting.WentOff(it, due.copy(me = by, aim = aim)) }
}

private suspend fun Doing.plays(card: Copy) {
    val ability = picked(card.card, table.playable(me, card.card))
    val aim = ability?.let { aimed(card.card, it) }

    table = table.with(me) { copy(hand = hand - card) }
    table = if (table.lootPlaysLeft(me) > 0) table.with(me) { copy(played = played + 1) } else table.with(character(me).number) { copy(isUsed = true) }

    val (thing, placed) = table.placed(card, Spot.Between)
    val cause = Cause(me, thing.number, ability?.let { Part(card.card, it.number) }, aim, fixed(ability, aim, thing.number))
    table = placed.pushed { Waiting.Loot(it, thing.number, cause) }.let { it.happens(Event.PlayedLoot(me, it.stack.last().number)) }
}

private suspend fun Doing.uses(thing: Thing) {
    val ability = checkNotNull(picked(thing.card, table.usable(me, thing)))
    val aim = aimed(thing.card, ability)

    if (ability.how == How.TAPPED) table = table.with(thing.number) { copy(isUsed = true) }
    ability.price?.let { price -> price.pay(this) }

    table = table.pushed { Waiting.Use(it, Cause(me, thing.number, Part(thing.card, ability.number), aim, fixed(ability, aim, thing.number))) }.happens(Event.Used(me, thing.number))
}

/** The one of the [abilities] of a [card] its player picks, by its word, or null where it only becomes an item. */
private suspend fun Doing.picked(card: Card, abilities: List<Ability>): Ability? {
    if (abilities.size < 2) return abilities.firstOrNull()
    val word = ask(Question(me, "${card.name}: which one?", abilities.map { Target.OfWord(checkNotNull(it.word) { "${card.id} has uses without a word" }) }, canGoBack = true))

    return abilities.first { Target.OfWord(checkNotNull(it.word)) == word }
}

private suspend fun Doing.aimed(card: Card, ability: Ability): Target? =
    ability.aim?.let { ask(Question(me, "${card.name}: ${it.asks.replaceFirstChar(Char::lowercase)}", targets(it), canGoBack = true)) }

private fun Doing.fixed(ability: Ability?, aim: Target?, source: Int): List<Int> {
    val fixes = ability?.fixes ?: return emptyList()

    return Scope(table, Cause(me, source)).run { fixes(checkNotNull(read(checkNotNull(ability.aim), aim))) }
}

private suspend fun Doing.happens(waiting: Waiting) = when (waiting) {
    is Waiting.Loot -> resolves(waiting)
    is Waiting.Use -> follows()
    is Waiting.WentOff -> follows().also { putAwayCurse() }
    is Waiting.Roll -> counts(waiting)
    is Waiting.Hit -> hits(waiting)
    is Waiting.Dying -> dies(waiting)
    is Waiting.Step -> goesOn(waiting)

    is Waiting.Declared -> when (waiting.what) {
        Declaration.ATTACK -> attacks()
        Declaration.BUY -> buys()
        Declaration.END -> ends()
    }
}

/** Does what its [cause] says, unless what that was aimed at is gone. */
private suspend fun Doing.follows(with: Int? = null) {
    val ability = cause.part?.ability ?: return
    val aimed = ability.aim?.let { read(it, cause.aim) ?: return }

    ability.effect(this, aimed ?: with ?: Unit)
}

/** A curse that never found anyone goes to the discard. */
private fun Doing.putAwayCurse() {
    self?.takeIf { it.at == Spot.Between && it.card.isCurse }?.let(::putInDiscard)
}

private suspend fun Doing.resolves(loot: Waiting.Loot) {
    follows()

    val card = self?.takeIf { it.at == Spot.Between } ?: return
    if (card.card.isTrinket) gains(card, me) else putInDiscard(card)
}

private suspend fun Doing.counts(roll: Waiting.Roll) {
    val more = table.sum(Stat.ROLL, roll.by.target) + if (roll.fight == null) 0 else table.sum(Stat.ATTACK_ROLL, roll.by.target)
    val number = (roll.value + more).coerceIn(1, 6)

    if (roll.fight != null) {
        strikes(roll.fight, number)
        table = table.copy(turn = table.turn.copy(attackRolls = table.turn.attackRolls + 1))
    }
    table = table.happens(Event.Rolled(roll.by, number, roll.fight))
    if (roll.fight == null) follows(number)
}

/** The damage comes, but for what is prevented of it. In whichever order comes out best, whoever takes it chooses where that differs. */
private suspend fun Doing.hits(hit: Waiting.Hit) {
    if (!table.isThere(hit.who)) return
    val amount = changedBy(ordered(table.changes(Coming.DAMAGE, hit.who), hit), hit.amount)
    if (amount == 0) return

    val hurt = Event.Hurt(hit.who, amount, hit.by, hit.from, hit.isCombat, hit.roll)
    table = table.hurt(hit.who, amount, hurt).happens(hurt)
    if (hit.then != null) follows(amount)
}

private suspend fun Doing.ordered(changes: List<Changing>, hit: Waiting.Hit): List<Changing> {
    val left = changes.toMutableList()
    val order = mutableListOf<Changing>()
    val whose = (hit.who as? Target.OfPlayer)?.seat ?: table.active

    // Tried on a table of their own, since some use themselves up
    fun comesTo(order: List<Changing>) = Doing(table, cause).run { changedBy(order, hit.amount) to table }
    while (left.size > 1 && left.permuted().map { comesTo(order + it) }.distinct().size > 1) {
        val name = choose(left.map { it.name }.distinct(), by = whose, says = "What changes the damage first?", isQuick = true)
        order += left.first { it.name == name }.also(left::remove)
    }

    return order + left
}

/** In every order there is, or as they lie where those are too many to try. */
private fun <T> List<T>.permuted(): List<List<T>> = when {
    size < 2 || size > 4 -> listOf(this)
    else -> flatMapIndexed { at, first -> filterIndexed { index, _ -> index != at }.permuted().map { listOf(first) + it } }
}

private fun Doing.dies(dying: Waiting.Dying) {
    if (!table.isThere(dying.who)) return
    val died = table.happens(Event.Died(dying.who, dying.killer, dying.roll))

    when (val who = dying.who) {
        is Target.OfPlayer -> {
            table = died.with(who.seat) { copy(isDead = true) }.next(dying, Rest.PENALTY, Rest.AFTER_PENALTY)
            if (who.seat == table.active) table = table.withoutFight().run { copy(stack = stack.filter { it !is Waiting.Declared }) }
        }

        is Target.OfThing -> {
            val slot = checkNotNull(table.thing(who.number)).at
            table = died.with(who.number) { copy(at = Spot.Between) }.next(dying, Rest.REWARDS, Rest.AFTER_REWARDS, Rest.REMAINS, slot = slot)
            if (table.turn.fight?.monster == who.number) table = table.withoutFight()
        }

        else -> error("$who can't die")
    }
}

/** The [steps] of a death on the stack, the first to come first, below whatever it sets off. */
private fun Table.next(dying: Waiting.Dying, vararg steps: Rest, slot: Spot? = null): Table =
    steps.reversed().fold(this) { table, step -> table.pushed { Waiting.Step(it, dying.by, step, dying.who, slot, dying.roll) } }

private suspend fun Doing.goesOn(step: Waiting.Step) {
    when (step.what) {
        Rest.REWARDS -> paysRewards(checkNotNull(table.thing((step.who as Target.OfThing).number)), step.roll)
        Rest.PENALTY -> paysForDying()
        Rest.AFTER_REWARDS, Rest.AFTER_PENALTY -> table = table.happens(Event.Paid(step.who))

        Rest.REMAINS -> {
            val monster = table.thing((step.who as Target.OfThing).number) ?: return
            if (monster.card.souls == 0) return putInDiscard(monster)

            table = table.without(monster.number).placed(monster.copy, Spot.SoulOf(table.active)).second
        }
    }
}

/** A reward that is rolled comes once its die has counted. */
private suspend fun Doing.paysRewards(monster: Thing, roll: Int?) {
    val times = if (roll != null && roll == monster.card.does.doublesRewardsOn) 2 else 1
    monster.card.rewards.filter { it.many != null }.forEach { pays(it.of, checkNotNull(it.many) * times) }

    monster.card.does.paysRolled?.let { roll(then = Cause(me, monster.number, Part(monster.card, it), fixed = listOf(times))) }
}

fun Doing.pays(prize: Prize, many: Int) = when (prize) {
    Prize.CENTS -> gain(many)
    Prize.LOOT -> loot(many)
    Prize.TREASURE -> treasure(many)
}

private suspend fun Doing.paysForDying() {
    val taker = table.around(me).drop(1).firstOrNull { seat -> table.items(seat).any { it.card.does.takesPenalties } }

    table.things(me).filter { it.card.isCurse }.forEach(::putInDiscard)
    destroy(choose(items(me).filter { !it.isEternal }, by = taker ?: me, says = "You died: destroy which item?"))

    if (taker == null) {
        discard(1)
        lose(1)
    } else {
        choose(hand(me), says = "You died: lose which card?")?.let { giveLoot(it, me, taker) }
        minOf(cents(me), 1).let { lost -> lose(lost).also { gain(lost, taker) } }
    }

    table.things(me).filter { it.isTapped }.forEach { thing -> table = table.with(thing.number) { copy(isUsed = true) } }
}

/** Whether it can still be hurt or killed. */
private fun Table.isThere(who: Target): Boolean = when (who) {
    is Target.OfPlayer -> !this[who.seat].isDead
    is Target.OfThing -> monsters.any { it.number == who.number }
    else -> false
}

/** With [amount] less health, by a [hit] of none where that is no damage. */
fun Table.hurt(who: Target, amount: Int, hit: Event.Hurt): Table = mostHealth(who).let { most ->
    when (who) {
        is Target.OfPlayer -> with(who.seat) { copy(hurt = minOf(most, hurt + amount), timesHurt = timesHurt + hit.amount.coerceAtMost(1), lastHit = hit) }
        is Target.OfThing -> with(who.number) { copy(hurt = minOf(most, hurt + amount), timesHurt = timesHurt + hit.amount.coerceAtMost(1), lastHit = hit) }
        else -> this
    }
}

/** With at least 1 health, as whoever's death was called off has. */
fun Table.revived(who: Target): Table = (mostHealth(who) - 1).coerceAtLeast(0).let { most ->
    when (who) {
        is Target.OfPlayer -> with(who.seat) { copy(hurt = minOf(most, hurt)) }
        is Target.OfThing -> with(who.number) { copy(hurt = minOf(most, hurt)) }
        else -> this
    }
}

/** What the [shields][Shield] of [who] do to damage, each of which is used up by it. */
fun List<Lasting>.shields(who: Target): List<Changing> = filter { it.about == who && it.shield != null }.map { lasting ->
    val shield = checkNotNull(lasting.shield)

    Changing(lasting.cause.part?.card?.name ?: "Shield") { amount ->
        val stops = when {
            shield.points > 0 -> minOf(shield.points, amount)
            shield.allBut != null -> (amount - shield.allBut).coerceAtLeast(0)
            else -> minOf(shield.ofOneHit, amount)
        }
        val left = lasting.copy(shield = shield.copy(points = shield.points - stops)).takeIf { shield.points > stops }
        table = table.copy(lasting = table.lasting.flatMap { if (it == lasting) listOfNotNull(left) else listOf(it) })
        if (stops > 0 && lasting.cause.part?.ability?.how == How.THEN) table = table.copy(due = table.due + Due(lasting.cause, isTheGames = false))

        amount - stops
    }
}

/** Whether shields alone stop all of [hit], so that nothing has anything to say to it. */
fun Table.isShieldedFrom(hit: Waiting.Hit): Boolean = Doing(this, Cause(hit.by)).changedBy(lasting.shields(hit.who), hit.amount) == 0
