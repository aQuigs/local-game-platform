package com.sqftware.gamenight.games.pinochle

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.cards.trick
import com.sqftware.gamenight.games.pinochle.Pinochle.ALL_TRICKS
import com.sqftware.gamenight.games.pinochle.Pinochle.COUNTER
import com.sqftware.gamenight.games.pinochle.Pinochle.KITTY
import com.sqftware.gamenight.games.pinochle.Pinochle.PASSED
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.laid

/** By the pictures, hearts are trump. */
private val order = Pinochle.orderFor(Suit.HEARTS)

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Score points by laying down cards that go together, called melds, and by taking tricks. Four players are two teams, with partners across from each other, and three play alone. The first to ${rules[Pinochle.targetOption].grouped} points wins.",
    ),
    Lesson("There are two of every card from the 9 up. The ten is the second-highest card, just under the ace.", title = "The cards", shows = highToLow),
    Lesson(
        "Look at your cards, and bid how many points you'll score this hand. Bids start at ${Auction.LOWEST}, and go up by ${Auction.STEP} or more. Once you pass, you're out of the bidding. The highest bidder picks the trump suit. If everyone else passes without a bid, the dealer has to bid ${Auction.LOWEST}.",
        title = "Bidding",
    ),
    Lesson(
        (if (rules[Pinochle.passingOption]) "With four players, the bidder's partner then passes them $PASSED cards, and the bidder passes $PASSED back. " else "") +
            "With three, $KITTY cards are left over from the deal. The bidder shows them to everyone, adds them to their hand, and discards any $KITTY cards, before picking trump. Points they discard still count for them.",
        title = if (rules[Pinochle.passingOption]) "Passing cards" else "The extra cards",
    ),
    Lesson(
        "Then everyone lays down their melds and scores them. The melds are listed above, as if hearts were trump: a run has to be in trump, and a pinochle is always those two cards. " +
            "With both of each card, you score the double instead. One card can be part of a run or marriage, a set of four, and a pinochle, all at once.",
        title = "Melds",
        shows = shared,
    ),
    Lesson("Now the bidder can give up the hand, if the bid looks out of reach, and has to if all $ALL_TRICKS points in tricks wouldn't be enough. That costs them their bid, and the others still score their melds.", title = "Giving up"),
    Lesson(
        "Otherwise, everyone picks up their melds, and the bidder leads. Each trick, everyone plays one card. Play the suit that was led if you can, or else a trump, or if you have neither, any card. " +
            (if (rules[Pinochle.beatOption]) "Whatever you play, it has to beat the best card so far if you have one that does. " else "If a trump was led, you have to beat the best card so far if you can. ") +
            "The highest trump wins the trick, or if there is none, the highest card of the suit led. Of two cards that are the same, the first wins.",
        title = "Tricks",
        shows = tricks,
    ),
    Lesson(
        "Each ace, ten and king you take is worth $COUNTER points, and so is the last trick: $ALL_TRICKS in all. " +
            "If the bidder's melds and tricks come to the bid, they score everything they made. If not, they lose the bid. " +
            "Everyone else scores their melds and tricks, but if you take no points in tricks, you lose your melds too, unless you only had nines. With partners, you add up what you both have.",
        title = "Scoring",
        shows = counters,
    ),
    Lesson("If the bidder and someone else both reach ${rules[Pinochle.targetOption].grouped} in the same hand, the bidder wins, even with fewer points. If two others tie for the win, play another hand."),
)

private val highToLow get() = Illustration(listOf(Scene(laid(ranks.map { Card(it, Suit.SPADES) }), "High to low")), "From high to low, the cards are the ace, 10, king, queen, jack and 9.")

private val shared get() = cards("KH QH KS KD KC QS JD").let { hand ->
    val melds = melds(hand, Suit.HEARTS)

    Illustration(
        listOf(Scene(fan(hand), "${melds.joinToString(" + ") { "${it.points}" }} = ${melds.points}")),
        "The king and queen of hearts, the kings of spades, diamonds and clubs, the queen of spades and the jack of diamonds hold ${melds.joinToString { it.name.lowercase() }}, ${melds.points} points in all.",
    )
}

private val tricks get() = listOf(
    Scene(order.trick("KC 10C AC 9C"), "The ace beats the ten."),
    Scene(order.trick("KC 10C 9H AC"), "But if hearts are trump, any heart wins."),
    Scene(order.trick("10C AC AC 9C"), "The first of the two aces wins."),
).captioned("Hearts are trump.")

private val counters get() = Illustration(listOf(Scene(laid(cards("AS 10D KC")), "$COUNTER points each")), "Aces, tens and kings are $COUNTER points each.")
