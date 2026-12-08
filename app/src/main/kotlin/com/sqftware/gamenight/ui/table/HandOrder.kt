package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.Suit
import com.sqftware.gamenight.platform.KeyValueStore

/** Black and red by turns, so that where one suit ends and the next begins can be seen. */
private val SUITS = listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES, Suit.HEARTS)

/** What a hand is sorted by. */
enum class HandOrder(val comparator: Comparator<Card?>) {
    RANK(compareBy({ it?.rank }, { it?.suit })),
    SUIT(compareBy({ it?.isJoker }, { SUITS.indexOf(it?.suit) }, { it?.rank })),
    ;

    val other: HandOrder get() = if (this == RANK) SUIT else RANK
}

/** What a hand of each game was last sorted by on this device. */
class HandOrders(private val store: KeyValueStore) {
    operator fun get(game: String): HandOrder = HandOrder.entries.firstOrNull { it.name == store[game] } ?: HandOrder.RANK

    operator fun set(game: String, order: HandOrder) {
        store[game] = order.name
    }
}
