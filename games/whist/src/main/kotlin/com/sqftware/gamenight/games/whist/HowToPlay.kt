package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.cards.trickLesson
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Don't get knocked out. Take at least one trick in every hand, or you're out of the game. The last player still in wins."),
    Lesson("Every hand is one card shorter than the last, down to a single card each.", title = "The hands", shows = hands(rules[Whist.cardsOption])),
    trickLesson(),
    Lesson(
        if (rules[Whist.winnerNames]) {
            "In the first hand, a card turned up from the deck sets the trump suit. After that, whoever took the most tricks in the last hand looks at their new cards, names the trump suit and leads. A tie is settled at random."
        } else {
            "A card turned up from the deck sets each hand's trump suit. Whoever took the most tricks in the last hand leads. A tie is settled at random."
        },
        title = "The trump suit",
    ),
)

private fun hands(first: Int) = Illustration(
    listOf(first to "First hand: $first cards each", first - 1 to "Second hand: ${first - 1} cards", 1 to "Last hand: a single card").map { (cards, caption) -> Scene(fan(cards), caption) },
    "The first hand is $first cards each, the second is ${first - 1}, and so on until the last, which is a single card.",
)
