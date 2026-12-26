package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** The decks, whose cards are bought, fought or drawn, or where all of that happens, which not every game has. */
enum class Stock(val kind: Kind, val word: String, val back: Deck) {
    LOOT(Kind.LOOT, "loot", Deck.LOOT), TREASURE(Kind.TREASURE, "treasure", Deck.TREASURE), MONSTERS(Kind.MONSTER, "monster", Deck.MONSTER), ROOMS(Kind.ROOM, "room", Deck.ROOM)
}

/** A deck and its discard pile, the last of each on top. */
@Serializable
data class Pile(val deck: List<Copy>, val discard: List<Copy> = emptyList())

/** What a player has but for the [things][Thing] before them, of which their character has their health. */
@Serializable
data class Player(
    val cents: Int = 0,
    val hand: List<Copy> = emptyList(),
    val isDead: Boolean = false,
    /** Loot cards played this turn, without turning their character sideways. */
    val played: Int = 0,
    val skips: Int = 0,
    val extraTurns: Int = 0,
    /** Whether they played any loot card this turn, or used any ability. */
    val hasPlayed: Boolean = false,
    val hasUsed: Boolean = false,
)

/** Where a [Thing] lies. */
@Serializable
sealed interface Spot {
    /** Whose it is, if anyone's. */
    val seat: Seat? get() = null

    /** With a player's character, items and curses. */
    @Serializable
    data class With(override val seat: Seat) : Spot

    @Serializable
    data class SoulOf(override val seat: Seat) : Spot

    /** In the shop, among the monsters or as the room, over whatever lay there. */
    @Serializable
    data class Slot(val stock: Stock, val number: Int) : Spot

    /** Out of play while something is made of it: a loot card being played, or a monster that is dying. */
    @Serializable
    data object Between : Spot

    /** A bonus soul nobody has won yet. */
    @Serializable
    data object Aside : Spot

    /** Out of play beneath the thing of that number, which keeps it. */
    @Serializable
    data class Under(val number: Int) : Spot
}

/** A card on the table. It has a new [number] each time it enters play, so what was aimed at it before finds it gone. */
@Serializable
data class Thing(
    val number: Int,
    val copy: Copy,
    val at: Spot,
    val isUsed: Boolean = false,
    val counters: Int = 0,
    /** Counters that are gold, which count as any other, and how often it has leveled up, which is no counter. */
    val gold: Int = 0,
    val levels: Int = 0,
    /** How far each of its goals has come. */
    val tally: List<Int> = emptyList(),
    val hurt: Int = 0,
    /** The most health it was last seen to have: when that falls, as much of what it is [hurt] goes with it. */
    val most: Int = 0,
    val timesHurt: Int = 0,
    val lastHit: Event.Hurt? = null,
    /** The card it has become a copy of, and those whose abilities it has besides its own. */
    val copying: Borrowed? = null,
    val gained: List<Borrowed> = emptyList(),
    /** Whether it has done this turn what it does but once in each. */
    val isDone: Boolean = false,
    /** Whether it lost all it could do, as The Bone does when it becomes a soul. */
    val isBlank: Boolean = false,
    /** Eden's, or one that is printed so. */
    val isMadeEternal: Boolean = false,
) {
    /** What it is, which whatever asks of it goes by. */
    val card: Card get() = copying?.card ?: copy.card

    /** All that says what it does. */
    val cards: List<Card> get() = if (gained.isEmpty()) listOf(card) else listOf(card) + gained.map { it.card }

    val isSoul: Boolean get() = at is Spot.SoulOf
    val isPlayers: Boolean get() = card.kind == Kind.CHARACTER

    /** How many of its goals are met, and whether it must stay till there are more. */
    val goalsMet: Int get() = card.does.goals?.run { each.zip(tally).count { (goal, now) -> now >= goal.first } } ?: 0
    val isStuck: Boolean get() = card.does.goals?.let { goalsMet < it.needed } == true

    inline fun says(what: (Does) -> Boolean): Boolean = cards.any { what(it.does) }

    /** Without what it was lent [until] now. */
    fun returned(until: Until): Thing = copy(copying = copying?.takeIf { it.until != until }, gained = gained.filter { it.until != until })
}

inline fun List<Thing>.anySays(what: (Does) -> Boolean): Boolean = any { it.says(what) }

/** What a thing has of another [card], and [until] when, or for good. */
@Serializable
data class Borrowed(val card: Card, val until: Until? = null)

enum class Until { TURN_ENDS, THEIR_TURN }

/** The last of them is once whoever's turn it is has left the room, or not. */
enum class Phase { START, LOOT, ACTION, END, ROOM }

/** An attack on the thing numbered [foe], which stands for the player whose character it is. */
@Serializable
data class Fight(
    val foe: Int,
    /** The number that hits a player. */
    val dice: Int = 0,
    /** Who else rolls after each attack roll of whoever's turn it is, and who still has to after the last one. */
    val helpers: List<Seat> = emptyList(),
    val toRoll: List<Seat> = emptyList(),
    /** Who has the rewards of a kill too. */
    val sharers: List<Seat> = emptyList(),
    /** Whether it is over once its last roll has hurt whom it hurts. */
    val isEnding: Boolean = false,
)

@Serializable
data class Turn(
    val seat: Seat,
    val phase: Phase = Phase.START,
    val attacks: Int = 0,
    val deckAttacks: Int = 0,
    val bought: Int = 0,
    /** Whether any of that came from the shop. */
    val hasShopped: Boolean = false,
    val hasMonsterDied: Boolean = false,
    /** The dice that have counted, the last one last. */
    val rolls: List<Event.Rolled> = emptyList(),
    /** What goes on, and the number of all that was attacked. */
    val fight: Fight? = null,
    val attacked: Set<Int> = emptySet(),
    /** More than a turn has. */
    val moreDeckAttacks: Int = 0,
    /** Attacks that must be made before anything is bought or the turn ends, of them so many on the deck, and one on any of each of these monsters. */
    val owed: Int = 0,
    val owedToDeck: Int = 0,
    val owedTo: List<Set<Int>> = emptyList(),
) {
    val foe: Int? get() = fight?.foe
}

/** As many as anyone likes, as with a Box. */
const val ANY = 1_000

/**
 * What lasts a while without a card for it: so much [more] of a number, or what a card's [part] says as if that were a card in play. It is
 * [about] whom or what it was aimed at, ends with the turn unless [outlastsTurn], and is gone once used if [isOnce].
 */
@Serializable
data class Lasting(
    val cause: Cause,
    val about: Target? = null,
    val what: Stat? = null,
    val more: Int = 0,
    val isOnce: Boolean = false,
    val outlastsTurn: Boolean = false,
)

/**
 * All of a game between two moves. It is plain data, with no function in it: what waits to happen is told by a [Part] of a card. So a saved
 * game is known to be the same by its text.
 */
@Serializable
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
    /** How often each part of a thing went off since nothing last waited, for cards that set each other off to come to an end. */
    val rounds: Map<Pair<Int?, Part?>, Int> = emptyMap(),
    val lasting: List<Lasting> = emptyList(),
    val window: Window? = null,
    val asked: Asked? = null,
    /** How it starts, until everyone has a character and it is known who begins. */
    val opening: Opening? = null,
    /** Whether everyone is to have seen what just happened before the next does. */
    val isShowing: Boolean = false,
    /** The characters nobody has. */
    val outside: List<Card> = emptyList(),
    /** The number of the soul that someone just won, for everyone to see before anything else happens. */
    val won: Int? = null,
    /** Who lets things go. */
    val letting: Set<Seat> = emptySet(),
    /** The next number for whatever needs one of its own. */
    val born: Int = 1,
    val winners: Set<Seat> = emptySet(),
    /** Whether all in the shop is discarded as a boss is killed. */
    val wipesShop: Boolean = false,
) {
    val active: Seat get() = turn.seat

    /** Everyone in turn from [seat]. */
    fun around(seat: Seat = active): List<Seat> = List(seats.size) { seat.after(seats.size, steps = it) }

    operator fun get(seat: Seat): Player = seats[seat.index]

    fun thing(number: Int): Thing? = things.firstOrNull { it.number == number }

    /** Those that are in play in [stock]'s slots: only the last to come into each. */
    fun inSlots(stock: Stock): List<Thing> = (0 until (slots[stock] ?: 0)).mapNotNull { slot -> things.lastOrNull { it.at == Spot.Slot(stock, slot) } }

    // Asked for many times for each view, so each is worked out once
    val monsters: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { inSlots(Stock.MONSTERS) }
    val shop: List<Thing> get() = inSlots(Stock.TREASURE)
    val rooms: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { inSlots(Stock.ROOMS) }

    /** The character, items and curses of [seat], and its items alone. */
    fun things(seat: Seat): List<Thing> = things.filter { it.at == Spot.With(seat) }
    fun items(seat: Seat): List<Thing> = things(seat).filter { it.card.kind != Kind.CHARACTER && !it.card.isCurse }
    fun character(seat: Seat): Thing = things(seat).first { it.card.kind == Kind.CHARACTER }
    fun souls(seat: Seat): List<Thing> = things.filter { it.at == Spot.SoulOf(seat) }

    /** What their souls come to, that of a character who is one among them. */
    fun score(seat: Seat): Int = things.filter { it.at.seat == seat && (it.isSoul || it.card.kind == Kind.CHARACTER) }.sumOf { it.card.souls }

    /** What anyone may read and what it does counts: not what is covered, for sale or out of play. */
    val inPlay: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val open = (monsters + rooms).map { it.number }.toSet()

        things.filter { it.at is Spot.With || it.number in open || it.at is Spot.SoulOf && !it.isBlank && it.card.kind !in WON }
    }

    /** All but players that can be hurt: the monsters, and what else has health. */
    val bodies: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { monsters + inPlay.filter { it.card.health > 0 && !it.isPlayers && it.card.kind != Kind.MONSTER } }

    /** What is under attack, unless it is dead or gone. */
    val foe: Thing? get() = turn.foe?.let(::thing)?.takeIf { if (it.isPlayers) !this[holder(it)].isDead else it in bodies }

    /** Those of them that change a number for as long as they are there. */
    private val changing: List<Thing> by lazy(LazyThreadSafetyMode.PUBLICATION) { inPlay.filter { thing -> thing.says { it.always.isNotEmpty() } } }

    /** Whom what [thing] says calls "you": whoever has it, and of a monster or a room whoever's turn it is. */
    fun holder(thing: Thing): Seat = thing.at.seat ?: active

    /** What [thing] goes by, on behalf of its holder, as [event] happens if one does. */
    fun scopeOf(thing: Thing, event: Event? = null) = Scope(this, Cause(holder(thing), thing.number, event = event))

    /** The next player after [seat] with an item that does [what]. */
    fun nextWith(seat: Seat, what: (Does) -> Boolean): Seat? = around(seat).drop(1).firstOrNull { items(it).anySays(what) }

    fun isEternal(thing: Thing) = thing.isMadeEternal && !thing.isBlank && thing.copying == null || lasting(Stat.ETERNAL, thing.target).isNotEmpty()

    /** What was done before for [stat] of [of] to be another, the last of it last. */
    fun lasting(stat: Stat, of: Target): List<Lasting> = lasting.filter { it.what == stat && it.about == of }

    /** What Magic Marker changed of the card in play numbered [source]. */
    fun marks(source: Int?): List<Lasting> = source?.let { lasting(Stat.MARKED, Target.OfThing(it)) }.orEmpty()

    /** The number that [stat] of [of] comes to, with all that adds to it. */
    fun sum(stat: Stat, of: Target): Int = adding(stat, of).sumOf { it.second }

    /** Each card that adds to [stat] of [of], and how much. */
    fun adding(stat: Stat, of: Target): List<Pair<Card?, Int>> =
        (changing.flatMap { thing -> scopeOf(thing).run { thing.cards.flatMap { card -> card.does.always.filter { it.stat == stat }.map { card to it.more(this, of) } } } } +
            lasting(stat, of).map { it.cause.part?.card to it.more }).filter { it.second != 0 }

    fun mostHealth(of: Target): Int = card(of).health + sum(Stat.HEALTH, of)

    fun health(of: Target): Int = (mostHealth(of) - (body(of)?.hurt ?: 0)).coerceAtLeast(0)
    fun attack(of: Target): Int = lasting(Stat.ATTACK_IS, of).lastOrNull()?.more ?: (card(of).attack + sum(Stat.ATTACK, of)).coerceAtLeast(0)

    /** What it takes to hit [body], which for a player is up to what has them be attacked. */
    fun dice(body: Thing): Int {
        val printed = if (body.isPlayers) turn.fight?.dice ?: 0 else body.card.dice + sum(Stat.DICE, body.target)

        return (printed + if (body.number == turn.foe) sum(Stat.FOUGHT_DICE, active.target) else 0).coerceIn(Die.faces)
    }

    /** What has the health and the numbers of [of], as their character has a player's, unless it is gone. */
    fun body(of: Target): Thing? = when (of) {
        is Target.OfPlayer -> character(of.seat)
        is Target.OfThing -> thing(of.number)
        else -> null
    }

    private fun card(of: Target): Card = checkNotNull(body(of)) { "$of is gone" }.card

    fun with(seat: Seat, change: Player.() -> Player): Table = copy(seats = seats.with(seat, this[seat].change()))
    fun with(number: Int, change: Thing.() -> Thing): Table = copy(things = things.map { if (it.number == number) it.change() else it })
    fun with(of: Target, change: Thing.() -> Thing): Table = body(of)?.let { with(it.number, change) } ?: this
    /** With so many ¢ given to someone, which is no gain. */
    fun given(cents: Int, from: Seat, to: Seat): Table = with(from) { copy(this.cents - cents) }.with(to) { copy(this.cents + cents) }.happens(Event.Gave(cents))

    fun with(stock: Stock, change: Pile.() -> Pile): Table = copy(piles = piles + (stock to piles.getValue(stock).change()))
    fun asSoul(number: Int, seat: Seat, change: Thing.() -> Thing = { this }): Table = with(number) { copy(at = Spot.SoulOf(seat)).change() }.copy(won = number)

    /** Once everyone has seen what was shown. */
    fun sawIt(): Table = copy(isShowing = false, won = null)

    fun without(number: Int): Table = copy(things = things.filter { it.number != number })

    /** Puts [copy] into play at [at], and tells of it. */
    fun placed(copy: Copy, at: Spot, change: Thing.() -> Thing = { this }): Pair<Thing, Table> {
        val does = copy.card.does
        val thing = Thing(born, copy, at, isUsed = does.startsUsed, counters = does.startsWithCounters, most = copy.card.health, isMadeEternal = copy.card.isEternal).change()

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

    fun thrown(): Pair<Int, Table> = random { Die.faces.random(it) }

    fun <T> random(of: (Random) -> T): Pair<T, Table> = Random(seed).let { random -> of(random) to copy(seed = random.nextLong()) }

    companion object {
        const val PRICE = 10

        /** The most cards a hand may keep. */
        const val HAND = 10
        const val SOULS = 4

        /** What does nothing any more once it is someone's soul. */
        private val WON = setOf(Kind.MONSTER, Kind.SOUL, Kind.ROOM)

        /** How often cards that nobody can stop set each other off. */
        const val ROUNDS = 10
    }
}

val Thing.target: Target.OfThing get() = Target.OfThing(number)

/** Whom an attack on it is on: the player, where it is their character. */
val Thing.foeTarget: Target get() = at.seat?.takeIf { isPlayers }?.target ?: target
val Seat.target: Target.OfPlayer get() = Target.OfPlayer(this)

/** What something may be aimed at, or a question answered with. */
@Serializable
sealed interface Target {
    /** Both where it is two, or else it alone. */
    val each: List<Target> get() = listOf(this)

    @Serializable
    data class OfPlayer(val seat: Seat) : Target
    @Serializable
    data class OfThing(val number: Int) : Target

    /** Something that waits on the stack. */
    @Serializable
    data class OfWaiting(val number: Int) : Target

    /** A card out of play: in a hand or a discard, or one that is being looked at. */
    @Serializable
    data class OfCard(val copy: Copy) : Target
    @Serializable
    data class OfStock(val stock: Stock) : Target
    @Serializable
    data class OfNumber(val number: Int) : Target
    @Serializable
    data class OfWord(val word: String) : Target

    /** Two of them, picked one after the other. */
    @Serializable
    data class OfBoth(val one: Target, val other: Target) : Target {
        override val each get() = listOf(one, other)
    }
}

/** What can be more or less for a while. */
enum class Stat { HEALTH, ATTACK, DICE, ATTACK_ROLL, ROLL, LOOT_PLAYS, ATTACKS, PURCHASES, LOOT_STEP, DISCOUNT,

    /** What an attack is, whatever would add to it. */
    ATTACK_IS,

    /** What it takes to hit a monster that a player attacks. */
    FOUGHT_DICE,

    /** How much of the next damage is prevented. */
    SHIELD,

    /** Whether loot comes from the top of the discard. */
    LOOT_FROM_DISCARD,

    /** How many dice are thrown for the next roll, for whoever did this to pick from. */
    DICE_TO_PICK,

    /** Whether only whoever did this may play or use anything. */
    SILENCE,

    /** What it takes to hit a player in an attack that is yet to come, and whether they roll in it too. */
    ATTACKED_AT,
    HELPS,

    /** Whether a player who dies gives an item to whoever's turn it is instead of having it destroyed. */
    GIVES_ITEM,

    /** What a player pays each of the others to attack, and whether only one of their items turns upright as their turn starts. */
    ATTACK_TAX,
    RECHARGES_ONE,

    /** How many times the rewards are doubled, and how much less is paid to use an item. */
    REWARDS,
    USE_DISCOUNT,
    ETERNAL,

    /** A number of a card that is another. */
    MARKED,
}
