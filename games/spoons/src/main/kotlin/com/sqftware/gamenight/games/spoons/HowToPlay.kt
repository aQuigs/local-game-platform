package com.sqftware.gamenight.games.spoons

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.spoons.Spoons.isFourOfAKind
import com.sqftware.gamenight.games.spoons.Spoons.jokers
import com.sqftware.gamenight.games.spoons.Spoons.livesOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Spoon
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Don't be the one without a spoon. There is always one spoon fewer than there are players."),
    Lesson(
        "You hold four cards. There are no turns: as fast as you like, draw a card, then pass one on to the next player. The dealer draws from the deck, and everyone else draws what is passed to them.",
        title = "Passing cards",
    ),
    Lesson(
        "Once you have four of a kind, grab a spoon from the middle: touch any of them. As soon as anyone does, everyone else can grab one too, so be quick!",
        title = "Grabbing a spoon",
        shows = hands(rules),
    ),
    Lesson(
        when (val lives = rules[livesOption]) {
            1 -> "The player left without a spoon is out, and the rest play another round."
            else -> "The player left without a spoon loses the round. If you lose $lives rounds, you're out."
        } + " The last player in wins.",
        title = "Without a spoon",
    ),
)

private fun hands(rules: Rules): Illustration {
    val hands = listOfNotNull(
        "7C 7D KH 7S" to "Three of a kind isn't enough. Go on drawing and passing.",
        "7C 7D 7H 7S" to "Four of a kind: grab a spoon!",
        ("7C 7D *H 7S" to "A joker counts as any card, so this is four of a kind too.").takeIf { rules[jokers] },
    ).map { (hand, says) -> cards(hand) to says }

    return Illustration(
        hands.map { (hand, says) -> Scene(laid(hand, PileLayout.FAN), says, next = if (isFourOfAKind(hand)) laid(listOf(Spoon), kind = PieceKind.SPOON) else null) },
        hands.joinToString(" ") { (hand, says) -> "${hand.joinToString()}: $says" },
    )
}
