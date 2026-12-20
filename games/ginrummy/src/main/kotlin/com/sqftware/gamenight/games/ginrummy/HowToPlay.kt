package com.sqftware.gamenight.games.ginrummy

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.ginrummy.GinRummy.BONUS
import com.sqftware.gamenight.games.ginrummy.GinRummy.DEALT
import com.sqftware.gamenight.games.ginrummy.GinRummy.GIN
import com.sqftware.gamenight.games.ginrummy.GinRummy.LAST
import com.sqftware.gamenight.games.ginrummy.GinRummy.TEN
import com.sqftware.gamenight.games.ginrummy.GinRummy.UPCARD
import com.sqftware.gamenight.games.ginrummy.GinRummy.kinds
import com.sqftware.gamenight.games.ginrummy.GinRummy.points
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val knock = rules[GinRummy.knockOption]
    val isGinOnly = knock == GIN

    return listOf(
        Lesson("Be the first to reach ${rules[GinRummy.targetOption]} points. You score them by fitting your cards together, with less left over than the other player."),
        Lesson(
            "Each player is dealt $DEALT cards. Collect melds, which are sets and runs. A set is three or four cards of one rank. A run is three or more cards in a row of one suit. Aces are low, so a run can't go past the king.",
            title = "Melds",
            shows = melds,
        ),
        Lesson("Draw from the deck or take the top discard, then discard another card. The first card turned up is offered to each player before anyone draws.", title = "Your turn"),
        Lesson(
            "Cards in no meld are unmatched, and count against you: 10 for a king, queen or jack, 1 for an ace, and its number for any other. " + if (isGinOnly) {
                "Once every card but your discard is in a meld, you have gin: lay your discard face down on Knock."
            } else {
                "Once your unmatched cards come to ${if (knock == TEN) "$TEN or less" else "no more than the first card turned up"}, you can knock: lay your discard face down on Knock. With nothing unmatched, you have gin."
            },
            title = if (isGinOnly) "Gin" else "Knocking",
            shows = hand(isGinOnly),
        ),
        Lesson(
            "Then your melds are laid for you. The other player lays theirs" + if (isGinOnly) "." else ", and can lay off unmatched cards by adding them to your melds, unless you have gin.",
        ),
        Lesson(
            "Gin scores $BONUS plus the other player's unmatched cards." +
                (if (isGinOnly) "" else " Without gin, the player who knocked scores the difference between the two players' unmatched cards. " +
                    "But if the other player's come to no more than the knocker's, that's an undercut, and the other player scores the difference plus $BONUS.") +
                if (knock == UPCARD) " If the first card turned up is a spade, the hand counts double." else "",
            title = "Scoring",
        ),
        Lesson("If only $LAST cards are left in the deck, nobody scores for the hand. The winner of a hand deals the next, and the other player goes first."),
    )
}

private val melds get() = Illustration(
    listOf("8C 8D 8S" to "A set", "4H 5H 6H 7H" to "A run", "QS KS AS" to "Aces are low").map { (text, caption) -> Scene(fan(text), caption, isAllowed = kinds.isMeld(cards(text))) },
    "The 8 of clubs, 8 of diamonds and 8 of spades are a set. The 4, 5, 6 and 7 of hearts are a run. The queen, king and ace of spades are no run.",
)

/** One to knock with, or that is gin. */
private fun hand(isGin: Boolean): Illustration {
    val melds = listOf(Scene(fan("8C 8D 8S"), "A set"), Scene(fan("4H 5H 6H 7H"), "A run"))
    val rest = if (isGin) "JD JH JS" else "5S 2C AD"
    val left = cards(rest).sumOf { it.points }

    return Illustration(
        melds + Scene(fan(rest), if (isGin) "Another set" else "$left unmatched"),
        "A hand has a set of three 8s, a run from the 4 to the 7 of hearts, and " + if (isGin) "another set of three jacks, so nothing is unmatched." else "a 5, a 2 and an ace, which are unmatched and come to $left.",
    )
}

private fun fan(text: String) = laid(cards(text), PileLayout.FAN)
