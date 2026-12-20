package com.sqftware.gamenight.games.solitaire

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.runsDownTo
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

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Get all your cards home: four piles at the top, each a suit in order from ace to king.",
        shows = Illustration(listOf(Scene(laid(Layout.whole(Suit.HEARTS), PileLayout.FAN))), "All the hearts are home in order: the ace, 2, 3 and so on up to the king."),
    ),
    Lesson("In the seven columns, play a card on one that's one rank higher and the other color. Only a king can go in an empty column.", title = "The columns", shows = follows),
    Lesson(
        "Any cards on top of the one you move go along with it.",
        title = "Moving several cards",
        shows = Illustration(listOf(Scene(fan("9C 8H", "7S 6D"), next = fan("9C 8H 7S 6D"))), "A black 7 with a red 6 on it goes onto a red 8, and the 6 goes along."),
    ),
    Lesson(
        "Tap the deck to turn over ${if (rules[Solitaire.drawOption] == 1) "a card" else "${rules[Solitaire.drawOption]} cards"}. You can play the last one turned over. When the deck runs out, tap its place to turn it all back over, as often as you like. If you're stuck, you can resign.",
        title = "The deck",
    ),
    Lesson("Each card or run you play is a move, and so is each tap on the deck. Once nothing is hidden, Finish sends the rest home, at a move a card.", title = "Counting moves"),
    Lesson("With friends, everyone has the same deal. If more than one of you finishes, the fewest moves wins, and then the least time. If nobody does, the most cards home wins.", title = "Playing with friends"),
    Lesson("Tap a player's name to look at their cards. Any you haven't turned up yourself lie face down there, so that they don't give yours away."),
)

private val follows: Illustration get() {
    fun play(text: String, caption: String) = Scene(fan(text), caption, isAllowed = card("7S").runsDownTo(card(text)))

    return Illustration(listOf(Scene(fan("7S"), "Column"), play("6H", "Red 6"), play("6C", "Black 6"), play("5D", "Red 5")), "On a black 7, you can play a red 6, but not a black 6 or a red 5.")
}

private fun fan(vararg piles: String) = TableView(piles.mapIndexed { index, text -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards(text)) })
