package com.sqftware.gamenight.games.kickback

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.fan
import com.sqftware.gamenight.games.kickback.Kickback.decksOption
import com.sqftware.gamenight.games.kickback.Kickback.handOf
import com.sqftware.gamenight.games.kickback.Kickback.lockOption
import com.sqftware.gamenight.games.kickback.Kickback.goesToFinal
import com.sqftware.gamenight.games.kickback.Kickback.long
import com.sqftware.gamenight.games.kickback.Kickback.offered
import com.sqftware.gamenight.games.kickback.Kickback.picks
import com.sqftware.gamenight.games.kickback.Kickback.severalOption
import com.sqftware.gamenight.games.kickback.Kickback.shared
import com.sqftware.gamenight.games.kickback.Kickback.toFinish
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.faces
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.numeral
import com.sqftware.gamenight.table.ordinal

/** Which goals each player has. */
private fun whose(rules: Rules): String = when {
    rules.picks == 0 -> "Everyone has the same ${numeral(rules.toFinish)}"
    rules.shared == 0 -> "You pick all of yours from the same ${numeral(rules.offered)} as everyone else"
    else -> "${capitalized(numeral(rules.shared))} of them ${if (rules.shared == 1) "is" else "are"} the same for everyone, and you pick the other ${numeral(rules.picks)}"
}

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Be the first to finish ${numeral(rules.toFinish)} goals, dealt by chance from twelve. ${whose(rules)}. You choose the order you do yours in."),
    Lesson(
        "These ten goals are sets of cards. Four of a kind counts as two pairs. A straight can be of any suits, and a flush of any ranks, and each takes ${rules.long} cards. " +
            "In a straight, an ace goes below a 2 or above a king, but never between the two. A suited 21 is exactly 3 cards of one suit that add up to 21, where a jack, queen or king is 10, and an ace is 1 or 11. " +
            "Eight of one color are all red or all black. Four face cards are any mix of jacks, queens and kings, and six evens are any mix of 2s, 4s, 6s, 8s and 10s. The other two goals are Kicker and Jump Ahead, which come further down.",
        title = "The goals",
        shows = goals(rules.long),
    ),
    Lesson(
        "With two or three players, everyone gets ${handOf(2)} cards. With four or more, everyone gets ${handOf(4)}${rules[decksOption].let { if (it == 1) ", from more decks" else ". ${capitalized(numeral(it))} decks are used" }}. " +
            (if (rules.picks == 0) "Look at your cards, then put your goals in order: " else "Look at your cards, then tap ${numeral(rules.picks)} of the ${numeral(rules.offered)} goals on offer to pick them. Next, put all ${numeral(rules.toFinish)} of your goals in any order: ") +
            "drag a goal onto the one to swap it with, or tap both. Hold a goal to read what counts for it. During the game, a tap shows that too. Nobody sees your ${if (rules.picks == 0) "" else "goals or their "}order until everyone has tapped Ready. Then one card is turned up to start the discards, and chance picks who goes first. The first goal you haven't finished is your current goal.",
        title = "The start",
        shows = if (rules.picks > 0) picking(rules) else null,
    ),
    Lesson(
        "First, draw 2 cards, one at a time, each from the deck or the top of the discards. In the first round only, the second player draws 3, and everyone after them draws 4. " +
            "Next, play as many sets as you like, one at a time. The last set played lies face up, and nobody can draw from it. " +
            "To end your turn, discard or draw, all at once, to have as many cards as you were dealt. You draw them from the deck only, and can't play them until your next turn.",
        title = "Your turn",
    ),
    Lesson(
        "What you play has to be a set for a goal that you finish with it, or that it knocks someone back on, with no cards left over. Any other goals that are in it count too, as two pair and three of a kind do in a full house, or a flush in a straight of one suit. " +
            "If your current goal is in it, you finish that goal. Everyone else whose current goal it would finish is knocked back, and has to do the last goal they finished again. ${if (rules[severalOption]) "" else "You never finish more than one goal with a set. "}" +
            "Each time a set of yours knocks anyone back, you draw 2 extra cards on your next turn.",
        title = "Knocking back",
        shows = knockingBack(rules),
    ),
    Lesson(
        "To finish Kicker, play a set that is another player's current goal, even if that player can't be knocked back. If no other player's current goal is a set of cards, a set for any goal that anyone has will do. " +
            "While you're on Kicker, a set that would finish it knocks you back, even if it's the current goal of whoever plays it. Kicker can't be your first goal, and it's never dealt to two players.",
        title = "Kicker",
        shows = kicker(rules),
    ),
    Lesson(
        "To finish Jump Ahead, play the set for your final goal. " +
            (if (rules.goesToFinal) "You still have to do that goal when you get to it, maybe with the same set. It can't be one of your last two goals. " else "You still have to do that goal again when you get to it. It can't be your final goal. ") +
            "If your final goal is Kicker, play a set that would finish Kicker. For another player's Kicker, your final goal counts as your current goal while you're on Jump Ahead, unless it's Kicker.",
        title = "Jump Ahead",
        shows = jumpAhead(rules),
    ),
    Lesson(
        "A set finishes your current goal and as many of those right after it as it has in it, one after the other. It also knocks someone back again for as long as the goal they fall back to is in it. " +
            if (rules.goesToFinal) "It can count for both Jump Ahead and the final goal, if every goal between them is in it too." else "It never counts for both Jump Ahead and the final goal.",
        title = "Several goals at once",
        shows = finishingSeveral(rules),
    ).takeIf { rules[severalOption] },
    Lesson(
        "Once you've done a goal again, it's locked, and you can't lose it. " +
            (if (rules[lockOption]) "Finishing a goal also locks the one you finished before it, so you never lose two in a row. " else "") +
            "You can't be knocked back while your last finished goal is locked, or before you've finished any. An open lock marks a goal you've done once, even if you've lost it since.",
        title = "Locked goals",
        shows = locking(rules),
    ),
    Lesson("The game ends as soon as someone finishes their ${ordinal(rules.toFinish)} goal. The others place by how many goals they've finished, and ties share a place."),
    Lesson("If the deck runs out, all the sets and the discards but the top one are shuffled into a new deck."),
)

private fun laidOut(goals: List<Goal>, long: Int) = laid(goals.map { it.card(long) }.faces, deck = Deck.GOALS)

private fun goals(long: Int) = Illustration(
    Goal.entries.filter { it.isSet }.map { Scene(laidOut(listOf(it), long)) },
    "Two pair: two 8s and two kings. Three of a kind: three 7s. A straight: ${if (long == LONG) "5, 6, 7, 8 and 9" else "5, 6, 7 and 8"}. A flush: $long hearts. A full house: three queens and two 4s. " +
        "Three pair: two 5s, two 9s and two kings. A suited 21: the 4, 7 and king of spades. Eight of one color: 8 red cards. Four face cards: a jack, two queens and a king. Six evens: a 2, two 4s, a 6, an 8 and a 10.",
)

/** As a game may have them dealt, the shared ones first. */
private val dealt = listOf(
    Goal.TWO_PAIR, Goal.STRAIGHT, Goal.SIX_EVENS, Goal.FLUSH, Goal.SUITED_21, Goal.FOUR_FACE_CARDS,
    Goal.KICKER, Goal.THREE_PAIR, Goal.FULL_HOUSE, Goal.JUMP_AHEAD, Goal.THREE_OF_A_KIND,
)

private fun picking(rules: Rules): Illustration {
    val shared = dealt.take(rules.shared)
    val offered = dealt.drop(rules.shared).take(rules.offered)
    fun List<Goal>.said() = map { it.says }.listed()

    return Illustration(
        listOfNotNull(
            Scene(laidOut(shared, rules.long), "Everyone has ${if (rules.shared == 1) "this one" else "these ${numeral(rules.shared)}"}").takeIf { shared.isNotEmpty() },
            Scene(laidOut(offered, rules.long), "Pick ${numeral(rules.picks)} of these ${numeral(rules.offered)}"),
        ),
        (if (shared.isEmpty()) "" else "Everyone has ${shared.said()}. ") + "${offered.said().replaceFirstChar(Char::titlecase)} are on offer, and each player picks ${numeral(rules.picks)} of them.",
    )
}

private val flush = cards("2H 6H 9H JH AH")

/** What a picture's goals are filled up with, as many as there have to be. */
private val further = listOf(Goal.TWO_PAIR, Goal.STRAIGHT, Goal.FULL_HOUSE, Goal.THREE_PAIR, Goal.SIX_EVENS)

/** On the last of [first], with those before it finished, and with [last] as the final goal. */
private fun lane(rules: Rules, vararg first: Goal, last: Goal) =
    Progress(first.toList() + (further - first.toSet()).take(rules.toFinish - first.size - 1) + last, first.size - 1)

private fun kicker(rules: Rules) = Illustration(
    listOf(
        Scene(lane(rules, Goal.STRAIGHT, Goal.FLUSH, last = Goal.KICKER).alone(rules), "Another player is on a flush"),
        Scene(fan(flush.take(rules.long)), "You play one"),
        Scene(lane(rules, Goal.TWO_PAIR, Goal.KICKER, last = Goal.FLUSH).finishing(rules[lockOption]).alone(rules, moved = 1), "You finish Kicker"),
    ),
    "Another player is on a flush, and you are on Kicker. You play a flush, and finish Kicker.",
    inOrder = true,
)

private fun jumpAhead(rules: Rules) = Illustration(
    listOf(
        Scene(lane(rules, Goal.JUMP_AHEAD, last = Goal.FLUSH).alone(rules), "Your final goal is a flush"),
        Scene(fan(flush.take(rules.long)), "You play one"),
        Scene(lane(rules, Goal.JUMP_AHEAD, last = Goal.FLUSH).finishing(rules[lockOption]).alone(rules, moved = 1), "You finish Jump Ahead"),
    ),
    "You are on Jump Ahead, and your final goal is a flush. You play a flush, and finish Jump Ahead. The flush is still to be done.",
    inOrder = true,
)

private fun theirs(rules: Rules) = Progress(Goal.entries.take(rules.toFinish)).finishing(rules[lockOption]).finishing(rules[lockOption])

/** On a straight with a flush after it, however few goals there are. */
private fun onTwo(rules: Rules) = Progress(Goal.entries.drop(1).take(rules.toFinish)).finishing(rules[lockOption])

private fun Progress.alone(rules: Rules, moved: Int = 0) = TableView(listOf(laid(PileId("goals"), rules.long, moved)))

private fun knockingBack(rules: Rules) = Illustration(
    listOf(
        Scene(fan(cards("5H 6C 7D 8S 9H").take(rules.long)), "You play a straight"),
        Scene(theirs(rules).alone(rules), "Another player was on it"),
        Scene(theirs(rules).knockedBack().alone(rules, moved = -1), "They go back a goal"),
    ),
    "You play a straight. Another player has finished two pair and three of a kind, and is on the straight. Now they have only finished two pair, and have to do three of a kind again.",
    inOrder = true,
)

private fun finishingSeveral(rules: Rules) = Illustration(
    listOf(
        Scene(fan(cards("5H 6H 7H 8H 9H").take(rules.long)), "A straight that is a flush too"),
        Scene(onTwo(rules).alone(rules), "You're on the straight, then the flush"),
        Scene(onTwo(rules).finishing(rules[lockOption]).finishing(rules[lockOption]).alone(rules, moved = 2), "You finish both"),
    ),
    "You are on the straight, and the flush comes after it. You play a straight that is all hearts, and finish both goals.",
    inOrder = true,
)

private fun locking(rules: Rules): Illustration {
    val locksBefore = rules[lockOption]
    val back = theirs(rules).knockedBack()

    return Illustration(
        listOf(Scene(theirs(rules).alone(rules), "Three of a kind locks two pair")).filter { locksBefore } +
            listOf(Scene(back.alone(rules), "Three of a kind again"), Scene(back.finishing(locksBefore).alone(rules, moved = 1), "Now it's locked")),
        (if (locksBefore) "Finishing three of a kind closes the lock on two pair. " else "") + "They have to do three of a kind again. Once they have, its lock is closed.",
        inOrder = true,
    )
}
