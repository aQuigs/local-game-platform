package com.sqftware.gamenight.games.hearts

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.hearts.Hearts.JACK
import com.sqftware.gamenight.games.hearts.Hearts.MOON
import com.sqftware.gamenight.games.hearts.Hearts.PASS
import com.sqftware.gamenight.games.hearts.Hearts.points
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "Have the lowest score when someone reaches ${rules[Hearts.targetOption]} points. Every heart you win costs you ${points(card("2H"))} point, and the queen of spades costs ${points(card("QS"))}." +
            if (rules[Hearts.jackOption]) " Winning the jack of diamonds takes $JACK points off." else "",
    ),
    Lesson("Before most hands, pick $PASS cards to pass to another player. A different player gets them each time.", title = "Passing cards").takeIf { rules[Hearts.passingOption] },
    Lesson(
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. The highest card of the suit led wins the trick and every card in it, and its winner leads the next. Aces are high.",
        title = "Tricks",
        shows = tricks(rules),
    ),
    Lesson(
        "The lowest club leads the first trick. Nobody may play a card that costs points on that trick, unless they have nothing else. " +
            "And nobody may lead a heart until one${if (rules[Hearts.queenBreaks]) ", or the queen of spades," else ""} has been played, unless they have nothing else.",
    ),
    Lesson(
        "If you win every heart and the queen of spades in one hand, you shoot the moon: " +
            if (rules[Hearts.moonTakesOff]) "$MOON points come off your score, and nobody scores any." else "everyone else scores $MOON and you score nothing.",
        title = "Shooting the moon",
    ),
)

private fun tricks(rules: Rules): Illustration {
    val costly = "9C KC 4H QS"
    val cost = cards(costly).sumOf(::points)
    val hasJack = rules[Hearts.jackOption]

    return Illustration(
        listOfNotNull(
            trick("9C KC 4C AD", "Clubs were led, so the king of clubs wins."),
            trick(costly, "The king wins again, but this trick costs $cost points."),
            trick("6D JD KD 2D", "The king wins the jack of diamonds, which takes $JACK points off.").takeIf { hasJack },
        ),
        "The 9 of clubs is led, and the king of clubs wins the trick from it, the 4 of clubs and the ace of diamonds. In another trick it wins the 4 of hearts and the queen of spades, which cost $cost points." +
            if (hasJack) " In a third, the king of diamonds wins the jack of diamonds, which takes $JACK points off." else "",
    )
}

/** A trick of these cards in the order they were played, with the one that wins it lit. */
private fun trick(played: String, caption: String): Scene {
    val cards = cards(played)
    val best = cards.indices.reduce { best, at -> if (Hearts.order.beats(cards[at], cards[best])) at else best }

    return Scene(TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON)))), caption)
}
