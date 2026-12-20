package com.sqftware.gamenight.games.gofish

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val book = rules[GoFish.bookOption]
    val goesAgain = rules[GoFish.goAgain]

    return listOf(
        Lesson(
            "Collect the most books. A book is ${if (book == 4) "all four" else "two"} cards of one rank.",
            shows = Illustration(listOf(Scene(fan(cards("7C 7D 7H 7S").take(book)), "A book of 7s")), "${if (book == 4) "Four" else "Two"} 7s are a book."),
        ),
        Lesson(
            "On your turn, ask another player for a rank you hold: pick one of your cards of that rank, then choose the player. If they have any, they give you all of them, and you go again. " +
                "If they have none, go fish: draw a card from the deck. " + if (goesAgain) "If it's the rank you asked for, you go again. If not, your turn is over." else "Then your turn is over.",
            title = "Your turn",
            shows = Illustration(
                listOfNotNull(
                    asked("7D", "You ask for 7s, and the player you ask has one. Go again."),
                    asked("KS", "They have none, so you draw a card. Your turn is over."),
                    asked("7S", "They have none, but you draw a 7 yourself. Go again.").takeIf { goesAgain },
                ),
                "Say you hold a 7 and ask another player for 7s. If they have one, you get it and go again. If not, you draw a card." + if (goesAgain) " If that is a 7, you go again too." else "",
            ),
        ),
        Lesson("Books are laid face up as soon as you have them. If your hand is empty when your turn comes, you draw a card first. When every book has been laid, the player with the most wins."),
    )
}

/** A hand with a 7 in it, and then with what asking for more of them [got]. */
private fun asked(got: String, caption: String) = Scene(fan(cards("7H")), caption, next = fan(cards("7H $got")))

private fun fan(cards: List<Card>) = laid(cards, PileLayout.FAN)
