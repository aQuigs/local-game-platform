package com.sqftware.gamenight.games.speed

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.games.speed.Speed.HAND
import com.sqftware.gamenight.games.speed.Speed.areNeighbors
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Get rid of all your cards first. There are no turns: you both play as fast as you can."),
    Lesson(
        "Play a card from your hand onto either pile in the middle if it's one higher or one lower than the card on top${if (rules[Speed.sameRank]) ", or the same" else ""}. " +
            "A card that doesn't fit, or no longer does, stays in your hand." +
            if (rules[Speed.jokers]) " Jokers go on anything, and anything goes on a joker." else "",
        title = "Playing a card",
        shows = follows(rules),
    ),
    Lesson("Aces go next to ${if (rules[Speed.acesOnKings]) "both kings and twos" else "twos but not kings"}.", title = "Aces", shows = aces(rules)),
    Lesson("Touch your deck to draw whenever you have fewer than $HAND cards in your hand. When neither of you can play or draw, you both press Flip to turn a new card onto each middle pile.", title = "Drawing"),
)

private fun follows(rules: Rules): Illustration {
    val isSameToo = rules[Speed.sameRank]

    return Illustration(
        listOfNotNull(Scene(laid(listOf(card("7S"))), "The pile"), rules.on("7S", "8D", "One higher"), rules.on("7S", "6C", "One lower"), rules.on("7S", "7H", "The same").takeIf { isSameToo }, rules.on("7S", "10H", "Too far")),
        "On a 7, you can play an 8${if (isSameToo) ", a 6 or another 7" else " or a 6"}, but not a 10.",
    )
}

private fun aces(rules: Rules) = Illustration(
    listOf(Scene(laid(listOf(card("AS"))), "The pile"), rules.on("AS", "2D", "A two"), rules.on("AS", "KH", "A king")),
    "On an ace, you can play a two${if (rules[Speed.acesOnKings]) " or a king" else ", but not a king"}.",
)

private fun Rules.on(pile: String, played: String, caption: String) = Scene(laid(listOf(card(played))), caption, isAllowed = areNeighbors(card(played).rank, card(pile).rank))
