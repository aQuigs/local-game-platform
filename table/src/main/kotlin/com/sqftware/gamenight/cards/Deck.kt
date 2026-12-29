package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.numeral

fun standardDeck(): List<Card> = Suit.entries.flatMap { suit -> Rank.inSuit.map { Card(it, suit) } }

val twoJokers = listOf(Suit.HEARTS, Suit.SPADES).map { Card(Rank.JOKER, it) }

/** So many [decks] as one, each with its two [jokers] or without. */
fun pack(decks: Int = 1, jokers: Boolean = false): List<Card> = List(decks) { standardDeck() + if (jokers) twoJokers else emptyList() }.flatten()

/** For How to play, where all of so many [decks] is dealt out. */
fun dealtOutWhole(decks: Int) = "${if (decks == 1) "The whole pack is" else "${several(decks)} packs are"} dealt out face down, and nobody looks at their cards."

/** For How to play, after what is said before it, where so many [decks] make one. */
fun shuffledTogether(decks: Int) = if (decks == 1) "" else " ${several(decks)} packs are shuffled together."

private fun several(decks: Int) = capitalized(numeral(decks))

/** The house rule for how many decks a game is played with, where so many of them are [enoughFor] so many players, or one for 5, two for 10 and three for 16: up to as many as the fullest table needs. */
fun decksOption(key: String, enoughFor: (decks: Int) -> Int = { it * 16 / 3 }): RuleOption.Pick {
    val most = generateSequence(1) { it + 1 }.first { enoughFor(it) >= MOST_SEATED }

    return RuleOption.Pick(key, "Decks", choices = (1..most).toList(), default = 1, most = (1 until most).associateWith(enoughFor))
}

/** How many decks a game takes that says nothing of them in its house rules, where each is enough for so many [each] of the [players]. */
fun decksFor(players: Int, each: Int): Int = (players + each - 1) / each

/** The positions of the cards that make up whole sets of [size], each of cards that are alike [by] something. */
fun List<Card>.positionsInSets(size: Int, by: (Card) -> Any = Card::rank): List<Int> = indices.groupBy { by(this[it]) }.values.flatMap { it.take(it.size / size * size) }

fun List<Card>.positionsOf(rank: Rank): List<Int> = indices.filter { this[it].rank == rank }

/** Whether [next] can follow this in a run that goes down in alternating colors to the ace. */
fun Card.runsDownTo(next: Card): Boolean = next.rank.aceLow == rank.aceLow - 1 && next.suit.isRed != suit.isRed

/** Every choice of [count] of these, each in the order they are in. */
fun <T> List<T>.choose(count: Int): List<List<T>> =
    if (count == 0) listOf(emptyList()) else indices.flatMap { first -> drop(first + 1).choose(count - 1).map { listOf(this[first]) + it } }

/** Every way to take one of each of these, in their order. */
fun <T> List<List<T>>.oneOfEach(): List<List<T>> = fold(listOf(emptyList())) { ways, each -> ways.flatMap { way -> each.map { way + it } } }
