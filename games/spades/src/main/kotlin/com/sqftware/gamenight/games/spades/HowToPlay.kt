package com.sqftware.gamenight.games.spades

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.spades.Spades.BAGS
import com.sqftware.gamenight.games.spades.Spades.BAGS_COST
import com.sqftware.gamenight.games.spades.Spades.NIL
import com.sqftware.gamenight.games.spades.Spades.order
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

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Say how many tricks your side will take, and then take that many. You play two against two, with partners across from each other, and the first side to ${rules[Spades.targetOption]} points wins."),
    Lesson(
        "First, everyone bids how many tricks they think they'll take. Your side needs to take what the two of you bid, added together: if you bid 4 and your partner bids 3, you need 7 tricks between you.",
        title = "Bidding",
    ),
    Lesson(
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. The highest spade wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick." +
            if (rules[Spades.breakFirst]) " Nobody may lead a spade until one has been played, unless they have nothing else." else "",
        title = "Tricks",
        shows = Illustration(
            listOf(trick("9H KH 3H AD", "Hearts were led, so the king of hearts wins."), trick("9H KH 2S AD", "But any spade beats it, even the 2.")),
            "The 9 of hearts is led, and the king of hearts beats it, the 3 of hearts and the ace of diamonds. But when the 2 of spades is played in place of the 3 of hearts, it beats them all.",
        ),
    ),
    Lesson("The jokers are the two highest spades, with the red one on top. They replace the 2s of clubs and diamonds.", title = "Jokers", shows = highest(rules)).takeIf { rules[Spades.jokersOption] },
    Lesson(
        "If you make your bid, your side scores 10 points for each trick bid, and 1 for each extra trick. If you miss it, you lose 10 points for each trick bid." +
            (if (rules[Spades.bagsOption]) " Extra tricks are called bags, and every $BAGS of them cost your side $BAGS_COST points." else "") +
            " If both sides reach ${rules[Spades.targetOption]} points in the same hand, the higher score wins. If it's a tie, you play another hand.",
        title = "Scoring",
    ),
    Lesson(
        "Bid nil if you think you won't take a single trick. It scores your side $NIL points if you're right, and costs $NIL if you're wrong. Any tricks you do take don't help your partner's bid: they only count as extra ones.",
        title = "Bidding nil",
    ).takeIf { rules[Spades.nilOption] },
)

private fun highest(rules: Rules) = Illustration(
    listOf(Scene(laid(Spades.packFor(rules).filter { order.suit(it) == Suit.SPADES }.sortedByDescending(order.height).take(5)), "High to low")),
    "The red joker is the highest spade, then the black joker, the ace, the king, the queen and so on down.",
)

/** A trick of these cards in the order they were played, with the one that wins it lit. */
private fun trick(played: String, caption: String): Scene {
    val cards = cards(played)
    val best = cards.indices.reduce { best, at -> if (order.beats(cards[at], cards[best])) at else best }

    return Scene(TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON)))), caption)
}
