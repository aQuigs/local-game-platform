package com.sqftware.gamenight.games.tens

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.tens.Tens.worth
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Get rid of your cards, because any you're left with score points against you. The last player with fewer than ${rules[Tens.limitOption]} points wins."),
    Lesson(
        "Kings, queens and jacks aren't used. The four 10s lie face up in the middle, each the start of a stack. Everyone gets 10 cards, or 9 when 10 each would leave too few to draw. With 8, 12 or 16 players, everyone gets 8. " +
            "A game that starts with five or more players uses a pack for every four, each with four stacks of its own.",
        title = "The deal",
    ),
    Lesson("On your turn, play one or more cards that add up to exactly the top card of a stack. An ace is 1.", title = "Playing cards", shows = sums),
    Lesson("The highest card you play goes on top, and that's what the next cards on that stack have to add up to.", title = "The new top card", shows = tops),
    Lesson("If you can't play, or don't want to, draw a card, which ends your turn. Once the deck is empty, you pass instead.", title = "Drawing and passing"),
    Lesson("A round ends when someone runs out of cards, or when everyone passes in a row. Everyone then scores what their cards add up to.", title = "Scoring", shows = score),
    Lesson(
        "You're out of the game once you reach ${rules[Tens.limitOption]} points. If a round puts out everyone who was left, the lowest score among them wins. " +
            "The deal moves to the left each round, and the player after the dealer starts.",
        title = "The next round",
    ),
)

private val sums: Illustration get() {
    fun play(text: String, caption: String) = Scene(fan(text), caption, isAllowed = sum(text) == sum("10H"))

    return Illustration(
        listOf(Scene(fan("10H"), "The top card"), play("3S 7D", "3 + 7"), play("AC 3H 6S", "1 + 3 + 6"), play("4C 5D", "4 + 5")),
        "On a 10, you can play a 3 and a 7, or an ace, a 3 and a 6, but not a 4 and a 5.",
    )
}

private val tops get() = Illustration(
    listOf(Scene(fan("10H", "3S 7D"), next = fan("10H 3S 7D"))),
    "A 3 and a 7 go on a 10, with the 7 on top. The next cards on that stack have to add up to 7.",
)

private val score get() = "AD 5S 9H".let { left -> Illustration(listOf(Scene(fan(left), "${sum(left)} points")), "An ace, a 5 and a 9 score ${sum(left)} points.") }

private fun sum(text: String) = cards(text).sumOf { it.worth }
