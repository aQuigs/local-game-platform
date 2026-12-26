package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** What a player may do. */
@Serializable
sealed interface Action {
    /** Picks one of the characters they were offered. */
    @Serializable
    data class Picks(val character: Card) : Action

    /** Throws the die for who goes first. */
    @Serializable
    data object RollsToStart : Action
    @Serializable
    data object RollsAttack : Action

    @Serializable
    data class Plays(val card: Copy) : Action
    @Serializable
    data class Uses(val thing: Int) : Action
    @Serializable
    data class Declares(val what: Declaration) : Action

    @Serializable
    data class Answers(val with: Target) : Action

    /** Puts back a card they have yet to aim. */
    @Serializable
    data object PutsBack : Action

    /** Has nothing to say to the top of the stack, or not any more, or will want longer for it. */
    @Serializable
    data object SaysOkay : Action
    @Serializable
    data object Waits : Action

    /** What anyone may do at any time, whoever is asked something. */
    @Serializable
    sealed interface Aside : Action
    @Serializable
    data class LetsGo(val isOn: Boolean) : Aside
    @Serializable
    data class Gives(val to: Seat, val cents: Int) : Aside
}

/** Whether [action] is nothing of its own, but leaves whatever is on the stack to go on. */
fun Table.isPassing(action: Action): Boolean = when (action) {
    Action.SaysOkay, Action.Waits, is Action.Aside -> true
    is Action.Answers -> action.with == asked?.question?.silence
    else -> false
}

// What may be played and used

/** The loot cards [seat] may play before it takes turning their character sideways. */
fun Table.lootPlaysLeft(seat: Seat): Int = (if (seat == active && turn.phase in Phase.ACTION..Phase.END) 1 else 0) + sum(Stat.LOOT_PLAYS, seat.target) - this[seat].played

/** Whether someone else's card keeps [seat] from doing anything. */
private fun Table.isSilenced(seat: Seat): Boolean = seat != active && items(active).anySays { it.silencesOthers } || lasting.any { it.what == Stat.SILENCE && it.cause.me != seat }

/** Whether [seat] has done enough of something this turn, where one of each is all there may be. */
private fun Table.isSpent(seat: Seat, what: Player.() -> Boolean): Boolean = this[seat].what() && inPlay.anySays { it.allowsOneOfEach }

/** By a loot play, or else by turning their character sideways, which is an ability. */
fun Table.mayPlayLoot(seat: Seat): Boolean =
    !isSilenced(seat) && !isSpent(seat, Player::hasPlayed) && (lootPlaysLeft(seat) > 0 || !character(seat).isUsed && !isSpent(seat, Player::hasUsed))

/** What [seat] could play [card] for, of which a trinket has nothing. */
fun Table.playable(seat: Seat, card: Card): List<Part> = Scope(this, Cause(seat)).run { (card.parts { it.how == How.PLAYED } + borrowed(card)).filter { isPossible(it.ability) } }

internal fun Table.canPlay(seat: Seat, card: Card): Boolean = card.isTrinket || playable(seat, card).isNotEmpty()

/** What [seat] can use [thing] for, as itself or any other that it may be used as. */
fun Table.usable(seat: Seat, thing: Thing): List<Part> = Scope(this, Cause(seat, thing.number)).run {
    (thing.cards.flatMap { it.parts { it.isUse } } + borrowed(thing.card)).filter { (it.ability.how == How.PAID || !thing.isUsed) && isPossible(it.ability) }
}

private fun Card.parts(isSo: (Ability) -> Boolean): List<Part> = does.abilities.filter(isSo).map { Part(this, it.number) }

/** What [card] does as any other that it may be used as. */
private fun Scope.borrowed(card: Card): List<Part> = card.does.usesOf?.let(::every).orEmpty().map { it.card }.distinct().flatMap { other -> other.parts { it.how == How.TAPPED } }

/** What [seat] has that they can use, and on their turn the room, unless that came only as it ended. */
fun Table.uses(seat: Seat): List<Thing> = if (isSilenced(seat) || isSpent(seat, Player::hasUsed)) emptyList() else (things(seat) + souls(seat) + rooms.filter { seat == active && !it.isDone }).filter { !it.isBlank && usable(seat, it).isNotEmpty() }

private fun Scope.isPossible(ability: Ability) = ability.onlyIf(this) && ability.price?.isPayable?.invoke(this) != false && ability.aim?.let { targets(it).isNotEmpty() } != false

// What each may do

/** Whether everyone has yet to say what they have to say to the top of the stack. */
val Table.isOpen: Boolean get() = asked == null && window != null && window.okayed.size < seats.size

/** Whether [seat] may still respond to a play of its own, though nobody waits for it to. */
internal fun Table.mayAdd(seat: Seat): Boolean = seat == stack.lastOrNull()?.player && window != null && asked == null && won == null && seat in window.okayed - letting && canRespond(seat)

/** All that [seat] may do now. What is only shown may still change what there is to do, as the loot card a turn starts with. */
fun Table.actions(seat: Seat): List<Action> = if (isShowing) listOf(Action.Waits).filter { mayAdd(seat) } else when {
    opening != null -> opening.actions(seat)
    asked != null -> if (asked.question.seat != seat) emptyList() else asked.question.run { options.map(Action::Answers) + listOf(Action.PutsBack).filter { canGoBack } }

    window != null -> when {
        mayAdd(seat) -> plays(seat) + Action.Waits
        seat in window.okayed -> emptyList()
        seat in window.holding -> plays(seat) + Action.SaysOkay
        else -> plays(seat) + Action.Waits + Action.SaysOkay
    }

    seat != active -> emptyList()
    turn.fight != null -> plays(seat) + Action.RollsAttack

    else -> plays(seat) + listOfNotNull(
        Declaration.END.takeIf { !owesAttack },
        Declaration.ATTACK.takeIf { canAttack },
        Declaration.BUY.takeIf { canBuy },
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
    val gifts = (around(seat) - seat).flatMap { to -> gifts.filter { it <= this[seat].cents }.map { Action.Gives(to, it) } }

    // On their own turn there is nothing to let go but what they did themself
    return listOfNotNull(Action.LetsGo(seat !in letting).takeIf { !it.isOn || seat != active }) + gifts
}

private val Table.gifts get() = listOf(1, 5) + inPlay.mapNotNull { it.card.does.gift }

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
    Action.RollsAttack -> run(Act.RollsAttack(seat))

    is Action.Plays -> run(Act.Plays(seat, action.card))
    is Action.Uses -> run(Act.Uses(seat, action.thing))
    is Action.Declares -> pushed { Waiting.Declared(it, Cause(seat), action.what) }.let { if (action.what == Declaration.ATTACK) it.taxed().happens(Event.DeclaredAttack(seat)) else it }

    is Action.Answers -> answered(Said.Answered(action.with))
    Action.PutsBack -> checkNotNull(asked).run { said.filterIsInstance<Said.Meanwhile>().fold(from) { table, meanwhile -> table.after(meanwhile) } }.run { if (isOpen) okayed(letting) else this }

    Action.SaysOkay -> okayed(setOf(seat))
    Action.Waits -> copy(window = window?.run { copy(okayed = okayed - seat, holding = holding + seat) }, isShowing = false)

    is Action.Aside -> meanwhile(Said.Meanwhile(seat, action)).run { if (isOpen && action == Action.LetsGo(true)) okayed(setOf(seat)) else this }
}

/** With the question open answered, or something done while it is. */
private fun Table.answered(more: Said): Table = checkNotNull(asked).run { from.run(act, said + more) }

private fun Table.meanwhile(done: Said.Meanwhile): Table = if (asked == null) after(done) else answered(done)

/** With [who] having nothing more to say. Once nobody holds any longer, whoever is left has their whole time again. */
private fun Table.okayed(who: Set<Seat>): Table = copy(window = window?.run { copy(okayed = okayed + who, holding = holding - who, turns = turns + if (holding.isNotEmpty() && who.containsAll(holding)) 1 else 0) })

// Time

/** Whether whoever is waited for has only so long. */
val Table.isTimed: Boolean get() = opening == null && (if (asked != null) asked.question.silence != null else isOpen && window?.holding.isNullOrEmpty())

/** The table once that is up. */
fun Table.timeIsUp(): Table = (if (asked != null) answered(Said.Answered(checkNotNull(asked.question.silence))) else okayed(waitsFor)).settled()
