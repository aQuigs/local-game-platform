package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.kickback.Kickback.decksOption
import com.sqftware.gamenight.games.kickback.Kickback.doubleOption
import com.sqftware.gamenight.games.kickback.Kickback.handOf
import com.sqftware.gamenight.games.kickback.Kickback.lockOption
import com.sqftware.gamenight.games.kickback.Kickback.long
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.faces
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Be the first to finish five goals. Everyone has the same five, but you choose the order you do yours in."),
    Lesson(
        "Each goal is a set of cards. Two pair takes two different ranks. A straight can be of any suits, and a flush of any ranks, and each takes ${rules.long} cards. In a straight, an ace goes below a 2 or above a king, but never between the two.",
        title = "The goals",
        shows = goals(rules.long),
    ),
    Lesson(
        "With two or three players, everyone gets ${handOf(2)} cards. With four or more, everyone gets ${handOf(4)}${rules[decksOption].let { if (it == 1) ", from two decks" else ". ${if (it == 2) "Two" else "Three"} decks are used" }}. " +
            "One card is turned up to start the discards, and chance picks who goes first. Look at your cards, then put your goals in order: tap a goal, then the one to swap it with. " +
            "Nobody sees your order until everyone has tapped Ready. The first goal you haven't finished is your current goal.",
        title = "The start",
    ),
    Lesson(
        "First, draw 2 cards, one at a time, each from the deck or the top of the discards. In the first round only, the second player draws 3, and everyone after them draws 4. " +
            "Next, play as many sets as you like onto the discards, one set at a time. " +
            "Then discard, or draw from the deck, until you have as many cards as you were dealt. You can't play the cards you draw then until your next turn.",
        title = "Your turn",
    ),
    Lesson(
        "If your current goal is in the set you play, you finish it. Everyone else whose current goal is in it is knocked back, and has to do the last goal they finished again. " +
            "So a full house also counts as two pair and three of a kind, and a straight in one suit as a flush. ${if (rules[doubleOption]) "" else "You never finish more than one goal with a set. "}" +
            "You can also play a set that doesn't finish your goal, as long as it knocks someone back. " +
            "Each time a set of yours knocks anyone back, you draw 2 extra cards on your next turn.",
        title = "Knocking back",
        shows = knockingBack(rules),
    ),
    Lesson(
        "A set that counts for both your current goal and the one after it finishes both. The exception is a full house, which never finishes more than one goal.",
        title = "Two goals at once",
        shows = finishingTwo(rules),
    ).takeIf { rules[doubleOption] },
    Lesson(
        "Once you've done a goal again, it's locked, and you can't lose it. " +
            (if (rules[lockOption]) "Finishing a goal also locks the one you finished before it, so you never lose two in a row. " else "") +
            "You can't be knocked back while your last finished goal is locked, or before you've finished any.",
        title = "Locked goals",
        shows = locking(rules),
    ),
    Lesson("The game ends as soon as someone finishes their fifth goal. The others place by how many goals they've finished, and ties share a place."),
    Lesson("If the deck runs out, all the discards but the top one are shuffled into a new deck."),
)

private fun goals(long: Int) = Illustration(
    listOf(Scene(laid(Goal.entries.map { it.card(long) }.faces, deck = Deck.GOALS))),
    "Two pair, such as two 8s and two kings. Three of a kind, such as three 7s. A straight of $long cards in a row, such as 5, 6, 7${if (long == LONG) ", 8 and 9" else " and 8"}. A flush of $long cards of one suit. A full house, such as three queens and two 4s.",
)

private fun theirs(rules: Rules) = Progress().finishing(rules[lockOption]).finishing(rules[lockOption])

private fun Progress.alone(rules: Rules, wasHit: Boolean = false) = TableView(listOf(laid(PileId("goals"), rules.long, wasHit)))

private fun knockingBack(rules: Rules) = Illustration(
    listOf(
        Scene(fan(cards("5H 6C 7D 8S 9H").take(rules.long)), "You play a straight"),
        Scene(theirs(rules).alone(rules), "Another player was on it"),
        Scene(theirs(rules).knockedBack().alone(rules, wasHit = true), "They go back a goal"),
    ),
    "You play a straight. Another player has finished two pair and three of a kind, and is on the straight. Now they have only finished two pair, and have to do three of a kind again.",
    inOrder = true,
)

private fun finishingTwo(rules: Rules) = Illustration(
    listOf(
        Scene(fan(cards("5H 6H 7H 8H 9H").take(rules.long)), "A straight that is a flush too"),
        Scene(theirs(rules).alone(rules), "You're on the straight, then the flush"),
        Scene(theirs(rules).finishing(rules[lockOption]).finishing(rules[lockOption]).alone(rules), "You finish both"),
    ),
    "You are on the straight, and the flush comes after it. You play a straight that is all hearts, and finish both goals.",
    inOrder = true,
)

private fun locking(rules: Rules): Illustration {
    val locksBefore = rules[lockOption]
    val back = theirs(rules).knockedBack()

    return Illustration(
        listOf(Scene(theirs(rules).alone(rules), "Three of a kind locks two pair")).filter { locksBefore } +
            listOf(Scene(back.alone(rules), "Three of a kind again"), Scene(back.finishing(locksBefore).alone(rules), "Now it's locked")),
        (if (locksBefore) "Finishing three of a kind puts a lock on two pair. " else "") + "They have to do three of a kind again. Once they have, it has a lock on it.",
        inOrder = true,
    )
}
