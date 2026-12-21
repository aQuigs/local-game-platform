package com.sqftware.gamenight.games.slapjack

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.dealtOutWhole
import com.sqftware.gamenight.games.slapjack.Slapjack.decks
import com.sqftware.gamenight.games.slapjack.Slapjack.isTarget
import com.sqftware.gamenight.games.slapjack.Slapjack.jokers
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

/** With what becomes of a [wrongSlap]. */
internal fun lessons(rules: Rules, wrongSlap: String): List<Lesson> {
    val target = if (rules[jokers]) "jack or joker" else "jack"

    return listOf(
        Lesson("Win all the cards."),
        Lesson(
            "${dealtOutWhole(rules[decks])} Take turns turning over your top card onto the pile in the middle.",
            title = "Your turn",
        ),
        Lesson(
            "When the card on top of the pile is a $target, slap the pile! The first to slap it takes the pile, and the player after them turns the next card. If you slap anything else, $wrongSlap",
            title = "Slapping",
            shows = slaps(rules, target),
        ),
        Lesson(
            "If you run out of cards, you can still slap the next $target to get back in. If someone beats you to it, or you slap wrong, you're out. " +
                "The last player in wins, or the last one with a card to turn if nobody slaps back in.",
            title = "Out of cards",
        ),
    )
}

private fun slaps(rules: Rules, target: String): Illustration {
    fun pile(turned: String, caption: String) = cards(turned).let { Scene(laid(it, PileLayout.FAN), caption, isAllowed = isTarget(it.last())) }

    return Illustration(
        listOfNotNull(pile("9C 4H JS", "Jack on top"), pile("9C 4H *H", "Joker on top").takeIf { rules[jokers] }, pile("4H JS 7D", "Jack covered"), pile("9C 4H KD", "King on top")),
        "Slap the pile when a $target is on top of it, but not when another card covers that, nor for any other card, such as a king.",
    )
}
