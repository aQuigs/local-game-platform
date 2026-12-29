package com.sqftware.gamenight.games.shithead

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.shithead.Shithead.accepts
import com.sqftware.gamenight.games.shithead.Shithead.burn
import com.sqftware.gamenight.games.shithead.Shithead.under
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.numeral

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Get rid of all your cards. The last player still holding any is the Shithead."),
    Lesson(
        "You start with three cards in your hand, three face up on the table, and three face down that nobody has seen. Play them in that order, and draw back up to three in your hand until the deck runs out. " +
            "The face-up cards are played one at a time. So are the face-down ones, without looking: if one can't go on the pile, you take it and the pile.",
        title = "Your cards",
        shows = order,
    ),
    Lesson("Before play, you can swap cards between your hand and your face-up cards. You'll play the face-up cards near the end, so keep good ones there.", title = "Swapping cards").takeIf { rules[Shithead.chooseFaceUp] },
    Lesson(
        "Play a card that is equal to or higher than the card on top of the pile. Aces are high. From your hand, you can play several cards of the same rank together. If you can't play, or don't want to, take the whole pile into your hand.",
        title = "Your turn",
        shows = follows(rules),
    ),
    specialCards(rules),
    Lesson("The player with the lowest card in their hand, usually a 3, starts. If several players have one, it's a race to play it.", title = "Who starts"),
    Lesson(
        when (val decks = rules[Shithead.decks]) {
            1 -> "With more than ${Shithead.MOST_AT_ONE_DECK} players, more decks are used."
            else -> "${capitalized(numeral(decks))} decks are used."
        },
        title = "Decks",
    ),
)

private val order = Illustration(
    listOf(
        Scene(fan("5C 9H QS"), "Your hand"),
        Scene(fan("10D KC AS"), "Face up"),
        Scene(laid(listOf(null, null, null), PileLayout.FAN), "Face down"),
    ),
    "First come the cards in your hand, then the face-up ones, and last the face-down ones.",
    inOrder = true,
)

private fun follows(rules: Rules): Illustration {
    val top = "8S"

    fun play(played: String, caption: String) = Scene(fan(played), caption, isAllowed = rules.accepts(cards(played).last().rank, on = cards(top)))

    return Illustration(listOf(Scene(fan(top), "The pile"), play("8D", "Equal"), play("JH JC", "Higher"), play("6D", "Lower")), "On an 8, you can play another 8, or two jacks, but not a 6.")
}

/** What the special cards do, or null at a table that has none. */
private fun specialCards(rules: Rules): Lesson? {
    val under = rules.under?.symbol

    fun pile(played: String, does: String) = Scene(fan(played), does, next = if (rules.burn(cards(played))) laid(emptyList()) else null)

    val scenes = listOfNotNull(
        pile("KD 2C 4H", "A 2 can go on anything, and anything can go on a 2.").takeIf { rules[Shithead.twoResets] },
        pile("6S JD 10H", "A 10 can go on anything, and burns the pile.").takeIf { rules[Shithead.tenBurns] },
        pile("9C 9D 9H 9S", "Four of a kind on top of the pile burns it${if (rules[Shithead.tenBurns]) " too" else ""}.").takeIf { rules[Shithead.fourOfAKindBurns] },
        under?.let { pile("3C ${it}D 4S", "After a $it, the next play must be $it or lower." + if (rules[Shithead.underOnAnything]) " A $it can go on anything." else "") },
        pile("6H 8C", "An 8 skips the next player. With two players left, you play again if you can.").takeIf { rules[Shithead.eightSkips] },
        pile("JC *H QC", "A joker can go on anything and changes nothing: the next player plays on the card under it.").takeIf { rules[Shithead.jokers] },
    )
    val burning = if (scenes.any { it.next != null }) " When the pile burns, its cards are out of the game, and you go again." else ""

    return if (scenes.isEmpty()) null else Lesson("These cards do something special.$burning", title = "Special cards", shows = scenes.captioned())
}
