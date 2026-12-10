package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.platform.KeyValueStore
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.Suit

/** Black and red by turns, so that where one suit ends and the next begins can be seen. */
private val SUITS = listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES, Suit.HEARTS)

private val Piece?.height: Int get() = when (this) {
    is Card -> rank.ordinal
    is ColorCard -> sign.ordinal * (ColorCard.numbers.last + 1) + number
    is Deed -> property.ordinal
    else -> -1
}

/** Those of no suit or color come last. */
private val Piece?.kind: Int get() = when (this) {
    is Card -> SUITS.indexOf(suit) + if (isJoker) SUITS.size else 0
    is ColorCard -> color?.ordinal ?: CardColor.entries.size
    else -> -1
}

/** What a hand is sorted by: how high its cards are, or their suits or colors. */
enum class HandOrder(val comparator: Comparator<Piece?>) {
    RANK(compareBy({ it.height }, { (it as? Card)?.suit?.ordinal ?: it.kind })),
    SUIT(compareBy({ it.kind }, { it.height })),
    ;

    val other: HandOrder get() = if (this == RANK) SUIT else RANK
}

/** Whether one order is any different from the other, as it is not for deeds. */
val List<Piece?>.haveOrders: Boolean get() = none { it is Deed }

/** What a hand of each game was last sorted by on this device. */
class HandOrders(private val store: KeyValueStore) {
    operator fun get(game: String): HandOrder = HandOrder.entries.firstOrNull { it.name == store[game] } ?: HandOrder.RANK

    operator fun set(game: String, order: HandOrder) {
        store[game] = order.name
    }
}
