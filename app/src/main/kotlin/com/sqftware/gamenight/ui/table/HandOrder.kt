package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.platform.KeyValueStore
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit

/** Black and red by turns, so that where one suit ends and the next begins can be seen. */
private val SUITS = listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES, Suit.HEARTS)

/** What a hand is sorted by. */
enum class HandOrder {
    RANK,
    SUIT,
    ;

    val other: HandOrder get() = if (this == RANK) SUIT else RANK

    fun comparator(acesLow: Boolean): Comparator<Card?> {
        fun height(card: Card?) = card?.rank?.let { if (acesLow && it == Rank.ACE) -1 else it.ordinal }

        return if (this == RANK) compareBy(::height, { it?.suit }) else compareBy({ it?.isJoker }, { SUITS.indexOf(it?.suit) }, ::height)
    }
}

/** What a hand of each game was last sorted by on this device. */
class HandOrders(private val store: KeyValueStore) {
    operator fun get(game: String): HandOrder = HandOrder.entries.firstOrNull { it.name == store[game] } ?: HandOrder.RANK

    operator fun set(game: String, order: HandOrder) {
        store[game] = order.name
    }
}
