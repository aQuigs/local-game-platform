package com.sqftware.gamenight.cards

import kotlinx.serialization.Serializable

enum class Suit(val symbol: Char) {
    CLUBS('♣'),
    DIAMONDS('♦'),
    HEARTS('♥'),
    SPADES('♠'),
    ;

    val isRed: Boolean get() = this == DIAMONDS || this == HEARTS

    /** As a player says it. */
    val word = name.lowercase().replaceFirstChar(Char::titlecase)
}

/** From low to high with aces high, the commonest order; a game that ranks cards another way brings its own. */
enum class Rank(val symbol: String) {
    TWO("2"),
    THREE("3"),
    FOUR("4"),
    FIVE("5"),
    SIX("6"),
    SEVEN("7"),
    EIGHT("8"),
    NINE("9"),
    TEN("10"),
    JACK("J"),
    QUEEN("Q"),
    KING("K"),
    ACE("A"),
    ;

    /** Its number in a game where aces are low: from 1 for an ace to 13 for a king. */
    val aceLow: Int get() = (ordinal + 1) % 13 + 1

    /** Up to four cards of this rank as a player says it: "no 8s", "an 8", "a king", "two aces". */
    fun counted(count: Int): String {
        val word = if (this > TEN) name.lowercase() else symbol

        return when (count) {
            1 -> if (this == EIGHT || this == ACE) "an $word" else "a $word"
            else -> "${listOf("no", "one", "two", "three", "four")[count]} ${word}s"
        }
    }
}

@Serializable
data class Card(val rank: Rank, val suit: Suit) {
    override fun toString() = "${rank.symbol}${suit.symbol}"
}

fun standardDeck(): List<Card> = Suit.entries.flatMap { suit -> Rank.entries.map { Card(it, suit) } }

/** Shares out every card among [hands], one at a time and in turn, so that the first few may get one more than the rest. */
fun List<Card>.dealtOut(hands: Int): List<List<Card>> = List(hands) { hand -> filterIndexed { position, _ -> position % hands == hand } }
