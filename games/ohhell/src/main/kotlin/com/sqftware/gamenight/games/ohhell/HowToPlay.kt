package com.sqftware.gamenight.games.ohhell

import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.cards.trickLesson
import com.sqftware.gamenight.games.ohhell.OhHell.EXACT
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Say how many tricks you'll take in each hand, and then take exactly that many: no more and no fewer. Whoever has the most points after the last hand wins."),
    Lesson(
        "Every hand is one card shorter than the last, down to a single card each" + if (rules[OhHell.backUp]) ", and then one card longer, back up to where you started." else ".",
        title = "The hands",
        shows = hands(rules),
    ),
    Lesson(
        "After the deal, a card is turned up, and its suit is trump for that hand. Then everyone bids in turn, and the dealer goes last. You can bid 0, which means taking no tricks at all." +
            if (rules[OhHell.unevenBids]) " The dealer can't make the bids add up to the number of tricks in the hand, so somebody always misses." else "",
        title = "Bidding",
    ),
    trickLesson("The player to the dealer's left leads the first trick. "),
    Lesson(
        "If you take exactly what you bid, you score $EXACT points and 1 more for each trick. If you miss, you score " + if (rules[OhHell.missesScoreNothing]) "nothing." else "only the 1 for each trick.",
        title = "Scoring",
        shows = scoring(rules),
    ),
)

private fun hands(rules: Rules): Illustration = OhHell.hands(rules).first().let { first ->
    listOfNotNull(
        Scene(fan(first), "First hand: $first cards each."),
        Scene(fan(1), "Hand $first: a single card."),
        Scene(fan(first), "Last hand: $first cards again.").takeIf { rules[OhHell.backUp] },
    ).captioned()
}

private fun scoring(rules: Rules) = listOf(2, 3).map { taken -> Scene(fan(taken), "Bid 2, took $taken: ${OhHell.points(taken, madeBid = taken == 2, rules)} points.") }.captioned()
