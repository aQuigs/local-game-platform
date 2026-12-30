package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.platform.KeyValueStore
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.MahjongTile
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit

/** Black and red by turns, so that where one suit ends and the next begins can be seen. */
private val SUITS = listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES, Suit.HEARTS)

private fun Piece?.height(acesLow: Boolean, highToLow: List<Rank>): Int = when (this) {
    is Card -> if (acesLow && rank == Rank.ACE) -1 else if (highToLow.isEmpty()) rank.ordinal else -highToLow.indexOf(rank)
    is MahjongTile -> number
    else -> -1
}

/** Those of no suit come last. */
private val Piece?.kind: Int get() = when (this) {
    is Card -> SUITS.indexOf(suit) + if (isJoker) SUITS.size else 0
    is MahjongTile -> suit.ordinal
    else -> -1
}

/** Whether the orders of a hand differ, as they do not where its own player never sees it. */
internal val List<Piece?>.haveOrders get() = isEmpty() || any { it != null }

/** What a hand is sorted by: how high its cards are, or their suits or colors. */
enum class HandOrder {
    RANK,
    SUIT,
    ;

    val other: HandOrder get() = if (this == RANK) SUIT else RANK

    fun comparator(acesLow: Boolean, highToLow: List<Rank>): Comparator<Piece?> =
        if (this == RANK) compareBy({ it.height(acesLow, highToLow) }, { (it as? Card)?.suit?.ordinal ?: it.kind }) else compareBy({ it.kind }, { it.height(acesLow, highToLow) })
}

/** What a hand of each game was last sorted by on this device, if its player has ever said. */
class HandOrders(private val store: KeyValueStore) {
    val racks = Racks()
    val fresh = FreshHands()

    operator fun get(game: String): HandOrder? = HandOrder.entries.firstOrNull { it.name == store[game] }

    operator fun set(game: String, order: HandOrder) {
        store[game] = order.name
    }
}
