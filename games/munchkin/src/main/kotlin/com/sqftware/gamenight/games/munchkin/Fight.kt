package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import kotlinx.serialization.Serializable

/** A monster in a fight, with what makes it stronger or weaker, which its [mate] shares. */
@Serializable
data class Foe(val number: Int, val copy: Copy, val enhancers: List<Copy> = emptyList(), val mate: Copy? = null) {
    val card: Card get() = copy.card
    val monster: Kind.Monster get() = checkNotNull(card.monster)

    /** How many there are of it. */
    val many: Int get() = if (mate == null) 1 else 2
    val cards: List<Copy> get() = listOf(copy) + enhancers + listOfNotNull(mate)

    private val changes get() = enhancers.mapNotNull { it.card.kind as? Kind.Enhancer }
    val stronger: Int get() = changes.sumOf { it.strength }

    /** The Treasures of each of it, of which a small one still has one. */
    val treasures: Int get() = (monster.treasures + changes.sumOf { it.treasures }).coerceAtLeast(1)
}

/** A card played into a fight [by] a player, for those in it or [against][isAgainst] them. */
@Serializable
data class Played(val by: Seat, val copy: Copy, val isAgainst: Boolean = false)

/** A card discarded [by] a player for what they can do in a fight, [on] whom if on anyone. */
@Serializable
data class Spent(val by: Seat, val power: Power, val on: Seat? = null)

/** What a helper asks for: so many of the Treasures, picked [first][picksFirst] or last, and [items] of the fighter's. */
@Serializable
data class Price(val treasures: Int = 0, val picksFirst: Boolean = false, val items: Set<Copy> = emptySet())

/** That the fighter says they have won, which everyone else has yet to say OK to. Those [holding] want longer. It starts anew each time that ends, which [turns] counts. */
@Serializable
data class Claim(val okayed: Set<Seat>, val holding: Set<Seat> = emptySet(), val turns: Int = 0)

/** That [seat] has yet to get away from one of the monster of that number, and [has to roll][mustRoll] even where it would let them go. */
@Serializable
data class Chase(val seat: Seat, val foe: Int, val mustRoll: Boolean = false)

/** What [seat] killed, or was left, before the fight became another's, which is theirs once that is over. */
@Serializable
data class Owed(val seat: Seat, val levels: Int, val treasures: Int)

@Serializable
data class Fight(
    val fighter: Seat,
    val foes: List<Foe>,
    val helper: Seat? = null,
    /** What the helper is to have, null where they had no say in it. */
    val price: Price? = null,
    val played: List<Played> = emptyList(),
    val spent: List<Spent> = emptyList(),
    /** Whether everyone is asked for help, and what each has said to it, null for no. */
    val isAsking: Boolean = false,
    val prices: Map<Seat, Price?> = emptyMap(),
    val claim: Claim? = null,
    /** Whom each has yet to run from, once the fight is lost. */
    val chases: List<Chase>? = null,
    /** The Treasures left behind by monsters that are gone, and the levels for those that were killed outright, for whoever wins against the rest. */
    val left: Int = 0,
    val earned: Int = 0,
    val owed: List<Owed> = emptyList(),
    /** Who has tried a second roll as a Halfling, and whom a monster has caught. */
    val retried: Set<Seat> = emptySet(),
    val caught: Set<Seat> = emptySet(),
    /** Whether whoever's turn it is may loot the room after it, as when someone else had to fight. */
    val lootsAfter: Boolean = false,
) {
    val isCompelled: Boolean get() = helper != null && price == null
    val fighters: List<Seat> get() = listOfNotNull(fighter, helper)
    val cards: List<Copy> get() = foes.flatMap { it.cards } + played.map { it.copy }

    /** How many monsters there are. */
    val many: Int get() = foes.sumOf { it.many }

    /** Those that can be got away from. */
    val escapable: List<Chase> get() = chases.orEmpty().filter { !foe(it.foe).card.cannotBeFled }

    /** Whether whoever fights it has to do so alone. */
    val isLonely: Boolean get() = has(Card.GAZEBO)
    val canHaveHelp: Boolean get() = helper == null && !isLonely

    fun foe(number: Int): Foe = foes.first { it.number == number }
    fun has(card: Card): Boolean = foes.any { it.card == card }
    fun times(seat: Seat, power: Power): Int = spent.count { it.by == seat && it.power == power }
}

private fun List<Played>.swing(isAgainst: Boolean): Int = filter { it.isAgainst == isAgainst }.sumOf { it.copy.card.item?.swing ?: 0 }

/** How strong [seat] is in a fight, alone and before any card is played for them. */
private fun Table.strengthOf(seat: Seat, fight: Fight): Int = this[seat].run {
    // What one monster has them do without, they do without against all of them
    val levelOnly = fight.has(Card.GHOULFIENDS)
    val noLevel = fight.has(Card.INSURANCE_SALESMAN)
    val undead = if (fight.foes.any { it.monster.isUndead }) fight.times(seat, Power.TURNING) * 3 else 0
    val slimed = if (suffersAs(Trait.ELF)) fight.foes.filter { it.card == Card.SQUIDZILLA }.sumOf { it.many } * 4 else 0
    val more = bonus + fight.times(seat, Power.BERSERK) + undead - fight.spent.count { it.on == seat } * 2 - slimed

    (if (noLevel) 0 else level) + if (levelOnly) 0 else more
}

/** How strong the players in [fight] are. */
fun Table.ours(fight: Fight): Int {
    val elves = fight.fighters.count { this[it].isA(Trait.ELF) }
    // What is used up is an item too, so it does nothing for whoever gets nothing from theirs
    val works = !fight.has(Card.GHOULFIENDS) && fight.fighters.any { !this[it].has(Card.MALIGN_MIRROR) }
    fun many(card: Card) = fight.played.count { it.copy.card == card }
    val more = if (works) fight.played.swing(isAgainst = false) + many(Card.YUPPIE_WATER) * 2 * elves else 0
    val doubles = if (works) fight.played.count { it.copy.card == Card.DOPPLEGANGER && it.by == fight.fighter } else 0

    return (strengthOf(fight.fighter, fight) + more) * (1 + doubles) + (fight.helper?.let { strengthOf(it, fight) } ?: 0)
}

/** How strong one of [foe] is against whoever fights it. */
fun Table.strengthOf(foe: Foe, fight: Fight): Int {
    val isAngered = foe.monster.foes.any { trait -> fight.fighters.any { this[it].suffersAs(trait) } }

    return foe.monster.level + foe.stronger + if (isAngered) foe.monster.stronger else 0
}

fun Table.theirs(fight: Fight): Int = fight.foes.sumOf { strengthOf(it, fight) * it.many } + fight.played.swing(isAgainst = true)

/** The fight for as long as it can still be changed, which is until its players run. */
val Table.openFight: Fight? get() = fight?.takeIf { it.chases == null }

/** All that it comes to, which is what everyone in it or around it answers. */
val Table.stakes: Any? get() = openFight?.let { listOf(it.copy(isAsking = false, prices = emptyMap(), claim = null), ours(it), theirs(it)) }

/** Whether the players in it are ahead. The monsters win ties, but not against a Warrior. */
fun Table.isWinning(fight: Fight): Boolean = (ours(fight) - theirs(fight)).let { it > 0 || it == 0 && fight.fighters.any { seat -> this[seat].isA(Trait.WARRIOR) } }

/** The levels that a fighter gains for killing all of them. */
fun Table.levelsFor(fight: Fight): Int = fight.earned + fight.foes.sumOf { it.many * (it.monster.levels + if (isExtra(it, fight)) 1 else 0) }

private fun Table.isExtra(foe: Foe, fight: Fight): Boolean = when (foe.card) {
    Card.LARGE_ANGRY_CHICKEN -> fight.fighters.any { seat -> this[seat].used.any { it.card.item?.burns == true } } || fight.played.any { !it.isAgainst && it.copy.card.item?.burns == true }
    Card.PUKACHU -> fight.helper == null && this[fight.fighter].level > theirs(fight)
    else -> false
}

/** The Treasures that one of [foe] leaves behind. */
fun Table.treasuresOf(foe: Foe, fight: Fight): Int = foe.treasures + if (foe.card == Card.POTTED_PLANT && fight.fighters.any { this[it].isA(Trait.ELF) }) 1 else 0

fun Table.treasuresFor(fight: Fight): Int = fight.left + fight.foes.sumOf { it.many * treasuresOf(it, fight) }

/** Whether killing all of them would win the game, which nobody can be made to help with. */
fun Table.isForTheWin(fight: Fight): Boolean = this[fight.fighter].level + levelsFor(fight) >= Table.WINNING

/** What can not be run from in any way. */
val Card.cannotBeFled: Boolean get() = this == Card.CRABS || this == Card.FLOATING_NOSE

/** Whether [foe] lets [seat] go without a roll. */
fun Table.isLetGo(seat: Seat, foe: Foe): Boolean = this[seat].level <= foe.monster.spares && !(foe.card == Card.SQUIDZILLA && this[seat].suffersAs(Trait.ELF))

/** What [seat] can leave behind for [foe] to get away: their Hireling, a rat for a small monster, or something for the Pit Bull to fetch. */
fun Table.leavable(seat: Seat, foe: Foe): List<Copy> = if (foe.card.cannotBeFled) emptyList() else this[seat].laidCards.filter { (card) ->
    card == Card.HIRELING || card == Card.RAT_ON_A_STICK && foe.monster.level <= 8 || foe.card == Card.PIT_BULL && card.item?.isFetched == true
}

/** What [seat] could discard for what they can do as [trait], but not the card that makes them that, nor a curse. */
fun Table.fuel(seat: Seat, trait: Trait): List<Copy> = this[seat].run { hand + laid.filter { it.card.being?.trait != trait && it.card.kind !is Kind.Curse }.map { it.copy } }

/** Whether [seat] could do something about a fight that is about to be won, by all that everyone can see. */
fun Table.canRespond(seat: Seat): Boolean = this[seat].run { !isDead && (hand.isNotEmpty() || laid.any { it.card.item?.once == true } || isA(Trait.THIEF) && fuel(seat, Trait.THIEF).isNotEmpty()) }
