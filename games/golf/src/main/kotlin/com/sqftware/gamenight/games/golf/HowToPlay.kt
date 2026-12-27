package com.sqftware.gamenight.games.golf

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.shuffledTogether
import com.sqftware.gamenight.games.golf.Golf.COLUMN
import com.sqftware.gamenight.games.golf.Golf.score
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Have the lowest score after ${rules[Golf.holesOption]} holes.${shuffledTogether(rules[Golf.decks])}"),
    Lesson("Each hole, you get ${if (rules[Golf.cardsOption] == 6) "six cards face down in three" else "four cards face down in two"} columns of two. Turn over any two to begin.", title = "Your cards", shows = dealt(rules)),
    Lesson(
        "On your turn, draw a card from the deck or the discard pile. Swap it for any of yours, face up or face down, and that card is discarded. If you drew from the deck, you can discard the card you drew instead.",
        title = "Your turn",
    ),
    Lesson("Once someone's cards are all face up, everyone else gets one more turn. Then all the cards are turned over and scored."),
    Lesson("A jack scores 10 like a queen, and any card not shown here scores its number.", title = "What cards score", shows = worths(rules)),
    Lesson(
        "Add up the cards in each column. But two of the same rank in a column score nothing${if (rules[Golf.jokers]) ", unless they're jokers" else ""}.",
        title = "Scoring a column",
        shows = columns(rules),
    ),
)

private fun dealt(rules: Rules): Illustration {
    val (five, king) = cards("5S KH")
    val columns = listOf(listOf(five, null), listOf(null, king), listOf(null, null)).take(rules[Golf.cardsOption] / COLUMN)

    return Illustration(listOf(Scene(sideBySide(columns))), "Your cards lie in columns of two. A 5 and a king are face up, and the rest are face down.")
}

private fun worths(rules: Rules): Illustration {
    val worths = listOfNotNull("AS" to "an ace", ("2D" to "a 2").takeIf { rules[Golf.twos] }, "KC" to "a king", "QH" to "a queen", ("*S" to "a joker").takeIf { rules[Golf.jokers] })
        .map { (card, word) -> Triple(cards(card), word, rules.score(cards(card))) }

    return Illustration(worths.map { (card, _, score) -> Scene(laid(card), said(score)) }, worths.joinToString(postfix = ".") { (_, word, score) -> "$word scores $score" }.replaceFirstChar { it.uppercase() })
}

private fun columns(rules: Rules): Illustration {
    val columns = listOf("QC QD", "KH 5S", "3C 9D").take(rules[Golf.cardsOption] / COLUMN).map { cards(it) to rules.score(cards(it)) }

    return Illustration(
        columns.map { (cards, score) -> Scene(sideBySide(listOf(cards)), said(score)) },
        columns.joinToString(" ") { (cards, score) -> "A column of ${cards.joinToString(" and ")} scores $score." },
    )
}

private fun sideBySide(columns: List<List<Card?>>) = TableView(
    columns.flatMapIndexed { column, cards ->
        cards.mapIndexed { row, card -> PileView(PileId("card$column$row"), "Card", PileLayout.STACK, listOf(card), PilePlace.Cell(column, row, Shade.BARE)) }
    },
)

private fun said(score: Int) = if (score == 1) "1 point" else "$score points"
