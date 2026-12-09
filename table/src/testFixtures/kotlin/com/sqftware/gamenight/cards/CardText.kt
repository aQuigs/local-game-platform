package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit

/**
 * Cards written as a test reads them: a rank and a suit letter each, as in `cards("10H KS 2C")`, bottom of the pile first.
 * `*H` is the red joker and `*S` the black.
 */
fun cards(text: String): List<Card> = text.split(" ").filter { it.isNotEmpty() }.map(::card)

fun card(text: String): Card {
    val rank = Rank.entries.single { it.symbol == text.dropLast(1).replace('*', '★') }
    val suit = Suit.entries.single { it.name.first() == text.last() }

    return Card(rank, suit)
}
