package com.sqftware.gamenight.games.munchkin

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

/** A card before a player. */
@Serializable
data class Laid(
    val copy: Copy,
    /** Whether an item is used where its player may, rather than only carried, when it lies sideways. */
    val isUsed: Boolean = true,
    /** The Hireling or the Cheat! card, before the same player, that lets them carry and use it whatever else they have. */
    val by: Copy? = null,
) {
    val card: Card get() = copy.card
}

/** What a player sets out for themselves while the others play on. */
@Serializable
sealed interface Desk {
    val goods: Set<Copy> get() = emptySet()

    /** Items to sell for levels, from the hand too. */
    @Serializable
    data class Selling(override val goods: Set<Copy> = emptySet()) : Desk

    /** Items of their own and of another's, each to go to the other. Once it is [offered][isOffered] that one says yes or no. */
    @Serializable
    data class Trading(val with: Seat, override val goods: Set<Copy> = emptySet(), val isOffered: Boolean = false) : Desk

    /** Nothing yet, but someone to trade with. */
    @Serializable
    data object Pointing : Desk

    /** What they would help with a fight for. */
    @Serializable
    data class Pricing(val price: Price = Price(picksFirst = true)) : Desk {
        override val goods get() = price.items
    }

    /** The discards of one deck, for the Wand of Dowsing to find a card among. */
    @Serializable
    data class Browsing(val areDoors: Boolean) : Desk
}

@Serializable
data class Player(
    val level: Int = 1,
    /** Null until they have picked one. */
    val sex: Trait? = null,
    val hand: List<Copy> = emptyList(),
    val laid: List<Laid> = emptyList(),
    /** What they were just given, which they may lay down before the next door is opened, whoever's turn it is. */
    val fresh: Set<Copy> = emptySet(),
    val isDead: Boolean = false,
    /** Whether they have died since their last turn, and start the next with new cards. */
    val isReborn: Boolean = false,
    val desk: Desk? = null,
) {
    val cards: List<Copy> get() = hand + laid.map { it.copy }

    fun has(card: Card): Boolean = laid.any { it.card == card }

    /** Without [copy], wherever they have it, nor what goes with it: a Hireling takes his item along, and an item its Cheat! card, but not the other way around. */
    fun without(copy: Copy): Player {
        val gone = laid.firstOrNull { it.copy == copy }
        val with = laid.filter { it.by == copy && copy.card == Card.HIRELING }.map { it.copy } + listOfNotNull(gone?.by?.takeIf { it.card == Card.CHEAT })
        val left = laid.filter { it.copy != copy && it.copy !in with }.map { if (it.by == copy) it.copy(isUsed = false, by = null) else it }

        return copy(hand = hand - copy, laid = left, fresh = fresh - copy)
    }

    /** All that goes with [copy], itself too. */
    fun goingWith(copy: Copy): List<Copy> = cards - without(copy).cards.toSet()
}

/** How far a turn has come: whether its player has yet to kick open the door, may look for trouble or loot the room, or has only to end it. */
enum class Phase { BEFORE, AFTER, END }

@Serializable
data class Turn(
    val seat: Seat,
    val phase: Phase = Phase.BEFORE,
    /** Whether only looting is left to them, as after a Friendship Potion. */
    val onlyLoots: Boolean = false,
    /** Whether there was a fight in it, for whoever would mutilate the bodies. */
    val hasFought: Boolean = false,
    /** Whether a Halfling has sold an item for double. */
    val hasDoubled: Boolean = false,
    /** How many cards each has been given for having the lowest Level, which are to be as even as they can be. */
    val given: Map<Seat, Int> = emptyMap(),
)

/** A deck and its discards, the last of each on top. */
@Serializable
data class Stock(val deck: List<Copy>, val discard: List<Copy> = emptyList())

/** Before the first turn. Each player picks a sex, lays what they like, says they are [ready], and rolls the die, those with the highest again. */
@Serializable
data class Opening(val ready: Set<Seat> = emptySet(), val rolling: Set<Seat> = emptySet(), val rolls: Map<Seat, Int> = emptyMap())

/** What everyone reads of what was done last, by [seat] if by anyone. */
@Serializable
data class Told(val text: String, val seat: Seat? = null, val sound: Sound? = null)

/** The die as [seat] last threw it, each throw with a [number] of its own. */
@Serializable
data class Thrown(val seat: Seat, val face: Int, val number: Int)

/** All of a game between two moves. */
@Serializable
data class Table(
    val players: List<Player>,
    val doors: Stock,
    val treasures: Stock,
    val turn: Turn,
    /** Feeds the next die and shuffle. */
    val seed: Long,
    /** How long there is to respond to something, or as long as anyone likes. */
    val seconds: Int? = null,
    val listens: Boolean = false,
    val sharesWins: Boolean = false,
    val opening: Opening? = null,
    val fight: Fight? = null,
    /** What lies turned up in the middle for everyone to see, on its way to somewhere. */
    val shown: List<Copy> = emptyList(),
    val thrown: Thrown? = null,
    val asked: Asked? = null,
    val told: Told? = null,
    /** The next number for whatever needs one of its own. */
    val born: Int = 1,
    val winners: Set<Seat> = emptySet(),
) {
    val active: Seat get() = turn.seat

    operator fun get(seat: Seat): Player = players[seat.index]
    fun with(seat: Seat, change: Player.() -> Player): Table = copy(players = players.with(seat, this[seat].change()))

    /** Everyone in turn from [seat]. */
    fun around(seat: Seat = active): List<Seat> = List(players.size) { seat.after(players.size, steps = it) }

    fun others(seat: Seat): List<Seat> = around(seat).drop(1)

    fun isFighting(seat: Seat): Boolean = fight?.let { seat in it.fighters } == true

    fun stock(areDoors: Boolean): Stock = if (areDoors) doors else treasures

    /** Whoever has [copy], in hand or before them. */
    fun ownerOf(copy: Copy): Seat? = around().firstOrNull { copy in this[it].cards }

    /** Every card there is, each once. */
    val cards: List<Copy> get() = players.flatMap { it.cards } + listOf(doors, treasures).flatMap { it.deck + it.discard } + fight?.cards.orEmpty() + shown

    companion object {
        const val WINNING = 10
    }
}
