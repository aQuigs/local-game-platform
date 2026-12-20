package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** The three decks, whose cards are bought, fought or drawn. */
enum class Stock(val kind: Kind) { LOOT(Kind.LOOT), TREASURE(Kind.TREASURE), MONSTERS(Kind.MONSTER) }

/** A deck and its discard pile, the last of each on top. */
data class Pile(val deck: List<Copy>, val discard: List<Copy> = emptyList())

data class Player(
    val cents: Int = 0,
    val hand: List<Copy> = emptyList(),
    val hurt: Int = 0,
    /** The most health they were last seen to have: when that falls, as much of what they are [hurt] goes with it. */
    val most: Int = 0,
    val isDead: Boolean = false,
    val timesHurt: Int = 0,
    val lastHit: Event.Hurt? = null,
    /** Loot cards played this turn, without turning their character sideways. */
    val played: Int = 0,
    val skips: Int = 0,
    val extraTurns: Int = 0,
)

/** Where a [Thing] lies. */
sealed interface Spot {
    /** With a player's character, items and curses. */
    data class With(val seat: Seat) : Spot

    data class SoulOf(val seat: Seat) : Spot

    /** In the shop or among the monsters, over whatever lay there. */
    data class Slot(val stock: Stock, val number: Int) : Spot

    /** Out of play while something is made of it: a loot card being played, or a monster that is dying. */
    data object Between : Spot

    /** A bonus soul nobody has won yet. */
    data object Aside : Spot
}

/** A card on the table. It has a new [number] each time it enters play, so what was aimed at it before finds it gone. */
data class Thing(
    val number: Int,
    val copy: Copy,
    val at: Spot,
    val isUsed: Boolean = false,
    val counters: Int = 0,
    val hurt: Int = 0,
    val most: Int = 0,
    val timesHurt: Int = 0,
    val lastHit: Event.Hurt? = null,
    /** The card it has become a copy of, and whether only for this turn. */
    val copying: Card? = null,
    val copiesTonight: Boolean = false,
    /** Whether it lost all it could do, as The Bone does when it becomes a soul. */
    val isBlank: Boolean = false,
    /** Eden's, or one that is printed so. */
    val isMadeEternal: Boolean = false,
) {
    /** What it is, which whatever asks of it goes by. */
    val card: Card get() = copying ?: copy.card

    val seat: Seat? get() = (at as? Spot.With)?.seat
    val isSoul: Boolean get() = at is Spot.SoulOf
}

enum class Phase { START, ACTION, END, OVER }

/** An attack on the monster numbered [monster]. */
data class Fight(val monster: Int)

data class Turn(
    val seat: Seat,
    val phase: Phase = Phase.START,
    val attacks: Int = 0,
    val deckAttacks: Int = 0,
    val bought: Int = 0,
    val attackRolls: Int = 0,
    val fight: Fight? = null,
    /** More than a turn has, till it ends. */
    val moreAttacks: Int = 0,
    val moreDeckAttacks: Int = 0,
    /** Attacks that must be made before anything is bought or the turn ends, of them so many on the deck, and on which monster. */
    val owed: Int = 0,
    val owedToDeck: Int = 0,
    val owedTo: Int? = null,
)

/** As many as anyone likes, as with a Box. */
const val ANY = 1_000

/**
 * What lasts a while without a card for it: so much [more] of a number, a shield, or what a card's [part] says as if that were a card in play. It is
 * [about] whom or what it was aimed at, ends with the turn unless [outlastsTurn], and is gone once used if [isOnce].
 */
data class Lasting(
    val cause: Cause,
    val about: Target? = null,
    val what: Stat? = null,
    val more: Int = 0,
    val shield: Shield? = null,
    val isOnce: Boolean = false,
    val outlastsTurn: Boolean = false,
)

/** Prevents [points] of damage as it comes, or up to so much [ofOneHit], or all of one hit but [allBut]. */
data class Shield(val points: Int = 0, val ofOneHit: Int = 0, val allBut: Int? = null)

/**
 * All of a game between two moves. It is plain data, with no function in it: what waits to happen is told by a [Part] of a card. So a saved
 * game is known to be the same by its text.
 */
data class Table(
    val seats: List<Player>,
    val things: List<Thing>,
    val piles: Map<Stock, Pile>,
    val slots: Map<Stock, Int>,
    val turn: Turn,
    /** Feeds the next die and shuffle. */
    val seed: Long,
    /** How long there is to respond to something, or as long as anyone likes. */
    val seconds: Int? = null,
    /** What waits to happen, the last of it next. */
    val stack: List<Waiting> = emptyList(),
    /** What has gone off, and is yet to go on the stack. */
    val due: List<Due> = emptyList(),
    val lasting: List<Lasting> = emptyList(),
    val window: Window? = null,
    val asked: Asked? = null,
    /** How it starts, until everyone has a character and it is known who begins. */
    val opening: Opening? = null,
    /** Whether everyone is to have seen what just happened before the next does. */
    val isShowing: Boolean = false,
    /** The number of the soul that someone just won, for everyone to see before anything else happens. */
    val won: Int? = null,
    /** Who lets things go, and who has left the table. */
    val letting: Set<Seat> = emptySet(),
    val away: Set<Seat> = emptySet(),
    /** The next number for whatever needs one of its own. */
    val born: Int = 1,
    val winners: Set<Seat> = emptySet(),
) {
    val active: Seat get() = turn.seat

    /** Everyone in turn from [seat]. */
    fun around(seat: Seat = active): List<Seat> = List(seats.size) { seat.after(seats.size, steps = it) }

    operator fun get(seat: Seat): Player = seats[seat.index]

    fun thing(number: Int): Thing? = things.firstOrNull { it.number == number }

    /** Those that are in play in [stock]'s slots: only the last to come into each. */
    fun inSlots(stock: Stock): List<Thing> = (0 until slots.getValue(stock)).mapNotNull { slot -> things.lastOrNull { it.at == Spot.Slot(stock, slot) } }

    // Asked for many times for each view, so each is worked out once
    val monsters: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { inSlots(Stock.MONSTERS) }
    val shop: List<Thing> get() = inSlots(Stock.TREASURE)

    /** The character, items and curses of [seat], and its items alone. */
    fun things(seat: Seat): List<Thing> = things.filter { it.at == Spot.With(seat) }
    fun items(seat: Seat): List<Thing> = things(seat).filter { it.card.kind != Kind.CHARACTER && !it.card.isCurse }
    fun character(seat: Seat): Thing = things(seat).first { it.card.kind == Kind.CHARACTER }
    fun souls(seat: Seat): List<Thing> = things.filter { it.at == Spot.SoulOf(seat) }
    fun score(seat: Seat): Int = souls(seat).sumOf { it.card.souls }

    /** What anyone may read and what it does counts: not what is covered, for sale or out of play. */
    val inPlay: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val fought = monsters.map { it.number }.toSet()

        things.filter { it.at is Spot.With || it.number in fought || it.at is Spot.SoulOf && !it.isBlank && it.card.kind != Kind.MONSTER && it.card.kind != Kind.SOUL }
    }

    /** Those of them that change a number for as long as they are there. */
    private val changing: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { inPlay.filter { it.card.does.always.isNotEmpty() } }

    /** Whom what [thing] says calls "you": whoever has it, and of a monster whoever's turn it is. */
    fun holder(thing: Thing): Seat = when (val at = thing.at) {
        is Spot.With -> at.seat
        is Spot.SoulOf -> at.seat
        else -> active
    }

    fun isEternal(thing: Thing) = thing.isMadeEternal && !thing.isBlank && thing.copying == null

    /** The number that [stat] of [of] comes to, with all that adds to it. */
    fun sum(stat: Stat, of: Target): Int =
        changing.sumOf { thing -> thing.card.does.always.filter { it.stat == stat }.sumOf { always -> Scope(this, Cause(holder(thing), thing.number)).run { if (always.isOf(this, of)) always.more else 0 } } } +
            lasting.filter { it.what == stat && it.about == of }.sumOf { it.more }

    fun mostHealth(of: Target): Int = card(of).health + sum(Stat.HEALTH, of)

    fun hurt(of: Target): Int = when (of) {
        is Target.OfPlayer -> this[of.seat].hurt
        is Target.OfThing -> thing(of.number)?.hurt ?: 0
        else -> 0
    }

    fun health(of: Target): Int = (mostHealth(of) - hurt(of)).coerceAtLeast(0)
    fun attack(of: Target): Int = (card(of).attack + sum(Stat.ATTACK, of)).coerceAtLeast(0)
    fun dice(monster: Thing): Int = (monster.card.dice + sum(Stat.DICE, monster.target)).coerceIn(1, 6)

    /** Whose numbers it goes by: a player's are their character's. */
    private fun card(of: Target): Card = when (of) {
        is Target.OfPlayer -> character(of.seat).card
        is Target.OfThing -> checkNotNull(thing(of.number)) { "$of is gone" }.card
        else -> error("$of has no health")
    }

    fun with(seat: Seat, change: Player.() -> Player): Table = copy(seats = seats.with(seat, this[seat].change()))
    fun with(number: Int, change: Thing.() -> Thing): Table = copy(things = things.map { if (it.number == number) it.change() else it })
    fun with(stock: Stock, change: Pile.() -> Pile): Table = copy(piles = piles + (stock to piles.getValue(stock).change()))
    fun asSoul(number: Int, seat: Seat, change: Thing.() -> Thing = { this }): Table = with(number) { copy(at = Spot.SoulOf(seat)).change() }.copy(won = number)

    /** Once everyone has seen what was shown. */
    fun sawIt(): Table = copy(isShowing = false, won = null)

    fun without(number: Int): Table = copy(things = things.filter { it.number != number })

    /** Puts [copy] into play at [at], and tells of it. */
    fun placed(copy: Copy, at: Spot, change: Thing.() -> Thing = { this }): Pair<Thing, Table> {
        val does = copy.card.does
        val thing = Thing(born, copy, at, isUsed = does.startsUsed, counters = does.startsWithCounters, most = copy.card.health, isMadeEternal = copy.card.kind in setOf(Kind.CHARACTER, Kind.STARTING)).change()

        return thing to copy(things = things + thing, born = born + 1)
    }

    /** The top [many] cards of [stock], the first drawn first, or as many as there are, and the table without them. A deck that runs out is made anew at once. */
    fun drawn(stock: Stock, many: Int): Pair<List<Copy>, Table> {
        val cards = mutableListOf<Copy>()
        var table = refilled(stock)

        while (cards.size < many) {
            cards += table.piles.getValue(stock).deck.lastOrNull() ?: break
            table = table.with(stock) { copy(deck = deck.dropLast(1)) }.refilled(stock)
        }

        return cards to table
    }

    private fun refilled(stock: Stock): Table {
        val (deck, discard) = piles.getValue(stock)
        if (deck.isNotEmpty() || discard.isEmpty()) return this

        return shuffled(discard).let { (cards, table) -> table.with(stock) { Pile(cards) } }
    }

    fun <T> shuffled(of: List<T>): Pair<List<T>, Table> = random { of.shuffled(it) }

    fun <T> random(of: (Random) -> T): Pair<T, Table> = Random(seed).let { random -> of(random) to copy(seed = random.nextLong()) }

    companion object {
        const val PRICE = 10

        /** The most cards a hand may keep. */
        const val HAND = 10
        const val SOULS = 4
    }
}

val Thing.target: Target.OfThing get() = Target.OfThing(number)
val Seat.target: Target.OfPlayer get() = Target.OfPlayer(this)

/** What something may be aimed at, or a question answered with. */
sealed interface Target {
    data class OfPlayer(val seat: Seat) : Target
    data class OfThing(val number: Int) : Target

    /** Something that waits on the stack. */
    data class OfWaiting(val number: Int) : Target

    /** A card out of play: in a hand or a discard, or one that is being looked at. */
    data class OfCard(val copy: Copy) : Target
    data class OfStock(val stock: Stock) : Target
    data class OfNumber(val number: Int) : Target
    data class OfWord(val word: String) : Target

    /** Two of them, picked one after the other. */
    data class OfBoth(val one: Target, val other: Target) : Target
}

/** What can be more or less for a while. */
enum class Stat { HEALTH, ATTACK, DICE, ATTACK_ROLL, ROLL, LOOT_PLAYS, ATTACKS, PURCHASES, LOOT_STEP, DISCOUNT,

    /** Whether loot comes from the top of the discard. */
    LOOT_FROM_DISCARD,
}
