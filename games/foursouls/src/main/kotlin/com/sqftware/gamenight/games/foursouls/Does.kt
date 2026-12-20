package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat

/** Something that has just happened, or is about to, which cards look out for. */
sealed interface Event {
    data class TurnStarted(val seat: Seat) : Event
    data class TurnEnded(val seat: Seat) : Event

    /** That a roll counted as [number], in the fight with the monster numbered [fight] if it was in one, whom it may have missed. */
    data class Rolled(val by: Seat, val number: Int, val fight: Int?, val isMiss: Boolean = false) : Event

    /** That [by] did it, or that no player did, as a monster's own damage. */
    data class Hurt(val who: Target, val amount: Int, val by: Seat?, val from: Int?, val isCombat: Boolean, val roll: Int?) : Event
    data class Died(val who: Target, val killer: Seat?, val roll: Int?) : Event
    data class Gained(val seat: Seat) : Event

    /** That a dead monster is now a player's soul. */
    data class WonSoul(val thing: Int) : Event

    /** That a dead player has paid for it, or that a dead monster's rewards are paid. */
    data class Paid(val who: Target) : Event
    data class Attacks(val seat: Seat, val monster: Int) : Event
    data class DeclaredAttack(val seat: Seat) : Event
    data class Used(val seat: Seat, val item: Int) : Event
    data class PlayedLoot(val seat: Seat, val waiting: Int) : Event
    data class Arrived(val thing: Int) : Event

    /** That what is numbered [waiting] on the stack is about to happen: a roll, damage or a death. */
    data class AboutTo(val waiting: Int) : Event
}

/** Which of its card's abilities something is. */
data class Part(val card: Card, val number: Int) {
    val ability: Ability get() = card.does.abilities[number]
}

/** On whose behalf something happens, by which part of which thing, at what it was aimed, and the numbers that were fixed as it was. The [copy] is of an item that was used, which may be gone. */
data class Cause(
    val me: Seat,
    val source: Int? = null,
    val part: Part? = null,
    val aim: Target? = null,
    val fixed: List<Int> = emptyList(),
    val event: Event? = null,
    val copy: Copy? = null,
) {
    /** Whether it is of a monster, an event or a curse, and so nobody's doing. */
    val isTheGames get() = part?.card?.kind == Kind.MONSTER

    /** What this sets off once what it does now is over. */
    val next: Cause? get() = part?.run { ability.then?.let { copy(part = Part(card, it)) } }
}

/** When an ability goes off by itself. */
class Moment(val isNow: Scope.() -> Boolean)

/** What an ability may be aimed at: any one of those it [finds]. */
class Aim<T : Any>(val asks: String, val finds: Scope.() -> List<T>) {
    fun where(isSo: Scope.(T) -> Boolean): Aim<T> = Aim(asks) { finds().filter { isSo(it) } }

    /** At one of each. */
    infix fun <U : Any> and(other: Aim<U>): Aim<Pair<T, U>> = Aim(asks) { finds().flatMap { one -> other.finds(this).map { one to it } } }
}

/** What an ability costs, but for turning its card sideways. */
class Price(val isPayable: Scope.() -> Boolean, val pay: suspend Doing.() -> Unit)

enum class How { PLAYED, TAPPED, PAID, GOES_OFF, THEN }

/** One thing a card can do, which is [by] its holder unless it says otherwise. */
class Ability(
    val number: Int,
    val how: How,
    /** What its button reads, where its card can do several. */
    val word: String? = null,
    val price: Price? = null,
    val moment: Moment? = null,
    val onlyIf: Scope.() -> Boolean = { true },
    /** What its player is asked if they want, where they may choose not to. A # in it is the number that was fixed. */
    val may: String? = null,
    val by: Scope.() -> Seat = { me },
    val aim: Aim<*>? = null,
    val fixes: (Scope.(Any) -> List<Int>)? = null,
    /** The ability of which this is only in play for as long as that lasts. */
    val within: Int? = null,
    val effect: suspend Doing.(Any) -> Unit,
) {
    /** What follows once what this set going is over. */
    var then: Int? = null
        internal set

    val isUse get() = how == How.TAPPED || how == How.PAID
}

/** That [stat] is [more] for whatever it [isOf], for as long as its card is in play. */
class Always(val stat: Stat, val more: Int, val isOf: Scope.(Target) -> Boolean)

/** What is changed before it happens. */
enum class Coming { GAIN, LOOT, DAMAGE }

/** Something that comes to its holder in another number, or while an ability [within] lasts, to whom that is about. */
class Change(val of: Coming, val within: Int?, val isLast: Boolean, val change: Doing.(Int) -> Int) {
    /** What it [sets off][Doing.setsOff] in place of what was to come. */
    var then: Int? = null
        internal set
}

private typealias Effect = suspend Doing.() -> Unit
private typealias Aimed<T> = suspend Doing.(T) -> Unit

@DslMarker
annotation class CardText

/** What a card does, in the words of a card. */
@CardText
class Does private constructor(val abilities: MutableList<Ability>, val changes: MutableList<Change>, private val within: Int?) {
    constructor() : this(mutableListOf(), mutableListOf(), null)

    val always = mutableListOf<Always>()

    var goesFirst = false
    var startsUsed = false
    var startsWithCounters = 0

    /** How many treasures its player picks their starting item from. */
    var startsWithOneOf = 0
    var isSoulWhenDestroyed = false
    var isAttackable = true
    var silencesOthers = false
    var takesPenalties = false
    var showsTopTreasure = false

    /** Whether everyone may see the hands of the others. */
    var showsHands = false

    /** Whether its holder may pick another monster for what someone else attacks. */
    var turnsAttacks = false

    /** Whether it must be attacked once each turn, or its holder must attack on theirs. */
    var mustBeAttacked = false
    var mustAttack = false

    /** The most cards its holder may keep, and the most items they may turn upright as their turn begins. */
    var handAtMost: Int? = null
    var rechargesAtMost: Int? = null
    var keepsCharacterUsed = false

    /** The items that it may be used as any of. */
    var usesOf: Aim<Thing>? = null

    /** The attack roll that kills it for twice its rewards. */
    var doublesRewardsOn: Int? = null

    /** Attack rolls whose damage it doesn't take, or whoever has it. */
    var unhurtBy = emptySet<Int>()

    /** What a monster's attack comes to on a roll that misses it, or that of whoever has it on one that hits. */
    var hitsFor: (attack: Int, roll: Int) -> Int = { attack, _ -> attack }

    /** Whether a condition for a bonus soul holds for a player. */
    var goesTo: (Scope.(Seat) -> Boolean)? = null

    /** What pays a monster's reward that a die decides, once that has counted. */
    var paysRolled: Int? = null
        private set

    /** What every card printed like [card] does. */
    internal fun printed(card: Card) {
        if (card.isCurse) turnsUp(aPlayer) { gains(checkNotNull(self), it) }
        if (card.rewards.any { it.many == null }) paysRolled = add(Ability(abilities.size, How.THEN) { rolled -> card.rewards.filter { it.many == null }.forEach { pays(it.of, rolled as Int * cause.fixed.single()) } }).number
    }

    private fun add(ability: Ability) = ability.also { abilities += it }

    @Suppress("UNCHECKED_CAST")
    private fun <T : Any> use(how: How, word: String?, aim: Aim<T>?, price: Price? = null, onlyIf: Scope.() -> Boolean = { true }, fixes: (Scope.(T) -> List<Int>)? = null, effect: Aimed<T>) =
        add(Ability(abilities.size, how, word, price, onlyIf = onlyIf, aim = aim, fixes = fixes as (Scope.(Any) -> List<Int>)?, within = within, effect = effect as Aimed<Any>))

    fun plays(word: String? = null, fixes: (Scope.(Any) -> List<Int>)? = null, effect: Effect) = use(How.PLAYED, word, null, fixes = fixes) { effect() }
    fun <T : Any> plays(aim: Aim<T>, word: String? = null, fixes: (Scope.(T) -> List<Int>)? = null, effect: Aimed<T> = {}) = use(How.PLAYED, word, aim, fixes = fixes, effect = effect)

    fun taps(word: String? = null, onlyIf: Scope.() -> Boolean = { true }, effect: Effect = {}) = use<Any>(How.TAPPED, word, null, onlyIf = onlyIf) { effect() }
    fun <T : Any> taps(aim: Aim<T>, word: String? = null, onlyIf: Scope.() -> Boolean = { true }, fixes: (Scope.(T) -> List<Int>)? = null, effect: Aimed<T> = {}) =
        use(How.TAPPED, word, aim, onlyIf = onlyIf, fixes = fixes, effect = effect)

    fun pays(price: Price, word: String? = null, effect: Effect) = use<Any>(How.PAID, word, null, price) { effect() }
    fun <T : Any> pays(price: Price, aim: Aim<T>, word: String? = null, effect: Aimed<T>) = use(How.PAID, word, aim, price, effect = effect)

    operator fun Moment.invoke(may: String? = null, onlyIf: Scope.() -> Boolean = { true }, effect: Effect) =
        add(Ability(abilities.size, How.GOES_OFF, moment = this, onlyIf = onlyIf, may = may, within = within) { effect() })

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> Moment.invoke(aim: Aim<T>, may: String? = null, onlyIf: Scope.() -> Boolean = { true }, by: Scope.() -> Seat = { me }, effect: Aimed<T>) =
        add(Ability(abilities.size, How.GOES_OFF, moment = this, onlyIf = onlyIf, may = may, by = by, aim = aim, within = within, effect = effect as Aimed<Any>))

    /** What follows once the die that this rolled has counted, with its number, or the damage it did has come, with how much, or the shield it gave is used, or what it sets off. */
    infix fun Ability.then(effect: suspend Doing.(Int) -> Unit): Ability = following(effect).also { then = it.number }
    infix fun Change.then(effect: suspend Doing.(Int) -> Unit): Ability = following(effect).also { then = it.number }

    private fun following(effect: suspend Doing.(Int) -> Unit) = add(Ability(abilities.size, How.THEN, within = within) { effect(it as? Int ?: 0) })

    /** As that, aimed once it does. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> Ability.then(aim: Aim<T>, effect: Aimed<T>) {
        then = add(Ability(abilities.size, How.THEN, aim = aim, within = within, effect = effect as Aimed<Any>)).number
    }

    /** What this has everyone or whomever it was aimed at play by till the end of the turn. */
    fun Ability.thisTurn(says: Does.() -> Unit) = lasts(isOnce = false, outlastsTurn = false, says)

    /** As that, until it has made a difference once, or no more once the turn is over. */
    fun Ability.once(says: Does.() -> Unit) = lasts(isOnce = true, outlastsTurn = true, says)
    fun Ability.onceThisTurn(says: Does.() -> Unit) = lasts(isOnce = true, outlastsTurn = false, says)

    private fun Ability.lasts(isOnce: Boolean, outlastsTurn: Boolean, says: Does.() -> Unit) {
        abilities[number] = Ability(number, how, word, price, moment, onlyIf, may, by, aim, fixes, within) { lasts(Lasting(cause, cause.aim, isOnce = isOnce, outlastsTurn = outlastsTurn)) }
        lasting(says)
    }

    /** What is so for as long as whatever this has [last][Doing.lasts] by itself. */
    fun Ability.lasting(says: Does.() -> Unit) = Does(abilities, changes, number).says()

    fun gives(
        hp: Int = 0, atk: Int = 0, attackRoll: Int = 0, firstRoll: Int = 0, firstAttackRoll: Int = 0, firstAttackAtk: Int = 0, lootPlays: Int = 0, attacks: Int = 0,
        purchases: Int = 0, lootStep: Int = 0, discount: Int = 0, onlyIf: Scope.() -> Boolean = { true },
    ) {
        fun mine(stat: Stat, more: Int, isSo: Scope.() -> Boolean = { true }) = always(stat, more) { it == me.target && isSo() && onlyIf() }

        mine(Stat.HEALTH, hp)
        mine(Stat.ATTACK, atk)
        mine(Stat.ATTACK, firstAttackAtk) { isFirstAttackRoll }
        mine(Stat.ATTACK_ROLL, attackRoll)
        mine(Stat.ATTACK_ROLL, firstAttackRoll) { isFirstAttackRoll }
        mine(Stat.ROLL, firstRoll) { table.turn.rolls.none { it.by == me } }
        mine(Stat.LOOT_PLAYS, lootPlays) { isMyTurn }
        mine(Stat.ATTACKS, attacks)
        mine(Stat.PURCHASES, purchases)
        mine(Stat.LOOT_STEP, lootStep)
        mine(Stat.DISCOUNT, discount)
    }

    fun thisHas(atk: Int = 0, dc: Int = 0, onlyIf: Scope.() -> Boolean) {
        always(Stat.ATTACK, atk) { it.isSelf() && onlyIf() }
        always(Stat.DICE, dc) { it.isSelf() && onlyIf() }
    }

    fun monstersHave(dc: Int = 0, atk: Int = 0, onMyTurn: Boolean = false) = listOf(Stat.DICE to dc, Stat.ATTACK to atk).forEach { (stat, more) -> always(stat, more) { it is Target.OfThing && (!onMyTurn || isMyTurn) } }
    fun otherMonstersHave(dc: Int) = always(Stat.DICE, dc) { it is Target.OfThing && !it.isSelf() }

    private fun always(stat: Stat, more: Int, isOf: Scope.(Target) -> Boolean) {
        if (more != 0) always += Always(stat, more, isOf)
    }

    private fun changes(of: Coming, isLast: Boolean = false, change: Doing.(Int) -> Int) = Change(of, within, isLast, change).also { changes += it }

    /** One that leaves nothing to change comes [last][isLast], as its player would have it. */
    fun changesGain(isLast: Boolean = false, change: Doing.(Int) -> Int) = changes(Coming.GAIN, isLast, change)
    fun changesLoot(change: Doing.(Int) -> Int) = changes(Coming.LOOT, change = change)
    fun changesDamage(change: Doing.(Int) -> Int) = changes(Coming.DAMAGE, change = change)
}

/** The cards that do something, by the name of each in the card list. */
internal val deeds: Map<String, Does> by lazy { mutableMapOf<String, Does>().apply { Deeds(this).run { characters(); loot(); monsters(); treasure() } } }

/** Writes each card's deeds under its id. */
class Deeds(private val all: MutableMap<String, Does>) {
    operator fun String.invoke(says: Does.() -> Unit) {
        check(all.put(this, Does().apply(says)) == null) { "$this is written twice" }
    }
}
