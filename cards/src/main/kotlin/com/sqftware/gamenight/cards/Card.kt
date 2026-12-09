package com.sqftware.gamenight.cards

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

    /** It has no suit of its own: a joker's suit only says which of the two it is, the red one (hearts) or the black (spades). */
    JOKER("★"),
    ;

    /** Its number in a game where aces are low: from 1 for an ace to 13 for a king. A joker has none. */
    val aceLow: Int get() = if (this == JOKER) error("A joker has no number") else (ordinal + 1) % 13 + 1

    private val word get() = if (this > TEN) name.lowercase() else symbol

    /** As a player says it: "8s", "kings". */
    val plural: String get() = "${word}s"

    /** Cards of this rank as a player says it: "no 8s", "an 8", "a king", "two aces", "6 kings". */
    fun counted(count: Int): String = when (count) {
        1 -> if (this == EIGHT || this == ACE) "an $word" else "a $word"
        else -> "${listOf("no", "one", "two", "three", "four").getOrNull(count) ?: count} $plural"
    }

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

fun standardDeck(): List<Card> = Suit.entries.flatMap { suit -> Rank.inSuit.map { Card(it, suit) } }

val twoJokers = listOf(Suit.HEARTS, Suit.SPADES).map { Card(Rank.JOKER, it) }

/** So many [decks] as one, each with its two [jokers] or without. */
fun pack(decks: Int = 1, jokers: Boolean = false): List<Card> = List(decks) { standardDeck() + if (jokers) twoJokers else emptyList() }.flatten()

/** The positions of the cards that make up whole sets of [size], each of cards that are alike [by] something. */
fun List<Card>.positionsInSets(size: Int, by: (Card) -> Any = Card::rank): List<Int> = indices.groupBy { by(this[it]) }.values.flatMap { it.take(it.size / size * size) }

fun List<Card>.positionsOf(rank: Rank): List<Int> = indices.filter { this[it].rank == rank }

/** Every choice of [count] of these, each in the order they are in. */
fun <T> List<T>.choose(count: Int): List<List<T>> =
    if (count == 0) listOf(emptyList()) else indices.flatMap { first -> drop(first + 1).choose(count - 1).map { listOf(this[first]) + it } }

/** Shares out every card among [hands], one at a time and in turn, so that the first few may get one more than the rest. */
fun List<Card>.dealtOut(hands: Int): List<List<Card>> = List(hands) { hand -> filterIndexed { position, _ -> position % hands == hand } }
