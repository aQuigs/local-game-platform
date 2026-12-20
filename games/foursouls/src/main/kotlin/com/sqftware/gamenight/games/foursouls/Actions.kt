package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** What a player may do. */
sealed interface Action {
    /** Picks one of the characters they were offered. */
    data class Picks(val character: Card) : Action

    /** Throws the die for who goes first. */
    data object RollsToStart : Action
    data object RollsAttack : Action

    data class Plays(val card: Copy) : Action
    data class Uses(val thing: Int) : Action
    data class Declares(val what: Declaration) : Action

    data class Answers(val with: Target) : Action

    /** Puts back a card they have yet to aim. */
    data object PutsBack : Action

    /** Has nothing to say to the top of the stack, or will want longer for it, or that no more. */
    data object SaysOkay : Action
    data object Waits : Action
    data object GoesOn : Action

    data class LetsGo(val isOn: Boolean) : Action
    data class Gives(val to: Seat, val cents: Int) : Action
}

// What may be played and used

/** The loot cards [seat] may play before it takes turning their character sideways. */
fun Table.lootPlaysLeft(seat: Seat): Int = (if (seat == active && turn.phase in Phase.ACTION..Phase.END) 1 else 0) + sum(Stat.LOOT_PLAYS, seat.target) - this[seat].played

/** Whether someone else's card keeps [seat] from doing anything on their turn. */
private fun Table.isSilenced(seat: Seat): Boolean = seat != active && items(active).any { it.card.does.silencesOthers }

fun Table.mayPlayLoot(seat: Seat): Boolean = !isSilenced(seat) && (lootPlaysLeft(seat) > 0 || !character(seat).isUsed)

/** What [seat] could play [card] for, of which a trinket has nothing. */
fun Table.playable(seat: Seat, card: Card): List<Part> = Scope(this, Cause(seat)).run { card.does.abilities.filter { it.how == How.PLAYED && isPossible(it) } }.map { Part(card, it.number) }

private fun Table.canPlay(seat: Seat, card: Card): Boolean = card.isTrinket || playable(seat, card).isNotEmpty()

/** What [seat] can use [thing] for, as itself or any other that it may be used as. */
fun Table.usable(seat: Seat, thing: Thing): List<Part> = Scope(this, Cause(seat, thing.number)).run {
    val own = thing.card.does.abilities.filter { it.isUse }.map { Part(thing.card, it.number) }
    val others = thing.card.does.usesOf?.let(::every).orEmpty().map { it.card }.distinct().flatMap { card -> card.does.abilities.filter { it.how == How.TAPPED }.map { Part(card, it.number) } }

    (own + others).filter { (it.ability.how == How.PAID || !thing.isUsed) && isPossible(it.ability) && it.ability.price?.isPayable?.invoke(this) != false }
}

/** What [seat] has that they can use. */
fun Table.uses(seat: Seat): List<Thing> = if (isSilenced(seat)) emptyList() else (things(seat) + souls(seat)).filter { !it.isBlank && usable(seat, it).isNotEmpty() }

private fun Scope.isPossible(ability: Ability) = ability.onlyIf(this) && ability.aim?.let { targets(it).isNotEmpty() } != false

// What each may do

/** Whether everyone has yet to say what they have to say to the top of the stack. */
val Table.isOpen: Boolean get() = asked == null && window != null && window.okayed.size < seats.size

/** All that [seat] may do now. */
fun Table.actions(seat: Seat): List<Action> = when {
    opening != null -> opening.actions(seat)
    asked != null -> if (asked.question.seat != seat) emptyList() else asked.question.run { options.map(Action::Answers) + listOf(Action.PutsBack).filter { canGoBack } }

    // What happens next may still change what there is to do, as the loot card a turn starts with
    isShowing -> emptyList()

    window != null -> when (seat) {
        in window.okayed -> emptyList()
        in window.holding -> plays(seat) + Action.GoesOn
        else -> plays(seat) + Action.SaysOkay + Action.Waits
    }

    seat != active -> emptyList()
    turn.fight != null -> plays(seat) + Action.RollsAttack

    else -> plays(seat) + listOfNotNull(
        Declaration.ATTACK.takeIf { attackable().isNotEmpty() },
        Declaration.BUY.takeIf { canBuy },
        Declaration.END.takeIf { !owesAttack },
    ).map(Action::Declares)
} + anytime(seat)

private fun Opening.actions(seat: Seat): List<Action> = when {
    picked[seat.index] == null -> offered[seat.index].map(Action::Picks)
    picked.any { it == null } || seat !in rolling || seat in rolls -> emptyList()
    else -> listOf(Action.RollsToStart)
}

private fun Table.plays(seat: Seat): List<Action> =
    (if (mayPlayLoot(seat)) this[seat].hand.filter { canPlay(seat, it.card) }.map(Action::Plays) else emptyList()) + uses(seat).map { Action.Uses(it.number) }

/** What nobody has to wait for. Whoever is asked something does nothing else meanwhile, so that touching a player only ever answers it. */
private fun Table.anytime(seat: Seat): List<Action> {
    if (opening != null || asked?.question?.seat == seat) return emptyList()
    val gifts = (around(seat) - seat - away).flatMap { to -> GIFTS.filter { it <= this[seat].cents }.map { Action.Gives(to, it) } }

    // On their own turn there is nothing to let go but what they did themself
    return listOfNotNull(Action.LetsGo(seat !in letting).takeIf { !it.isOn || seat != active }) + gifts
}

private val GIFTS = listOf(1, 5)

/** Whom the game waits for. */
val Table.waitsFor: Set<Seat> get() = when {
    winners.isNotEmpty() -> emptySet()
    opening != null -> around().filter { opening.actions(it).isNotEmpty() }.toSet()
    asked != null -> setOf(asked.question.seat)
    isShowing -> emptySet()
    window != null -> around().toSet() - window.okayed
    else -> setOf(active)
}

/** The table once [seat] has done [action], as far as it then goes by itself. */
fun Table.after(seat: Seat, action: Action): Table = done(seat, action).settled()

/** Right as [seat] has done [action], before anything comes of it. */
internal fun Table.done(seat: Seat, action: Action): Table = when (action) {
    is Action.Picks -> picked(seat, action.character)
    Action.RollsToStart -> rolledToStart(seat)
    Action.RollsAttack -> Doing(this, Cause(seat)).apply { throwsDie(fight = checkNotNull(turn.fight).monster) }.table

    is Action.Plays -> run(Act.Plays(seat, action.card))
    is Action.Uses -> run(Act.Uses(seat, action.thing))
    is Action.Declares -> pushed { Waiting.Declared(it, seat, action.what) }.let { if (action.what == Declaration.ATTACK) it.happens(Event.DeclaredAttack(seat)) else it }

    is Action.Answers -> answered(Said.Answered(action.with))
    Action.PutsBack -> checkNotNull(asked).run { said.filterIsInstance<Said.Meanwhile>().fold(from) { table, meanwhile -> table.after(meanwhile.what) } }.run { if (isOpen) okayed(letting) else this }

    Action.SaysOkay -> okayed(setOf(seat))
    Action.Waits -> copy(window = window?.run { copy(holding = holding + seat) })
    Action.GoesOn -> okayed(setOf(seat))

    is Action.LetsGo -> meanwhile(Aside.LetsGo(seat, action.isOn)).run { if (isOpen && action.isOn) okayed(setOf(seat)) else this }
    is Action.Gives -> meanwhile(Aside.Gives(seat, action.to, action.cents))
}

/** With the question open answered, or something done while it is. */
private fun Table.answered(more: Said): Table = checkNotNull(asked).run { from.run(act, said + more) }

private fun Table.meanwhile(aside: Aside): Table = if (asked == null) after(aside) else answered(Said.Meanwhile(aside))

/** With [who] having nothing more to say. Once nobody holds any longer, whoever is left has their whole time again. */
private fun Table.okayed(who: Set<Seat>): Table = copy(window = window?.run { copy(okayed = okayed + who, holding = holding - who, turns = turns + if (holding.isNotEmpty() && who.containsAll(holding)) 1 else 0) })

/** What someone who is gone is taken to answer: what silence comes to, or anything at random. */
internal fun Table.answeredFor(asked: Asked): Table = asked.question.run { silence ?: options[(asked.from.seed + asked.said.size).mod(options.size)] }.let { answered(Said.Answered(it)) }

// Time

/** Whether whoever is waited for has only so long. */
val Table.isTimed: Boolean get() = opening == null && (if (asked != null) asked.question.silence != null else isOpen && window?.holding.isNullOrEmpty())

/** The table once that is up. */
fun Table.timeIsUp(): Table = (if (asked != null) answered(Said.Answered(checkNotNull(asked.question.silence))) else okayed(waitsFor)).settled()

/** The table with [seats] gone from it, and everyone else there. */
fun Table.without(seats: Set<Seat>): Table = meanwhile(Aside.Leaves(seats)).run { if (isOpen) okayed(seats) else this }.settled()
