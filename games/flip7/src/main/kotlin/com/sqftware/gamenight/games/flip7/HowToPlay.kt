package com.sqftware.gamenight.games.flip7

import com.sqftware.gamenight.games.flip7.Flip7.chances
import com.sqftware.gamenight.games.flip7.Flip7.playOn
import com.sqftware.gamenight.games.flip7.Flip7.targetOption
import com.sqftware.gamenight.games.flip7.Flip7.vengeance
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Be the first to ${rules[targetOption]} points. If there's a tie for the most, play another round."),
    Lesson(
        "On your turn, hit to flip a card, or stay to keep what you have. The numbers you flip score what they say. But if you get a number you already have, you bust: nothing for the round.",
        title = "Your turn",
        shows = flips(rules),
    ),
    Lesson(
        "There's one 1 in the deck, two 2s, and so on up to ${if (rules[vengeance]) "thirteen 13s" else "twelve 12s"}, so the bigger a number is, the likelier it comes up again. There's one 0.",
    ),
    Lesson(
        "If you get seven different numbers, ${if (rules[playOn]) "you" else "the round ends at once and you"} get $BONUS extra points${if (rules.isBrutal) " or, if you like, take them from someone else" else ""}. " +
            if (rules[playOn]) "You can still flip more, but if you bust, you lose those too. The round ends when nobody is still in." else "Otherwise it ends when nobody is still in.",
        title = "Seven numbers",
        shows = seven(rules),
    ),
) + if (rules[vengeance]) vengeful(rules) else listOf(
    Lesson("+2 to +10 add to your score, and ×2 doubles your numbers first. Neither counts toward seven.", title = "Extra points", shows = extras(rules)),
    Lesson(
        "Give a Freeze or a Flip Three to anyone still in, even yourself. Any Freeze or Flip Three among the three cards flipped waits until all three are. " +
            if (rules[chances]) "Keep every Second Chance you get: each saves you once." else "Keep a Second Chance, but if you get another, give it to someone without one.",
        title = "Action cards",
        shows = cards(
            action(CardSign.FREEZE) to "The player you give it to keeps their points and is out of the round.",
            action(CardSign.FLIP, 3) to "The player you give it to has to flip three cards.",
            action(CardSign.HEART) to "If you'd bust, you lose this and the card that came up again instead.",
        ),
    ),
)

private fun vengeful(rules: Rules) = listOf(
    Lesson("No cards are safe: others can get at yours until you bust, even after you stay."),
    Lesson(
        "Three of the numbers do more than score.",
        title = "Special numbers",
        shows = cards(
            number(0) to "You score nothing and can't stay until you get seven.",
            action(CardSign.UNLUCKY, 7) to "You lose all your other cards.",
            action(CardSign.LUCKY, 13) to "You can have another 13, and both count toward seven.",
        ),
    ),
    Lesson(
        "Give these to ${if (rules.isBrutal) "anyone" else "anyone who hasn't bust"}. ${if (rules.isBrutal) "A round can cost you points." else "A round never costs you points."}",
        title = "Lost points",
        shows = cards(
            action(CardSign.MINUS, 4) to "−2 to −10 come off the score of the player you give one to.",
            action(CardSign.DIVIDE, 2) to "The player you give it to has their numbers halved first.",
        ),
    ),
    Lesson(
        "Give a Just One More or a Flip Four to anyone who hasn't bust. Whatever among the four cards flipped isn't a number waits until all four are.",
        title = "Action cards",
        shows = cards(
            action(CardSign.ONE_MORE) to "The player you give it to has to flip a card and then stay.",
            action(CardSign.FLIP, 4) to "The player you give it to has to flip four cards.",
            action(CardSign.SWAP) to "Switch a card of any player's with a card of another's.",
            action(CardSign.STEAL) to "Take anyone's card, or give this to someone who then has to.",
            action(CardSign.DISCARD) to "Get rid of anyone's card.",
        ),
    ),
)

private fun action(sign: CardSign, number: Int = 0) = ColorCard(sign, number)

private fun row(cards: List<ColorCard>) = laid(cards, deck = Deck.DECO)

private fun numbers(vararg numbers: Int) = numbers.map { number(it) }

private fun flips(rules: Rules): Illustration {
    val (had, again) = numbers(5, 11, 8) to number(11)
    val bust = had + again
    val score = "${points(had, emptyList(), rules)} points so far."
    val clash = bust.clash?.let { "Another ${bust[it].number}: you bust." }.orEmpty()

    return Illustration(listOf(Scene(row(had), score), Scene(row(bust), clash)), "${had.joinToString()}: $score ${bust.joinToString()}: $clash")
}

private fun seven(rules: Rules): Illustration {
    val seven = numbers(1, 4, 5, 8, 9, 10, 12)
    val total = points(seven, emptyList(), rules)
    val score = "${total - BONUS} + $BONUS = $total"

    return Illustration(listOf(Scene(row(seven), score)), "${seven.joinToString()}: $score points.")
}

private fun extras(rules: Rules): Illustration {
    val numbers = numbers(5, 11)
    val scenes = listOf(listOf(action(CardSign.PLUS, 4)), listOf(action(CardSign.PLUS, 4), action(CardSign.TIMES, 2))).map { others ->
        Scene(row(numbers + others), "${points(numbers, others, rules)} points")
    }

    return Illustration(scenes, "5, 11 and +4: ${scenes[0].caption}. 5, 11, +4 and ×2: ${scenes[1].caption}.")
}

/** What each card does, and those it has someone flip. */
private fun cards(vararg does: Pair<ColorCard, String>) = Illustration(
    does.map { (card, what) ->
        val flipped = when (card.sign) {
            CardSign.FLIP -> card.number
            CardSign.ONE_MORE -> 1
            else -> 0
        }

        Scene(row(listOf(card)), what, next = if (flipped == 0) null else laid(List(flipped) { null }, PileLayout.FAN, deck = Deck.DECO))
    },
    does.joinToString(" ") { (card, what) -> "${card.title}: $what" },
)
