package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import kotlinx.serialization.Serializable

/** The ranks of the pack, high to low. */
internal val ranks = listOf(Rank.ACE, Rank.TEN, Rank.KING, Rank.QUEEN, Rank.JACK, Rank.NINE)

/** The kinds of combinations. A card is part of one of each at most. */
enum class Kind { SEQUENCE, AROUND, PINOCHLE }

/** What scores for being held together, and what it is worth with one of each of its [cards] or two. */
internal data class Combination(val kind: Kind, val name: String, val worth: Int, val double: Int, val cards: List<Card>)

/** A [Combination] that a hand holds, once or doubled. */
@Serializable
data class Meld(val kind: Kind, val name: String, val points: Int, val cards: List<Card>)

/** Of each kind, those that take the most cards from the others first. */
internal fun combinations(trump: Suit): List<Combination> {
    fun marriage(name: String, suit: Suit, worth: Int) = Combination(Kind.SEQUENCE, name, worth, worth * 2, listOf(Rank.KING, Rank.QUEEN).map { Card(it, suit) })
    fun around(name: String, rank: Rank, worth: Int) = Combination(Kind.AROUND, name, worth, worth * 10, Suit.entries.map { Card(rank, it) })

    return listOf(Combination(Kind.SEQUENCE, "Run", 150, 1500, (ranks - Rank.NINE).map { Card(it, trump) }), marriage("Royal marriage", trump, 40)) +
        (Suit.entries - trump).map { marriage("Marriage", it, 20) } +
        Combination(Kind.SEQUENCE, "Nine of trump", 10, 20, listOf(Card(Rank.NINE, trump))) +
        listOf(around("Aces", Rank.ACE, 100), around("Kings", Rank.KING, 80), around("Queens", Rank.QUEEN, 60), around("Jacks", Rank.JACK, 40)) +
        Combination(Kind.PINOCHLE, "Pinochle", 40, 300, listOf(Card(Rank.QUEEN, Suit.SPADES), Card(Rank.JACK, Suit.DIAMONDS)))
}

/** All that [hand] scores before the first trick. */
internal fun melds(hand: List<Card>, trump: Suit): List<Meld> {
    val left = Kind.entries.associateWith { hand.toMutableList() }

    return combinations(trump).mapNotNull { (kind, name, worth, double, cards) ->
        when (cards.minOf { card -> left.getValue(kind).count { it == card } }) {
            0 -> null
            1 -> Meld(kind, name, worth, cards)
            else -> Meld(kind, "Double ${name.lowercase()}", double, cards + cards)
        }?.also { meld -> meld.cards.forEach(left.getValue(kind)::remove) }
    }
}

internal val List<Meld>.points: Int get() = sumOf { it.points }

/** Cards laid on the table together, and all the [melds] that these complete. */
internal class Spread(val melds: List<Meld>, val cards: List<Card>)

/** How these lie on the table: each with those of its cards that none of another kind has laid before it, or where that is one card or none, with the last that has some of it. */
internal fun List<Meld>.spreads(): List<Spread> = groupBy { it.kind }.values.fold(emptyList()) { before, alike ->
    val there = before.flatMap { it.cards }.toMutableList()

    alike.fold(before) { laid, meld ->
        val added = meld.cards.filterNot(there::remove)
        val joined = laid.lastOrNull { spread -> added.size < 2 && spread.cards.any { it in meld.cards } }

        if (joined == null) laid + Spread(listOf(meld), added) else laid.map { if (it == joined) Spread(it.melds + meld, it.cards + added) else it }
    }
}
