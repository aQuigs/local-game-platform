package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class Suit(val symbol: Char) {
    CLUBS('♣'),
    DIAMONDS('♦'),
    HEARTS('♥'),
    SPADES('♠'),
    ;

    val isRed: Boolean get() = this == DIAMONDS || this == HEARTS

    /** As a player says it. */
    val word = capitalized(name)
}

/** What some cards of a deck have in common, by which a player asks for them. */
@Serializable
sealed interface Group {
    val word: String

    /** As a player says it: "8s", "kings". */
    val plural: String get() = "${word}s"

    /** So many of them as a player says it: "no 8s", "an 8", "a king", "two aces", "6 kings". */
    fun counted(count: Int): String = when (count) {
        1 -> "${if (word.first() in "ao8") "an" else "a"} $word"
        else -> "${listOf("no", "one", "two", "three", "four").getOrNull(count) ?: count} $plural"
    }
}

/** From low to high with aces high, the commonest order; a game that ranks cards another way brings its own. */
enum class Rank(val symbol: String) : Group {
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

    /** It has no suit of its own: a joker's suit only says which of the two it is, the red one (hearts) or the black (spades). */
    JOKER("★"),
    ;

    /** Its number in a game where aces are low: from 1 for an ace to 13 for a king. A joker has none. */
    val aceLow: Int get() = if (this == JOKER) error("A joker has no number") else (ordinal + 1) % 13 + 1

    /** Its number in a game where they are high: up to 14 for an ace. */
    val aceHigh: Int get() = if (this == JOKER) error("A joker has no number") else ordinal + 2

    override val word get() = if (this > TEN) name.lowercase() else symbol

    companion object {
        val inSuit: List<Rank> = entries - JOKER
    }
}

@Serializable
@SerialName("card")
data class Card(val rank: Rank, val suit: Suit) : Piece {
    val isJoker: Boolean get() = rank == Rank.JOKER

    override fun toString() = if (isJoker) "${if (suit.isRed) "red" else "black"} joker" else "${rank.symbol}${suit.symbol}"
}
