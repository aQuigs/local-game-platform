package com.sqftware.gamenight.games.skipbo

import com.sqftware.gamenight.cards.shuffledTogether
import com.sqftware.gamenight.games.skipbo.SkipBo.HAND
import com.sqftware.gamenight.games.skipbo.SkipBo.TOP
import com.sqftware.gamenight.games.skipbo.SkipBo.decks
import com.sqftware.gamenight.games.skipbo.SkipBo.goesOn
import com.sqftware.gamenight.games.skipbo.SkipBo.stockOption
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to play all of your stock: a pile of ${rules[stockOption]} cards${if (rules[stockOption] == 30) ", or 20 with five or more players," else ""} of which only the top one is face up.${shuffledTogether(rules[decks])}"),
    Lesson(
        "Everyone builds up to ${SkipBo.builds.size} piles in the middle. Each starts with a 1 and goes up by one to $TOP, when it's cleared away. " +
            "A Skip-Bo card is wild: it goes on any pile, as whatever number comes next. A pile's count is how high it has come.",
        title = "The piles in the middle",
        shows = pile,
    ),
    Lesson(
        "Your turn starts with $HAND cards in your hand. Play as many cards as you like, or none: from your hand, the top of your stock, or the top of any of your four discard piles. " +
            "If you play your whole hand, you get $HAND more.",
        title = "Your turn",
    ),
    Lesson("To end your turn, put a card from your hand on any of your discard piles. You can play it later, but only from the top."),
    Lesson(
        "When the deck runs out, the cleared piles are shuffled into a new one. If there are none, play on with the cards you have, and pass once your hand is empty. " +
            "When every hand is empty and nobody can play, everything but the stocks is shuffled into a new deck, and the top card of each stock goes to the bottom.",
        title = "When the deck runs out",
    ),
)

private val pile: Illustration get() {
    val built = (1..3).map { ColorCard(CardSign.NUMBER, it) }
    val next = listOf(ColorCard(CardSign.NUMBER, 4) to "Next number", ColorCard(CardSign.WILD) to "Wild", ColorCard(CardSign.NUMBER, 6) to "Too high")

    return Illustration(
        next.map { (card, why) -> Scene(laid(built + card, PileLayout.FAN, deck = Deck.NUMERAL), why, isAllowed = card.goesOn(built)) },
        "On a pile that has come to 3, a 4 or a Skip-Bo card can go, but not a 6.",
    )
}
