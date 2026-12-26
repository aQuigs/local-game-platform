package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** Something that has just happened, or is about to, which cards look out for. */
@Serializable
sealed interface Event {
    @Serializable
    data class TurnStarted(val seat: Seat) : Event
    @Serializable
    data class TurnEnded(val seat: Seat) : Event

    /** That a roll counted as [number], in the fight with the monster numbered [fight] if it was in one. */
    @Serializable
    data class Rolled(val by: Seat, val number: Int, val fight: Int?) : Event

    /** That [by] did it, or that no player did, as a monster's own damage. */
    @Serializable
    data class Hurt(val who: Target, val amount: Int, val by: Seat?, val from: Int?, val isCombat: Boolean, val roll: Int?) : Event
    @Serializable
    data class Died(val who: Target, val killer: Seat?, val roll: Int?) : Event
    @Serializable
    data class Gained(val seat: Seat) : Event
    @Serializable
    data class GainedTreasure(val seat: Seat) : Event
    @Serializable
    data class GainedSoul(val seat: Seat) : Event

    /** That [thing] kept so many ¢ back from whoever was to gain them. */
    @Serializable
    data class KeptBack(val thing: Int?, val cents: Int) : Event

    /** That a dead player has paid for it, or that a dead monster's rewards are paid. */
    @Serializable
    data class Paid(val who: Target) : Event
    @Serializable
    data class Attacks(val seat: Seat, val monster: Int, val isFromDeck: Boolean = false) : Event
    @Serializable
    data class DeclaredAttack(val seat: Seat) : Event
    @Serializable
    data class Used(val seat: Seat, val item: Int) : Event
    @Serializable
    data class Gave(val cents: Int) : Event
    @Serializable
    data class Looted(val seat: Seat) : Event
    @Serializable
    data class PlayedLoot(val seat: Seat, val waiting: Int) : Event
    @Serializable
    data class Arrived(val thing: Int) : Event

    /** That [seat] bought [thing] from the shop, or whatever lay on top of the deck. */
    @Serializable
    data class Bought(val seat: Seat, val thing: Int?) : Event

    /** That [thing] was destroyed, or turned over, or is the [total]th counter on it. */
    @Serializable
    data class Destroyed(val thing: Int, val counters: Int) : Event
    @Serializable
    data class Flipped(val thing: Int) : Event
    @Serializable
    data class Counted(val thing: Int, val total: Int) : Event

    /** That what [thing] waits for has come: a bonus soul, or a room with goals. */
    @Serializable
    data class Reached(val thing: Int) : Event

    /** That what is numbered [waiting] on the stack is about to happen: a roll, damage or a death. */
    @Serializable
    data class AboutTo(val waiting: Int) : Event
}

/** Which of its card's abilities something is. */
@Serializable
data class Part(val card: Card, val number: Int) {
    val ability: Ability get() = card.does.abilities[number]
}

/** On whose behalf something happens, by which part of which thing, at what it was aimed, and the numbers that were fixed as it was. The [copy] is of the thing it comes from, which may be gone. */
@Serializable
data class Cause(
    val me: Seat,
    val source: Int? = null,
    val part: Part? = null,
    val aim: Target? = null,
    val fixed: List<Int> = emptyList(),
    val event: Event? = null,
    val copy: Copy? = null,
) {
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

/** That [stat] of anything is so much [more], for as long as its card is in play. */
class Always(val stat: Stat, val more: Scope.(Target) -> Int)

/** That its holder may attack [whom] of the others on their turn, whom [dice] hits. */
class AttacksPlayers(val dice: Int, val whom: Scope.(Seat) -> Boolean)

/** What everyone is to do between them while a card is in play, [each] so often, of which so many are [needed]. */
class Goals(val needed: Int, vararg val each: Pair<Int, Moment>)

/** What is changed before it happens. */
enum class Coming { GAIN, LOOT, TREASURE, DAMAGE, ROLL }

/** Something that comes to its holder in another number, or while an ability [within] lasts, to whom that is about. Those of a lower [order] come first. */
class Change(val of: Coming, val within: Int?, val order: Int, val change: Doing.(Int) -> Int)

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
    var isAttackable = true
    var silencesOthers = false
    var takesPenalties = false
    var showsTopTreasure = false

    /** What happens to it instead of being destroyed, if anything does. */
    var wouldBeDestroyed: suspend Doing.(Thing) -> Boolean = { false }

    /** Whether it has the abilities of an item of the shop, another in its holder's turn than in those of the others, or of whatever has a gold counter. */
    var borrowsFromShop = false
    var hasWhatGoldHas = false

    /** Whether only it itself can turn it upright. */
    var staysUsed = false

    /** Whether nothing but a price has its holder lose ¢ or loot cards, or no death does. */
    var losesNothing = false
    var losesNothingDying = false

    /** Whether its holder can't gain souls, and whether whoever would gain this one has another player do. */
    var gainsNoSouls = false
    var givesSoulAway = false

    var attacksPlayers: AttacksPlayers? = null

    /** Whether everyone rolls to attack it after whoever's turn it is, and whom its rewards go to, of whom the first gains its soul. */
    var isFoughtByAll = false
    var paysTo: Scope.(killer: Seat?) -> List<Seat> = { listOf(whoeverTurnItIs) }

    /** Whether everyone throws two dice for one, of which the player to their left picks the one that counts. */
    var doublesDice = false

    /** Whether each player gains the ¢ that anyone would. */
    var sharesGains = false

    /** Whether nobody may play more than one loot card a turn, nor use more than one ability. */
    var allowsOneOfEach = false

    var goals: Goals? = null

    /** As many ¢ as anyone may give at once while it is in play, besides what they always may. */
    var gift: Int? = null

    /** What a bonus soul waits for, to say something once. */
    var reaches: (Scope.() -> Boolean)? = null

    /** Whether everyone may see the hands of the others. */
    var showsHands = false

    /** Whether its holder may pick another monster for what someone else attacks. */
    var turnsAttacks = false

    /** Whether it must be attacked once each turn, or its holder must attack on theirs, or attack the deck. */
    var mustBeAttacked = false
    var mustAttack = false
    var mustAttackDeck = false

    /** The most cards its holder may keep, and whether they don't turn their character upright as their turn begins. */
    var handAtMost = Table.HAND
    var keepsCharacterUsed = false

    /** The items that it may be used as any of. */
    var usesOf: Aim<Thing>? = null

    /** The attack roll that kills it for twice its rewards. */
    var doublesRewardsOn: Int? = null

    /** Attack rolls whose damage it doesn't take, or whoever has it, as every other one, and one that hurts it even as it misses. */
    var unhurtBy = emptySet<Int>()
    var isUnhurtEveryOtherTime = false
    var hurtByMiss: Int? = null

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
    fun taps(price: Price, effect: Effect) = use<Any>(How.TAPPED, null, null, price) { effect() }

    /** As that, for what destroys itself and does the rest only if it could, which a loot card used as one can't. */
    fun destroysItself(word: String? = null, effect: Effect) = taps(word, asAnItem) { if (destroy(self)) effect() }
    fun <T : Any> destroysItself(aim: Aim<T>, word: String? = null, fixes: (Scope.(T) -> List<Int>)? = null, effect: Aimed<T>) = taps(aim, word, asAnItem, fixes) { if (destroy(self)) effect(it) }

    fun pays(price: Price, word: String? = null, onlyIf: Scope.() -> Boolean = { true }, effect: Effect) = use<Any>(How.PAID, word, null, price, onlyIf) { effect() }
    fun <T : Any> pays(price: Price, aim: Aim<T>, word: String? = null, effect: Aimed<T>) = use(How.PAID, word, aim, price, effect = effect)

    operator fun Moment.invoke(may: String? = null, onlyIf: Scope.() -> Boolean = { true }, by: Scope.() -> Seat = { me }, effect: Effect) =
        add(Ability(abilities.size, How.GOES_OFF, moment = this, onlyIf = onlyIf, may = may, by = by, within = within) { effect() })

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> Moment.invoke(aim: Aim<T>, may: String? = null, onlyIf: Scope.() -> Boolean = { true }, by: Scope.() -> Seat = { me }, effect: Aimed<T>) =
        add(Ability(abilities.size, How.GOES_OFF, moment = this, onlyIf = onlyIf, may = may, by = by, aim = aim, within = within, effect = effect as Aimed<Any>))

    /** What follows once the die that this rolled has counted, with its number, or the damage it did has come, with how much, or the shield it gave is used. */
    infix fun Ability.then(effect: suspend Doing.(Int) -> Unit): Ability = add(Ability(abilities.size, How.THEN, within = within) { effect(it as? Int ?: 0) }).also { then = it.number }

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

    fun monstersHave(dc: Int = 0, atk: Int = 0, hp: Int = 0, onMyTurn: Boolean = false) = listOf(Stat.DICE to dc, Stat.ATTACK to atk, Stat.HEALTH to hp).forEach { (stat, more) -> always(stat, more) { it.isMonster && (!onMyTurn || isMyTurn) } }

    /** All players, or those that something is [so][isSo] of. */
    fun playersHave(hp: Int = 0, atk: Int = 0, attacks: Int = 0, discount: Int = 0, isSo: Scope.(Seat) -> Boolean = { true }) =
        listOf(Stat.HEALTH to hp, Stat.ATTACK to atk, Stat.ATTACKS to attacks, Stat.DISCOUNT to discount).forEach { (stat, more) -> always(stat, more) { it is Target.OfPlayer && isSo(it.seat) } }

    /** As that, so much [more] of [stat]. */
    fun playersHave(stat: Stat, more: Int = 1, isSo: Scope.(Seat) -> Boolean = { true }) = always(stat, more) { it is Target.OfPlayer && isSo(it.seat) }

    fun otherMonstersHave(dc: Int) = always(Stat.DICE, dc) { it.isMonster && !it.isSelf() }

    /** As many more of [stat] as that comes to for its holder, or for each monster on their turn. */
    fun givesAsMany(stat: Stat, more: Scope.() -> Int) {
        always += Always(stat) { if (it == me.target) more() else 0 }
    }
    fun monstersHaveAsMany(stat: Stat, more: Scope.() -> Int) {
        always += Always(stat) { if (it.isMonster && isMyTurn) more() else 0 }
    }

    private fun always(stat: Stat, more: Int, isOf: Scope.(Target) -> Boolean) {
        if (more != 0) always += Always(stat) { if (isOf(it)) more else 0 }
    }

    private fun changes(of: Coming, order: Int = 0, change: Doing.(Int) -> Int) {
        changes += Change(of, within, order, change)
    }

    fun changesGain(order: Int = 0, change: Doing.(Int) -> Int) = changes(Coming.GAIN, order, change)
    fun changesLoot(change: Doing.(Int) -> Int) = changes(Coming.LOOT, change = change)
    fun changesTreasure(change: Doing.(Int) -> Int) = changes(Coming.TREASURE, change = change)
    fun changesDamage(change: Doing.(Int) -> Int) = changes(Coming.DAMAGE, change = change)
    fun changesRoll(change: Doing.(Int) -> Int) = changes(Coming.ROLL, change = change)
}

/** What each card that does something says it does, by its name in the card list. */
internal val deeds: Map<String, Does.() -> Unit> by lazy { mutableMapOf<String, Does.() -> Unit>().apply { Deeds(this).run { characters(); loot(); monsters(); treasure(); requiem(); rooms() } } }

/** Writes each card's deeds under its id. */
class Deeds(private val all: MutableMap<String, Does.() -> Unit>) {
    operator fun String.invoke(says: Does.() -> Unit) {
        check(all.put(this, says) == null) { "$this is written twice" }
    }
}
