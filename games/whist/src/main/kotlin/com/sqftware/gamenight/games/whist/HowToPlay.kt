package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

/** By the pictures, hearts are trump. */
private val order = CardOrder(Suit.HEARTS)

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Don't get knocked out. Take at least one trick in every hand, or you're out of the game. The last player still in wins."),
    Lesson("Every hand is one card shorter than the last, down to a single card each.", title = "The hands", shows = hands(rules[Whist.cardsOption])),
    Lesson(
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
            "The highest card of the trump suit wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick.",
        title = "Tricks",
        shows = Illustration(
            listOf(trick("10C AC 4C KD", "Clubs were led, so the ace of clubs wins."), trick("10C AC 4H KD", "But if hearts are trump, any heart beats it.")),
            "The 10 of clubs is led, and the ace of clubs beats it, the 4 of clubs and the king of diamonds. But when hearts are trump and the 4 of hearts is played in place of the 4 of clubs, it beats them all.",
        ),
    ),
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
    listOf(first to "First hand: $first cards each", first - 1 to "Second hand: ${first - 1} cards", 1 to "Last hand: a single card").map { (cards, caption) -> Scene(laid(List(cards) { null }, PileLayout.FAN), caption) },
    "The first hand is $first cards each, the second is ${first - 1}, and so on until the last, which is a single card.",
)

/** A trick of these cards in the order they were played, with the one that wins it lit. */
private fun trick(played: String, caption: String): Scene {
    val cards = cards(played)
    val best = cards.indices.reduce { best, at -> if (order.beats(cards[at], cards[best])) at else best }

    return Scene(TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON)))), caption)
}
