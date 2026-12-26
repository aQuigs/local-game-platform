package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** All that a player has. The last of the [deck] and of the [discard] pile is on top. */
@Serializable
data class Player(
    /** In the order of [Card.IN_HAND]. */
    val hand: List<Card> = emptyList(),
    val deck: List<Card> = emptyList(),
    val discard: List<Card> = emptyList(),
    /** Turned up from the deck or set aside, before them for all to see. */
    val shown: List<Card> = emptyList(),
    val inPlay: List<Card> = emptyList(),
    val turns: Int = 0,
) {
    val cards: List<Card> get() = hand + deck + discard + shown + inPlay
    val points: Int get() = cards.sumOf { worth(it) }
    val treasures: List<Int> get() = inHand { it.isTreasure }

    /** Where in their hand lie the cards that [are] so. */
    fun inHand(are: (Card) -> Boolean = { true }): List<Int> = hand.indices.filter { are(hand[it]) }

    /** Whether it is all the same which of the cards [at] these places it is. */
    fun areAlike(at: List<Int>): Boolean = at.map(hand::get).distinct().size == 1

    /** What a card of theirs counts for. */
    fun worth(card: Card): Int = if (card == Card.GARDENS) cards.size / 10 else card.points

    companion object {
        const val COPPERS = 7
        const val ESTATES = 3
        const val HAND = 5
    }
}

@Serializable
data class Turn(
    val seat: Seat,
    val actions: Int = 1,
    val buys: Int = 1,
    val coins: Int = 0,
    /** Whether its player has said that they play no more Actions. */
    val hasGoneToBuy: Boolean = false,
    /** Whether they have bought, after which no Treasure is played. */
    val hasBought: Boolean = false,
    /** What the first Silver is to add, by the Merchants played before it. */
    val merchants: Int = 0,
)

/** What everyone reads of what was done last, by [seat]. */
@Serializable
data class Told(val text: String, val seat: Seat)

@Serializable
data class Realm(
    /** How many are left of each card, in the order that they lie in. */
    val supply: Map<Card, Int>,
    val players: List<Player>,
    val turn: Turn,
    val seed: Long,
    val trash: List<Card> = emptyList(),
    val asked: Asked? = null,
    val told: Told? = null,
    val isOver: Boolean = false,
) {
    operator fun get(seat: Seat): Player = players[seat.index]
    fun with(seat: Seat, change: Player.() -> Player): Realm = copy(players = players.with(seat, this[seat].change()))

    val current: Player get() = this[turn.seat]

    /** The others, in turn from the one whose turn it is. */
    val others: List<Seat> get() = (1 until players.size).map { turn.seat.after(players.size, steps = it) }

    val empties: Int get() = supply.values.count { it == 0 }

    /** Whether the game ends with this turn. */
    val isLast: Boolean get() = supply.getValue(Card.PROVINCE) == 0 || empties >= if (players.size > Card.PLAYERS_PER_COPY) 4 else 3

    /** What can be had for at most so much, the dearest last. */
    fun costingUpTo(coins: Int): List<Card> = supply.filter { (card, left) -> left > 0 && card.cost <= coins }.keys.sortedBy { it.cost }

    /** What [seat] is asked, if anything. */
    fun askOf(seat: Seat): Ask? = asked?.question?.asks?.get(seat)

    /** Whether the player whose turn it is has nothing left to do but buy, as without an Action that they can play. */
    val isBuying: Boolean get() = turn.hasGoneToBuy || turn.actions == 0 || current.hand.none { it.isAction }

    /** Whether all of it is done, with no buy left. */
    val isTurnDone: Boolean get() = asked == null && turn.buys == 0

    /** The Treasures that a buy is to lay down first: all in hand, if its player has laid none. */
    val toLay: List<Int> get() = if (turn.hasBought || current.inPlay.any { it.isTreasure }) emptyList() else current.treasures

    /** What so many Treasures from the hand come to. */
    fun coinsOf(treasures: List<Int>): Int = treasures.map(current.hand::get).let { cards -> cards.sumOf { it.coins } + if (Card.SILVER in cards) turn.merchants else 0 }

    /** The coins that a buy may cost. */
    val toSpend: Int get() = turn.coins + coinsOf(toLay)

    companion object {
        fun dealt(players: Int, kingdom: List<Card>, seed: Long): Realm {
            val random = Random(seed)
            val supply = (Card.entries.filter { it.isBasic } + kingdom.sorted()).associateWith { it.copies(players) }
            val own = List(Player.COPPERS) { Card.COPPER } + List(Player.ESTATES) { Card.ESTATE }
            val starting = seats(players).map { own.shuffled(random).run { Player(hand = takeLast(Player.HAND).sortedWith(Card.IN_HAND), deck = dropLast(Player.HAND)) } }

            return Realm(supply, starting, Turn(Seat(random.nextInt(players))), random.nextLong())
        }
    }
}

/** What the player whose turn it is may do. What leaves behind what they could still do comes first, as its button then does, clear of a slip. [Deed.PlaysTreasures] has all that they could play, of which they pick. */
internal fun Realm.deeds(): List<Deed> = when {
    !isBuying -> listOf(Deed.GoesToBuy) + current.inHand { it.isAction }.map(Deed::PlaysAction)
    else -> listOfNotNull(Deed.CleansUp, current.treasures.takeIf { it.isNotEmpty() && !turn.hasBought }?.let(Deed::PlaysTreasures)) +
        if (turn.buys > 0) costingUpTo(toSpend).map(Deed::Buys) else emptyList()
}
