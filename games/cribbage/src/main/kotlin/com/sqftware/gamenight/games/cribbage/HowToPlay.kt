package com.sqftware.gamenight.games.cribbage

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.cribbage.Cribbage.MOST
import com.sqftware.gamenight.games.cribbage.Cribbage.SKUNK
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to peg ${rules[Cribbage.targetOption]} points around the board, which wins on the spot. If you lose by more than $SKUNK, you've been skunked. Four play as two sides, with partners across from each other."),
    Lesson(
        "Cut for the deal: the lowest card deals first. Two players get six cards each and lay two away face down. Three or four players get five each and lay one away. " +
            "Those cards are the crib, an extra hand for the dealer. Then the deck is cut to turn up the starter. If it's a jack, the dealer pegs 2.",
        title = "The deal and the crib",
    ),
    Lesson(
        "Now take turns playing a card, adding up as you go. Face cards count 10 and aces 1. The count can't go over $MOST: if you can't play, say go. " +
            "When nobody can, whoever played last pegs 1, or 2 if they hit $MOST exactly, and the count starts over.",
        title = "Playing cards",
    ),
    Lesson(
        "The card you play can peg points along with those played just before it. The longer a run is, the more it pegs: 1 for each of its cards.",
        title = "Points as you play",
        shows = play,
    ),
    Lesson(
        "Once every card is played, count your hand along with the starter. Every set of cards that adds up to 15 scores 2, every pair 2, and every run of three or more 1 for each of its cards. " +
            "A hand all of one suit scores 4, or 5 if the starter is of that suit too. The dealer counts last, and then counts the crib the same way, except that a crib all of one suit scores only if the starter is of that suit too.",
        title = "Counting your hand",
        shows = count,
    ),
)

private val play: Illustration get() {
    val plays = listOf(
        "7C 8D" to "for making the count 15",
        "9S 9H" to "for matching the last card",
        "9S 9H 9D" to "for a third alike",
        "5C 5D 5H 5S" to "for a fourth",
        "3C 5D 4H" to "for three in a row, in any order",
    ).map { (played, why) -> cards(played).let { it to "${pegged(it).sumOf { made -> made.points }} $why" } }

    return Illustration(plays.map { (cards, says) -> Scene(fan(cards), says) }, plays.joinToString(" ") { (cards, says) -> "Playing ${cards.joinToString()} pegs $says." })
}

private val count: Illustration get() {
    val hand = cards("6C 7D 8H JS")
    val starter = card("8S")
    val all = hand + starter
    val points = counted(hand, starter, isCrib = false).associate { it.of to it.points }

    return Illustration(
        listOf(
            Scene(fan(hand, listOf(starter)), "Your hand and the starter score ${points.values.sum()} in all."),
            Scene(fan(*all.fifteens.toTypedArray()), "${points["fifteens"]} for two ways to make 15"),
            Scene(fan(*all.pairs.toTypedArray()), "${points["pair"]} for a pair"),
            Scene(fan(*all.runs.toTypedArray()), "${points["runs"]} for two runs of three"),
            Scene(fan(listOf(hand.last(), starter)), "${points["nobs"]} for the jack of the starter's suit"),
        ),
        "A hand of the 6 of clubs, 7 of diamonds, 8 of hearts and jack of spades, with the 8 of spades as the starter, scores ${points.values.sum()}. The 7 makes 15 with either 8, for ${points["fifteens"]}. The two 8s are a pair, for ${points["pair"]}. " +
            "The 6 and 7 make a run with either 8, for ${points["runs"]}. The jack is of the starter's suit, for ${points["nobs"]}.",
    )
}

private fun fan(vararg piles: List<Card>) = TableView(piles.mapIndexed { index, cards -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards) })
