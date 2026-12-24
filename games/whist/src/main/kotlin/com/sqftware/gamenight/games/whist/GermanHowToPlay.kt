package com.sqftware.gamenight.games.whist

import com.sqftware.gamenight.cards.CardOrder
import com.sqftware.gamenight.cards.Tricks
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.trick
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.seats

internal fun germanLessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Win good cards from the deck, and then use them to win the most tricks. Whoever wins ${rules[GermanWhist.handsOption].let { if (it == 1) "the hand" else "$it hands first" }} wins the game."),
    Lesson("Each of you gets 13 cards, and the rest are the deck. Its top card is turned up, and the suit of the first one is trump for the whole hand."),
    Lesson(
        "Whoever didn't deal leads the first trick with any card, and the other player answers it. Play the suit that was led if you have it, or any card if you don't. The highest trump wins the trick, or if there is none, the highest card of the suit led. " +
            "Aces are high. The winner leads the next trick.",
        title = "Tricks",
        shows = trumpBeatsTheCardLed,
    ),
    Lesson("Until the deck is gone, you may answer with any card, even if you have the suit that was led.", title = "No need to follow yet").takeIf { !rules[GermanWhist.followOption] },
    Lesson(
        "In the first 13 tricks you play for the deck. The winner takes the card that is turned up, the loser takes the one under it, and the next is turned up. If the card you can see is a poor one, you may be better off losing.",
        title = "Winning cards",
        shows = drawing,
    ),
    Lesson(
        "Once the deck is gone, you play out the 13 cards in your hands. " +
            if (rules[GermanWhist.allCountOption]) "Whoever has the most of all 26 tricks wins the hand. If you both have 13, nobody does." else "Whoever takes the most of these last 13 tricks wins the hand. The ones before don't count.",
        title = "Winning the hand",
    ),
)

private val trumpBeatsTheCardLed: Illustration get() = CardOrder(Suit.HEARTS).run {
    Illustration(
        listOf(Scene(trick("10C AC"), "Clubs were led, so the ace of clubs wins."), Scene(trick("AC 4H"), "But if hearts are trump, any heart beats it.")),
        "The 10 of clubs is led, and the ace of clubs beats it. But when hearts are trump, the 4 of hearts beats the ace of clubs.",
    )
}

/** What each seat takes up once a trick is won, as whoever won it sees that. */
private val drawing: Illustration get() {
    val (jack, king) = listOf("JS 3C", "KS 4C").map(::cards)
    val dealt = GermanWhist.deal(listOf(jack, king), undealt = cards("4D 9C"), turnedUp = cards("AH"))
    // Each seat's first card, and then the winner's take
    val drawn = (1..3).fold(dealt) { state, _ -> seats(2).flatMap { GermanWhist.choices(state, it) }.first().run { effect(move) } }
    val seen = GermanWhist.view(drawn, Seat(1))
    val (lost, won) = seats(2).map { seen.pile(Tricks.hand(it))?.pieces.orEmpty().takeLast(1) }

    return Illustration(
        listOf(Scene(laid(king.take(1)), "The king wins the card turned up.", next = laid(won)), Scene(laid(jack.take(1)), "The jack gets the one under it.", next = laid(lost))),
        "The king of spades beats the jack of spades, so its player takes the ${won.single()}, which was turned up. Whoever played the jack takes the card under it, which only they see.",
    )
}
