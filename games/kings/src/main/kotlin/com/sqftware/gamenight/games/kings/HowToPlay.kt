package com.sqftware.gamenight.games.kings

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.runsDownTo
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

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to get rid of your cards."),
    Lesson("Everyone starts with ${rules[Kings.handOption]} cards. Four more lie face up around the deck, each the start of a pile. Only kings start piles in the four corners.", title = "The piles", shows = piles),
    Lesson(
        (if (rules[Kings.drawIfIdle]) "On your turn, make as many moves as you like, and say when you're done. If you make none, you draw a card." else "You draw a card as your turn begins. Then make as many moves as you like, and say when you're done.") +
            " If the deck runs out and everyone passes in a row, the player with the fewest cards wins.",
        title = "Your turn",
    ),
    Lesson("Play a card onto a pile if it's one rank lower than the pile's last card and the other color. Aces are low.", title = "Playing a card", shows = follows),
    Lesson(
        "You can also move a whole pile from beside the deck onto another, if its first card could be played there. That leaves a gap where you can play any card.",
        title = "Moving a pile",
        shows = Illustration(
            listOf(Scene(fan("9C 8H", "7S 6D"), next = fan("9C 8H 7S 6D", ""))),
            "A pile of a black 7 and a red 6 goes onto a pile that ends with a red 8, and leaves a gap where it lay.",
        ),
    ),
)

private val piles get() = Illustration(
    listOf(
        Scene(around("", "9C", "", "4D", "", "JS", "", "6H", ""), "At the start"),
        Scene(around("KS", "9C", "", "4D", "", "JS", "", "6H", "KD"), "With two kings"),
    ),
    "The deck is in the middle, with a card above it, below it and to each side: a 9, a 6, a 4 and a jack. The four corners are empty at first. Later, there is a king in two of them.",
)

/** The deck with these around it, a row at a time, and an empty place where there is nothing. */
private fun around(vararg places: String) = TableView(
    places.mapIndexed { index, text ->
        PileView(PileId("place$index"), "Place", PileLayout.STACK, if (index == places.size / 2) listOf(null) else cards(text), PilePlace.Cell(index % 3, index / 3, Shade.BARE))
    },
)

private val follows: Illustration get() {
    fun play(text: String, caption: String) = Scene(fan(text), caption, isAllowed = card("7S").runsDownTo(card(text)))

    return Illustration(listOf(Scene(fan("7S"), "The pile"), play("6H", "Red 6"), play("6C", "Black 6"), play("5D", "Red 5")), "On a black 7, you can play a red 6, but not a black 6 or a red 5.")
}

private fun fan(vararg piles: String) = TableView(piles.mapIndexed { index, text -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards(text)) })
