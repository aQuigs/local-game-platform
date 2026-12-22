package com.sqftware.gamenight.games.euchre

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.trick
import com.sqftware.gamenight.games.euchre.Euchre.HAND
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.laid

/** By the pictures, hearts are trump. */
private val order = Euchre.order(Suit.HEARTS)

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Be the first side to reach ${rules[Euchre.targetOption]} points. You play two against two, with partners across from each other. Each hand, one side names the trump suit, and then has to take most of the tricks."),
    Lesson("You play with only the 9s up to the aces${if (rules[Euchre.jokerOption]) ", and a joker" else ""}. Everyone gets $HAND cards, and one more is turned up."),
    Lesson(
        "First, pick the trump suit. In turn, order up the turned-up card to make its suit trump, or pass. If it's ordered up, the dealer takes it and discards a card. " +
            "If everyone passes, go around again: name one of the other suits or pass. " +
            if (rules[Euchre.stickTheDealer]) "If it comes back to the dealer, they have to name one." else "If everyone passes again, the next dealer deals a new hand.",
        title = "Naming trump",
    ),
    Lesson(
        "On your turn to order up or pass, if you hold three or more 9s and 10s, you can first swap three of them for three of the kitty's face-down cards. Only one player can do this each hand.",
        title = "Farmer's hand",
    ).takeIf { rules[Euchre.farmersHand] },
    trumps(rules),
    Lesson(
        "Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. The highest trump wins the trick, or if there is none, the highest card of the suit led. The winner leads the next trick.",
        title = "Tricks",
        shows = Illustration(
            listOf(Scene(order.trick("KC AC 10C 9D"), "Clubs were led, so the ace of clubs wins."), Scene(order.trick("KC AC 9H 9D"), "But if hearts are trump, any heart beats it.")),
            "The king of clubs is led, and the ace of clubs beats it, the 10 of clubs and the 9 of diamonds. But when hearts are trump and the 9 of hearts is played in place of the 10, that 9 beats them all.",
        ),
    ),
    Lesson(
        (if (rules[Euchre.sureWinners]) "If it's your lead and no card you haven't seen can beat two or more of yours, you can play those all at once. " else "") +
            "Once the tricks left can't change the score, anyone can end the hand.",
    ),
    Lesson("The side that named trump needs three tricks to score 1 point, or all $HAND to score 2. If they fall short, the other side scores 2.", title = "Scoring"),
    Lesson("Whoever named trump can play alone, without their partner. Then taking all $HAND tricks scores 4.", title = "Playing alone").takeIf { rules[Euchre.aloneOption] },
    Lesson(
        "After each hand, anyone can tap Deal, and whoever is first deals, even out of turn. Until the first player speaks, the dealer's opponents can call it out. " +
            "If the deal was out of turn, whoever should have dealt deals again.",
        title = "Stealing the deal",
    ).takeIf { rules[Euchre.stealing] },
)

private fun trumps(rules: Rules): Lesson {
    val hasJoker = rules[Euchre.jokerOption]
    val trumps = Euchre.packFor(rules).filter { order.suit(it) == Suit.HEARTS }.sortedByDescending(order.height)

    return Lesson(
        "These are the trumps when hearts are trump. " + (if (hasJoker) "The joker is the highest, and then the jack of trump." else "The jack of trump is the highest.") +
            " Next is the other jack of the same color, which counts as a trump and not as its own suit." + if (hasJoker) " If the joker is the card turned up, its suit is spades." else "",
        title = "Trumps",
        shows = Illustration(listOf(Scene(laid(trumps), "High to low")), "When hearts are trump, the trumps from high to low are ${trumps.joinToString()}."),
    )
}
