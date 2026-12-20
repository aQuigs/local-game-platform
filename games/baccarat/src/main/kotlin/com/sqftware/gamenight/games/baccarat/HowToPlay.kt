package com.sqftware.gamenight.games.baccarat

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.baccarat.Baccarat.commissionOption
import com.sqftware.gamenight.games.baccarat.Baccarat.decksOption
import com.sqftware.gamenight.games.baccarat.Baccarat.limits
import com.sqftware.gamenight.games.baccarat.Baccarat.mostToDrawWith
import com.sqftware.gamenight.games.baccarat.Baccarat.pairsOption
import com.sqftware.gamenight.games.baccarat.Baccarat.points
import com.sqftware.gamenight.games.baccarat.Baccarat.threesOption
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = limits.howToPlay(rules, round = "hand")

    return listOfNotNull(
        goal,
        Lesson("However many play, there are two hands: the Player's and the Banker's. Bet on the one that will come closer to 9, or on a tie, then say Deal. The dealer does the rest."),
        Lesson("An ace counts 1, and a 10, jack, queen or king nothing. Only the last digit of a total counts.", title = "Counting a hand", shows = counting),
        Lesson("Each hand gets two cards. If either has 8 or 9, both stand. If not, the Player draws a third card with 5 or less.", title = "Third cards"),
        Lesson(
            "If the Player stood, the Banker draws with 5 or less, too. If the Player drew, the Banker always draws with 2 or less, and never with 7. With 3 to 6, it depends on the Player's third card, as shown.",
            shows = bankersThird,
        ),
        Lesson(
            "On a tie, bets on the Player and the Banker neither win nor lose. " + if (rules[commissionOption] == 0) {
                "Nor do bets on the Banker when it wins with a 7 of three cards."
            } else {
                "The house keeps ${rules[commissionOption]}% of what a bet on the Banker wins. It adds that up, and takes it from a win once it comes to a whole chip."
            },
            title = "Paying the bets",
        ),
        Lesson("You can also bet on a pair: that the first two cards of the Player, or of the Banker, will be of one rank, such as two kings.").takeIf { rules[pairsOption] },
        Lesson("Dragon 7 is a bet that the Banker will win with a 7 of three cards, and Panda 8 that the Player will win with an 8 of three.").takeIf { rules[threesOption] },
        placing.copy(title = "Placing bets"),
        Lesson("Bets that win stay where they are, for you to take back or leave, and Same bets has you bet just as you did on the last hand."),
        smallest,
        Lesson(
            "There are ${rules[decksOption]} decks in the shoe. The beads at the top show who won the last hands: blue for the Player, red for the Banker and green for a tie. They are cleared when the dealer shuffles.",
            title = "The shoe and the beads",
        ),
        ending.copy(title = "Cashing out"),
    )
}

private val counting: Illustration get() {
    val hands = listOf("2C 5D", "7C 8D", "KS 9H").map { cards(it) }.map { it to "${it[0].points} and ${it[1].points} make ${it.points}" }

    return Illustration(hands.map { (hand, comesTo) -> Scene(laid(hand), comesTo) }, hands.joinToString(postfix = ".") { (hand, comesTo) -> "${hand.joinToString(" and ")}: $comesTo" })
}

private val bankersThird: Illustration get() {
    val thirds = Rank.inSuit.sortedBy { it.aceLow }.mapIndexed { index, rank -> Card(rank, Suit.entries[index % Suit.entries.size]) }

    val rows = (3..6).map { total ->
        val (draws, stands) = thirds.partition { total <= mostToDrawWith(it) }

        if (stands.size == 1) {
            Scene(laid(stands), "With $total, the Banker draws unless the Player's third card was ${stands.single().rank.counted(1)}.")
        } else {
            val (lowest, highest) = draws.first().rank to draws.last().rank

            Scene(laid(draws, PileLayout.FAN), "With $total, the Banker draws if it was ${lowest.counted(1)} ${if (draws.size == 2) "or" else "to"} ${highest.word}.")
        }
    }

    return rows.captioned()
}
