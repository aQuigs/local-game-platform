package com.sqftware.gamenight.games.hanabi

import com.sqftware.gamenight.games.hanabi.Hanabi.CLUES
import com.sqftware.gamenight.games.hanabi.Hanabi.OFF
import com.sqftware.gamenight.games.hanabi.Hanabi.ONE_OF_EACH
import com.sqftware.gamenight.games.hanabi.Hanabi.WILD
import com.sqftware.gamenight.games.hanabi.Hanabi.multicolorOption
import com.sqftware.gamenight.games.hanabi.Hanabi.pastCluesOption
import com.sqftware.gamenight.games.hanabi.Hanabi.stormsOption
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.part

private val you = Seat(0)
private val other = Seat(1)

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Put on a fireworks show together. Each color is a firework that goes up from 1 to $HIGHEST, and every card you add is a point."),
    Lesson("You see everyone's cards but your own. All that may be said about anyone's cards is the clues you give, so say nothing else, in the chat either."),
    Lesson(
        "Use a clue token to tell another player which of their cards are of one color, or have one number. You always point out all of them, and there has to be at least one. Tap one of their cards, then what to say about it. " +
            if (rules[pastCluesOption]) "It stays marked on the cards." else "Nothing stays marked on the cards, so remember it.",
        title = "Give a clue",
        shows = clue(Clue.OfNumber(1), rules),
    ),
    Lesson(
        "Pick one of your cards and tap Discard to get a clue token back. You can't while all $CLUES are there. Mind what's gone: each color has only these cards.",
        title = "Discard",
        shows = all(FireworkColor.RED, rules),
    ),
    Lesson(
        "Pick one of your cards and tap Play. If it's the next one of its color, it goes on that firework. If not, it's discarded and a storm token turns over. " + when (val storms = rules[stormsOption]) {
            1 -> "There's only one, and then the show is over with no points."
            else -> "Once ${if (storms == 2) "both" else "all $storms"} have, the show is over with no points."
        },
        title = "Play a card",
        shows = plays(rules),
    ),
    Lesson("A $HIGHEST finishes its firework, and gets you a clue token back too."),
    multicolored(rules),
    Lesson(
        "Whoever discards or plays a card draws another. Once the last one is drawn, everyone has one more turn, and so does whoever drew it. The most you can get is ${Hanabi.colors(rules).size * HIGHEST} points.",
        title = "The end",
    ),
)

private fun multicolored(rules: Rules): Lesson? {
    val (text, shows) = when (rules[multicolorOption]) {
        OFF -> return null
        WILD -> "They're a firework of their own, with as many cards as any other. But nobody can say that a card is multicolor: it's one of every color you name." to clue(Clue.OfColor(FireworkColor.RED), rules)
        ONE_OF_EACH -> "They're a sixth color, to give clues about like any other, but with only one card of each number." to all(FireworkColor.MULTICOLOR, rules)
        else -> "They're a sixth color like any other." to all(FireworkColor.MULTICOLOR, rules)
    }

    return Lesson(text, title = "Multicolor cards", shows = shows)
}

private fun all(color: FireworkColor, rules: Rules): Illustration {
    val cards = Hanabi.pack(rules).filter { it.printed.color == color }
    val numbers = cards.groupingBy { it.printed.number }.eachCount().map { (number, many) -> if (many == 1) "one $number" else "$many ${number}s" }

    return Illustration(listOf(Scene(laid(cards, deck = Hanabi.playedWith))), "Of ${color.word}: ${numbers.joinToString()}.")
}

/** A player's cards as they are told this [clue]. */
private fun clue(clue: Clue, rules: Rules): Illustration {
    val third = if (rules[multicolorOption] == WILD) HanabiCard(FireworkColor.MULTICOLOR, 2) else HanabiCard(FireworkColor.GREEN, 2)
    val hand = listOf(HanabiCard(FireworkColor.RED, 1), HanabiCard(FireworkColor.BLUE, 4), third, HanabiCard(FireworkColor.WHITE, 1), HanabiCard(FireworkColor.RED, 3))
    val told = Hanabi.laidOut(listOf(emptyList(), hand), hand, rules = rules).after(Hanabi.clue(other, 0, clue))

    return Illustration(listOf(Scene(told.seen(told.ground.hand(0)))), "Of ${hand.joinToString()}, \"${clue.word}\" points out ${hand.filter { clue.fits(it, hasWild = true) }.map { "$it" }.listed()}.")
}

private fun plays(rules: Rules): Illustration {
    val hand = listOf(HanabiCard(FireworkColor.YELLOW, 3), HanabiCard(FireworkColor.RED, 3))
    val before = Hanabi.laidOut(listOf(hand, hand), hand, mapOf(FireworkColor.RED to 1, FireworkColor.YELLOW to 2), rules)

    fun HanabiState.both() = seen(ground.firework(FireworkColor.RED), ground.firework(FireworkColor.YELLOW))

    return listOf(
        Scene(before.both(), "The yellow 3 is next.", next = before.after(Hanabi.play(you, 0)).both()),
        Scene(before.both(), "The red 3 isn't.", next = before.after(Hanabi.play(you, 1)).seen(before.ground.storms)),
    ).captioned()
}

private fun HanabiState.after(move: Move) = Hanabi.choices(this, turn).first { it.move == move }.effect(move).let { Hanabi.onward(it) ?: it }

private fun HanabiState.seen(from: PilePlace.Cell, to: PilePlace.Cell = from): TableView = Hanabi.view(this, you).part(from.column..to.column, from.row..to.row)
