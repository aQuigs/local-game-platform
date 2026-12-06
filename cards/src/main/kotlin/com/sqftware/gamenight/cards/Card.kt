package com.sqftware.gamenight.cards

import kotlinx.serialization.Serializable

enum class Suit(val symbol: Char) {
    CLUBS('♣'),
    DIAMONDS('♦'),
    HEARTS('♥'),
    SPADES('♠'),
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
}

@Serializable
data class Card(val rank: Rank, val suit: Suit) {
    override fun toString() = "${rank.symbol}${suit.symbol}"
}

/** The 52 cards of one pack, in no useful order. */
fun standardDeck(): List<Card> = Suit.entries.flatMap { suit -> Rank.entries.map { Card(it, suit) } }
