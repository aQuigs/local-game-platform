package com.sqftware.gamenight.games.bridge

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Score the most points. You play two against two, with partners across from each other. Say how many tricks your side will take, and then take at least that many."),
    Lesson(
        "First comes the auction, starting with the dealer. A bid is how many tricks over six your side will take, and which suit will be trump, if any: 2 hearts means eight tricks with hearts as trump. " +
            "Each bid has to be higher than the last. For the same number, the suits go from low to high as shown, and no trump is higher than all of them.",
        title = "The auction",
        shows = lowToHigh,
    ),
    Lesson(
        "Instead of bidding, you can pass, or double the other side's bid to raise the stakes. The other side can then redouble. Three passes in a row end the auction, and the last bid is the contract.",
    ),
    Lesson(
        "Of the side that bid the contract, whoever first named its trump suit is the declarer. The player to the declarer's left leads a card, and then the declarer's partner, the dummy, lays their hand face up. The declarer plays both hands.",
        title = "The declarer and the dummy",
    ),
    Lesson(
        "Each trick, everyone plays one card. Follow the suit that was led if you can. The highest trump wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick.",
        title = "Tricks",
        shows = tricks,
    ),
    Lesson(
        "If you make the contract, each trick you bid scores 20 in clubs or diamonds, or 30 in hearts, spades or no trump, with 10 more for the first in no trump. " +
            "Extra tricks and bids of six or seven score a bonus. If you fall short, the other side scores for every trick you're missing.",
        title = "Scoring",
    ),
) + if (rules[Bridge.isRubber]) rubber else fourHands

private val rubber = listOf(
    Lesson(
        "Bid and make $GAME points' worth of tricks, in one hand or several, to win a game. Then both sides start toward the next. " +
            "The first side to win two games ends the rubber, and gets a bonus of 500, or 700 if the other side has won none. Whoever has the most points then wins.",
        title = "The rubber",
    ),
    Lesson("A side that has won a game is vulnerable: its bonuses are bigger, and so is the cost of falling short.", title = "Vulnerable sides"),
)

private val fourHands = listOf(
    Lesson(
        "You play four hands, and each player deals one. Bid and make $GAME points' worth of tricks in one hand for a bonus of 300, or 500 if you're vulnerable. Anything less gets 50. After the last hand, the most points wins.",
        title = "Four hands",
    ),
    Lesson(
        "The dealer's side is vulnerable in the second and third hands, and both sides are in the fourth. A vulnerable side's bonuses are bigger, and so is the cost of falling short.",
        title = "Vulnerable sides",
    ),
)

private val lowToHigh get() = Illustration(
    listOf(Scene(laid(bids.mapNotNull { it.bid?.suit }.distinct().map { Card(Rank.ACE, it) }), "Low to high")),
    "Clubs are the lowest suit, then diamonds, hearts and spades.",
)

private val tricks get() = Illustration(
    listOf(trick(trump = null, "With no trump, the ace of clubs wins, since clubs were led."), trick(Suit.HEARTS, "With hearts as trump, the 4 of hearts wins.")),
    "The 10 of clubs is led, and then come the ace of clubs, the 4 of hearts and the king of diamonds. With no trump, the ace of clubs wins the trick. With hearts as trump, the 4 of hearts does.",
)

/** The same trick by any [trump], with the card that wins it lit. */
private fun trick(trump: Suit?, caption: String): Scene {
    val cards = cards("10C AC 4H KD")
    val order = CardOrder(trump)
    val best = cards.indices.reduce { best, at -> if (order.beats(cards[at], cards[best])) at else best }

    return Scene(TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON)))), caption)
}
