package com.sqftware.gamenight.games.jiujitsu

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.cancel
import com.sqftware.gamenight.games.jiujitsu.PsychologicalJiuJitsu.winning
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Win the most points. The thirteen diamonds are the prizes, and everyone has the same thirteen cards to bid for them with."),
    Lesson(
        "Each round, a prize is turned up and everyone lays a card face down. Then all the cards are turned up at once, and the highest wins the prize. " +
            if (rules[cancel]) "Bids that are the same cancel out, and the highest of the rest wins." else "If the highest bids are the same, nobody wins.",
        title = "Bidding for a prize",
        shows = Illustration(
            listOf(
                rules.bids("5S 9C 6H", "The 9 is the highest bid, so it wins the prize."),
                rules.bids("JS JC 4H", if (rules[cancel]) "The two jacks cancel out, so the 4 wins the prize." else "The two highest bids are the same, so nobody wins the prize."),
            ),
            "With bids of 5, 9 and 6 for the 8 of diamonds, the 9 wins it. With bids of jack, jack and 4, " + if (rules[cancel]) "the jacks cancel out and the 4 wins it." else "the jacks are the same and nobody wins it.",
        ),
    ),
    Lesson(
        "A prize that nobody wins stays, and the next round is for it too. After the last round, nobody gets it. " +
            "You can bid each of your cards only once. What everyone has bid so far lies in front of them.",
    ),
    Lesson("An ace is low and worth 1 point, a jack is 11, a queen 12 and a king 13. Every other card is worth its number.", title = "What cards are worth"),
)

/** What everyone [bid] for a prize, with the one that wins it lit, and where the prize goes. */
private fun Rules.bids(bid: String, caption: String): Scene {
    val bids = cards(bid)
    val best = winning(bids)

    return Scene(
        TableView(listOf(PileView(PileId("bids"), "Bids", PileLayout.ROW, bids, glow = listOfNotNull(best).associateWith { Glow.WON }))),
        caption,
        next = best?.let { laid(cards("8D")) },
    )
}
