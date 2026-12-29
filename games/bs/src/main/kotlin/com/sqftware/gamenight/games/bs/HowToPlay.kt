package com.sqftware.gamenight.games.bs

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.bs.Bs.isReal
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.numeral

internal fun lessons(rules: Rules): List<Lesson> {
    val decks = rules[Bs.decks]
    val isOneDeck = decks == 1

    return listOf(
        Lesson("Be the first to get rid of all your cards, by lying if you have to."),
        Lesson(
            "All the cards${if (isOneDeck) "" else " of ${numeral(decks)} decks"} are dealt out. ${if (isOneDeck) "The" else "A"} player with the ace of spades starts by playing aces, the next plays 2s, then 3s, and so on up to kings and around again. With 13, 26 or 39 players, one rank is skipped each time around, or everyone would always have the same.",
        ),
        Lesson(
            "On your turn, play one to ${numeral(Bs.OF_A_RANK * decks)} cards face down. The table is told they're the rank you have to play, but they can be anything." +
                if (rules[Bs.jokers]) " Jokers are wild: one is always real, whatever rank it's played as." else "",
            title = "Your turn",
        ),
        Lesson(
            "If you think someone lied, call BS before the next player plays. The cards are turned over, and if any of them isn't the rank it was played as, the player lied. Whoever was wrong takes the whole pile.",
            title = "Calling BS",
            shows = calls(rules),
        ),
        Lesson("When you play your last cards, they're always turned over. If they're real, you win. If not, you take the pile.", title = "Your last cards"),
    )
}

private fun calls(rules: Rules) = Illustration(
    listOfNotNull(called("JC 4D"), called("JC JD"), called("JC *S").takeIf { rules[Bs.jokers] }),
    "Say a player plays two cards as jacks, and you call BS. If they turn out to be a jack and a 4, the player who lied takes the pile. If they are two jacks${if (rules[Bs.jokers]) ", or a jack and a joker" else ""}, you take it.",
)

/** Two cards played as jacks, and what they turn out to be. */
private fun called(text: String): Scene {
    val cards = cards(text)
    val lie = cards.firstOrNull { !it.isReal(Rank.JACK) }
    val says = if (lie == null) "Played as jacks, and that's true. Whoever called BS takes the pile." else "Played as jacks, but one is a ${lie.rank.word}. Whoever played them takes the pile."

    return Scene(laid(cards.map { null }, PileLayout.FAN), says, next = laid(cards, PileLayout.FAN))
}
