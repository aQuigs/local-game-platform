package com.sqftware.gamenight.games.aceydeucey

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.ANTE
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.CHIPS
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.Landing
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.deck
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.isAceToCall
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.isConsecutive
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.landing
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.left
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.middle
import com.sqftware.gamenight.games.aceydeucey.AceyDeucey.right
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.dollars

internal fun lessons(rules: Rules): List<Lesson> {
    val paysDouble = rules[AceyDeucey.postPaysDouble]

    return listOf(
        Lesson("Bet that the next card falls between your two. Whoever ends with the most chips wins."),
        Lesson("Everyone buys in for ${rules[buyInOption].dollars}, which is $CHIPS chips, and antes $ANTE into the pot, and again whenever it's empty."),
        Lesson(
            "On your turn, you get two cards face up. Bet from 1 chip up to the whole pot, or pass. Then a third card goes between your two. " +
                "If you win, you take as much as you bet from the pot. If you lose, your bet goes into the pot. " +
                "If the third card is the same rank as either of yours, you hit the post: " + if (paysDouble) "you pay double, so you can bet only half of what you have." else "you lose your bet.",
            title = "Your turn",
            shows = Illustration(
                listOf(third("4C 7D 9S", paysDouble), third("4C JD 9S", paysDouble), third("4C 9D 9S", paysDouble)),
                "With a 4 and a 9 face up, a 7 falls between them and wins. A jack falls outside them and loses. Another 9 hits the post, which ${if (paysDouble) "costs double" else "loses"}.",
            ),
        ),
        Lesson("You can't bet if your two cards are next to each other in rank. With a pair, call whether the third card will be higher or lower, and you win if you're right. Aces are high, but if your first card is an ace, you can call it low.", title = "Special cards", shows = special),
        Lesson(
            "Everyone has a turn each round, from the dealer's left, and then the deal passes left. If you can't bet, you sit out.",
            title = "The rounds",
        ),
        Lesson(
            "There is no last round. On your turn, you can cash out with what you have, and buy back in for another ante while others still play. " +
                "The game ends once fewer than two players are left who can bet. Everyone gets an even share of the pot, even if they cashed out, and any odd chips stay in it.",
            title = "The end",
        ),
    )
}

/** What comes of a third card that is turned up between the other two. */
private fun third(text: String, paysDouble: Boolean): Scene {
    val turned = turnedUp(text)
    val card = turned.table[middle].single().rank.word
    val says = when (turned.landing) {
        Landing.BETWEEN -> "The $card falls between, so you win."
        Landing.OUTSIDE -> "The $card falls outside, so you lose."
        Landing.POST -> "Another $card hits the post, so you ${if (paysDouble) "pay double" else "lose"}."
    }
    val glow = if (turned.landing == Landing.BETWEEN) mapOf(1 to Glow.WON) else emptyMap()

    return Scene(TableView(listOf(PileView(PileId("cards"), "Cards", PileLayout.ROW, cards(text), glow = glow))), says)
}

private val special get() = Illustration(
    listOf("7H 8C", "8D 8S", "AH").map { text ->
        val turned = turnedUp(text)

        Scene(
            TableView(listOf(left, right).map { PileView(it, "Card", PileLayout.ROW, turned.table[it]) }),
            when {
                turned.isConsecutive -> "Nothing falls between these, so there's no bet."
                turned.isAceToCall -> "Call an ace high or low before your second card."
                else -> "With a pair, call higher or lower, and then bet."
            },
        )
    },
    "A 7 and an 8 have nothing between them, so there's no bet. With two 8s, call whether the third card will be higher or lower, and then bet. If your first card is an ace, call it high or low before you get the second.",
)

/** A turn with these cards face up, in a line as they lie on the table. */
private fun turnedUp(text: String): AceyDeuceyState {
    val start = AceyDeucey.start(AceyDeucey.players.first, Rules.DEFAULT, seed = 0)
    val cards = cards(text)
    val places = if (cards.size == 3) listOf(left, middle, right) else listOf(left, right)

    return start.copy(table = cards.zip(places).fold(start.table) { table, (card, place) -> table.move(deck, listOf(table[deck].indexOf(card)), place) })
}
