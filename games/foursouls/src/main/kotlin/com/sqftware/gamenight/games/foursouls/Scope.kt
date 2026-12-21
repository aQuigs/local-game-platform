package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after

/** What a card's text can see: the [table] as it is, and by its [cause] whose it is, from which thing it comes, and what set it off. */
open class Scope(open val table: Table, val cause: Cause) {
    val me: Seat get() = cause.me
    val source: Int? get() = cause.source
    val event: Event? get() = cause.event

    /** The card this is on, unless it has left play. */
    val self: Thing? get() = source?.let(table::thing)

    /** The card this comes from, even once it has left play. */
    val comesFrom: Copy? get() = self?.copy ?: cause.run { copy ?: part?.card?.let(::Copy) }

    /** The one whose text this is, which may be one that it is used as. */
    val cardHere: Copy? get() = cause.part?.card?.takeIf { it != comesFrom?.card }?.let(::Copy) ?: comesFrom

    fun Target.isSelf() = this is Target.OfThing && number == source
    val Target.isMonster: Boolean get() = this is Target.OfThing && table.monsters.any { it.number == number }

    val whoeverTurnItIs: Seat get() = table.active
    val isMyTurn: Boolean get() = me == table.active
    val isFirstAttackRoll: Boolean get() = isMyTurn && table.turn.fight != null && table.turn.rolls.none { it.fight != null && it.by == me }

    /** Whether an attack was said or is under way. */
    val isAttacking: Boolean get() = table.turn.fight != null || saidAttack != null
    val saidAttack: Waiting? get() = table.stack.firstOrNull { it is Waiting.Declared && it.what == Declaration.ATTACK }

    /** The player this is aimed at, and who does what this does, unless its card says otherwise: what a monster, an event, a curse or a room does is nobody's doing. */
    val them: Seat get() = (cause.aim as Target.OfPlayer).seat
    val doer: Seat? get() = me.takeUnless { cause.part?.card?.kind in setOf(Kind.MONSTER, Kind.ROOM) }

    /** The players a card may pick: the dead only where nobody else is left. */
    val players: List<Seat> get() = table.around(me).toPick
    val others: List<Seat> get() = everyoneElse.toPick
    private val List<Seat>.toPick get() = living.ifEmpty { this }
    val List<Seat>.living: List<Seat> get() = filterNot { table[it].isDead }

    /** All but [me], the dead too, whom nothing that picks nobody passes over. */
    val everyoneElse: List<Seat> get() = table.around(me) - me
    val monsters: List<Thing> get() = table.monsters
    val attacker: Seat? get() = table.active.takeIf { table.turn.foe == source }

    fun hand(of: Seat): List<Copy> = table[of].hand
    fun cents(of: Seat): Int = table[of].cents
    fun items(of: Seat): List<Thing> = table.items(of)
    fun souls(of: Seat): List<Thing> = table.souls(of)
    fun character(of: Seat): Thing = table.character(of)
    fun health(of: Thing?): Int = if (of == null) 0 else table.health(of.target)
    fun health(of: Seat): Int = table.health(of.target)
    fun counters(of: Thing?): Int = of?.run { counters + gold } ?: 0
    fun score(of: Seat): Int = table.score(of)
    /** What this has under it. */
    val kept: Thing? get() = source?.let { table.things.firstOrNull { thing -> thing.at == Spot.Under(it) } }
    val levels: Int get() = self?.levels ?: 0
    val mostSouls: Int get() = table.around(me).maxOf(::score)
    val fewestSouls: Int get() = table.around(me).minOf(::score)
    fun discard(of: Stock): List<Copy> = table.piles.getValue(of).discard
    fun toTheLeft(of: Seat): Seat = of.after(table.seats.size)
    fun toTheRight(of: Seat): Seat = of.after(table.seats.size, clockwise = false)

    val Thing.isEternal: Boolean get() = table.isEternal(this)
    val List<Thing>.nonEternal: List<Thing> get() = filterNot { it.isEternal }
    val Thing.isAttacked: Boolean get() = table.turn.foe == number

    /** Whether it lies there to be used at no other price than being turned sideways, or can be used at all. */
    val Thing.isTapped: Boolean get() = isPlayers || says { does -> does.abilities.any { it.how == How.TAPPED } || does.usesOf != null }
    val Thing.isPassive: Boolean get() = !says { does -> does.abilities.any { it.isUse } || does.usesOf != null }

    /** All that [aim] finds. */
    fun <T : Any> every(aim: Aim<T>): List<T> = aim.finds(this)

    /** As what a question may be answered with. */
    fun targets(aim: Aim<*>): List<Target> = aim.finds(this).map(::target)

    /** What [aim] finds that [target] stands for, or null once it is gone or no longer to be picked. */
    fun <T : Any> read(aim: Aim<T>, target: Target?): T? = aim.finds(this).firstOrNull { target(it) == target }

    fun target(of: Any): Target = when (of) {
        is Target -> of
        is Seat -> of.target
        is Thing -> of.target
        is Waiting -> Target.OfWaiting(of.number)
        is Copy -> Target.OfCard(of)
        is Stock -> Target.OfStock(of)
        is Int -> Target.OfNumber(of)
        is String -> Target.OfWord(of)
        is Pair<*, *> -> Target.OfBoth(target(checkNotNull(of.first)), target(checkNotNull(of.second)))
        else -> error("$of is nothing to aim at")
    }

    // What an event is about

    internal val rolled get() = event as? Event.Rolled
    internal val hurt get() = event as? Event.Hurt
    internal val died get() = event as? Event.Died

    val roller: Seat get() = checkNotNull(rolled).by
    val number: Int get() = checkNotNull(rolled).number
    val amount: Int get() = checkNotNull(hurt).amount

    /** The player that was hurt by this, and the one who used an item. */
    val victim: Seat get() = (checkNotNull(hurt).who as Target.OfPlayer).seat
    val user: Seat get() = (event as Event.Used).seat
    val killer: Seat? get() = died?.killer
    val dead: Seat get() = (checkNotNull(died).who as Target.OfPlayer).seat
    val looter: Seat get() = (event as Event.Looted).seat

    /** Who gained ¢ or a soul, and which monster an attack roll was at. */
    val gainer: Seat get() = (event as? Event.GainedSoul)?.seat ?: (event as Event.Gained).seat
    val fought: Thing? get() = rolled?.fight?.let(table::thing)

    /** The last two that [these] rolls of this turn counted as, where they are alike. */
    fun isPair(these: (Event.Rolled) -> Boolean): Boolean = table.turn.rolls.filter(these).takeLast(2).let { last -> last.size == 2 && last[0].number == last[1].number }

    /** The loot card that was played, or its copy, while it waits. */
    val playedLoot: Waiting.Loot? get() = (event as? Event.PlayedLoot)?.let { played -> table.stack.firstOrNull { it.number == played.waiting } as? Waiting.Loot }

    /** What is about to happen. */
    val coming: Waiting? get() = (event as? Event.AboutTo)?.let { about -> table.stack.firstOrNull { it.number == about.waiting } }
    val theRoll: Waiting.Roll get() = coming as Waiting.Roll
}

/** For what only an item can do, which a loot card used as one is not. */
val asAnItem: Scope.() -> Boolean = { self != null }

/** A moment for each number of a die. */
class Rolls(private val isNow: Scope.(Int) -> Boolean) {
    operator fun get(number: Int) = Moment { isNow(number) }
}
