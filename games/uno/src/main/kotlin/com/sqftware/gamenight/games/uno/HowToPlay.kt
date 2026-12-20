package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.games.uno.Uno.CAUGHT
import com.sqftware.gamenight.games.uno.Uno.WRONG
import com.sqftware.gamenight.games.uno.Uno.drawUntil
import com.sqftware.gamenight.games.uno.Uno.fits
import com.sqftware.gamenight.games.uno.Uno.points
import com.sqftware.gamenight.games.uno.Uno.sevenZero
import com.sqftware.gamenight.games.uno.Uno.stack
import com.sqftware.gamenight.games.uno.Uno.target
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

private val wild = ColorCard(CardSign.WILD)
private val wildDraw = ColorCard(CardSign.WILD_DRAW, 4)

private fun number(number: Int, color: CardColor) = ColorCard(CardSign.NUMBER, number, color)

private fun skip(color: CardColor) = ColorCard(CardSign.SKIP, color = color)

private fun drawTwo(color: CardColor) = ColorCard(CardSign.PLUS, 2, color)

private val reverse = ColorCard(CardSign.REVERSE, color = CardColor.GREEN)

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(if (rules[target] == 0) "Be the first to get rid of all your cards." else "Be the first to reach ${rules[target]} points. You score by being the first to get rid of all your cards."),
    Lesson("Play a card that matches the last one's color, number or symbol. A wild goes on anything.", title = "Your turn", shows = matches),
    Lesson(
        if (rules[drawUntil]) {
            "If you can't play, draw until you can, and play that card."
        } else {
            "If you can't play, or don't want to, draw a card. If it can be played, you can play it right away or keep it. If not, your turn is over."
        },
    ),
    Lesson("The colored ones still have to match the last card. After a wild or a wild +${wildDraw.number}, the next card has to match the color you named, or be wild too.", title = "Special cards", shows = specials(rules)),
    Lesson(
        "You can answer a +2 with a +2, or a wild +4 with a wild +4. Then the next player draws all of it, or adds another.",
        title = "Stacking draw cards",
        shows = listOf(drawTwo(CardColor.RED), drawTwo(CardColor.BLUE)).let { twos ->
            Illustration(listOf(Scene(fan(twos), next = backs(twos.sumOf { it.number }))), "A +2 on a +2 makes the next player draw ${twos.sumOf { it.number }}.")
        },
    ).takeIf { rules[stack] },
    Lesson(
        "You aren't supposed to play a wild +4 if you have the color that was asked for, but you can bluff. If one is played on you, you can challenge it. " +
            "If whoever played it was bluffing, they draw ${wildDraw.number}. If not, you draw ${wildDraw.number + WRONG}." + if (rules[stack]) " You can't challenge one that was added to another." else "",
        title = "Challenging a wild +4",
    ),
    Lesson(
        "Say Uno when you're about to have one card left: tap Uno!, then play. If you forget, say it right after. Until the next player moves, anyone can catch you, and you draw $CAUGHT.",
        title = "Saying Uno",
    ),
    Lesson(
        (if (rules[target] == 0) "The others place by what they still hold, the fewest points first." else "If you're the first to get rid of all your cards, you score for every card the others still hold.") +
            " A number card counts its number.",
        title = "Points",
        shows = listOf(number(7, CardColor.RED), skip(CardColor.YELLOW), reverse, drawTwo(CardColor.BLUE), wild, wildDraw).let { cards ->
            Illustration(cards.map { Scene(fan(listOf(it)), "${it.points} points") }, cards.joinToString(postfix = ".") { "${it.points} points for a $it" })
        },
    ),
)

private val matches: Illustration get() {
    val plays = listOf(
        Triple(number(7, CardColor.RED), number(2, CardColor.RED), "Same color"),
        Triple(number(7, CardColor.RED), number(7, CardColor.BLUE), "Same number"),
        Triple(skip(CardColor.RED), skip(CardColor.BLUE), "Same symbol"),
        Triple(number(7, CardColor.RED), wild, "Wild"),
        Triple(number(7, CardColor.RED), number(2, CardColor.GREEN), "No match"),
    )

    return Illustration(
        plays.map { (last, card, why) -> Scene(fan(listOf(last, card)), why, isAllowed = Uno.deal(hands = listOf(emptyList()), deck = emptyList(), discard = listOf(last)).fits(card)) },
        plays.joinToString(" ") { (last, card, why) -> "$why: a $card on a $last." },
    )
}

private fun specials(rules: Rules): Illustration {
    val drawTwo = drawTwo(CardColor.BLUE)
    val named = wild.copy(color = CardColor.BLUE)

    val cards = listOfNotNull(
        skip(CardColor.YELLOW) to "Skip: the next player misses a turn.",
        reverse to "Reverse: turns go around the other way. With two players, it's a skip.",
        drawTwo to "+${drawTwo.number}: the next player draws ${drawTwo.number} and misses a turn.",
        wild to "Wild: you name the color to play next, here blue.",
        wildDraw to "Wild +${wildDraw.number}: you name the color, and the next player draws ${wildDraw.number} and misses a turn.",
        (number(7, CardColor.RED) to "7: you swap hands with a player of your choice.").takeIf { rules[sevenZero] },
        (number(0, CardColor.GREEN) to "0: everyone passes their hand to the next player.").takeIf { rules[sevenZero] },
    )

    return Illustration(
        cards.map { (card, does) ->
            val next = when (card.sign) {
                CardSign.PLUS, CardSign.WILD_DRAW -> backs(card.number)
                CardSign.WILD -> fan(listOf(named))
                else -> null
            }

            Scene(fan(listOf(card)), does, next)
        },
        cards.joinToString(" ") { (_, does) -> does },
    )
}

private fun fan(cards: List<ColorCard?>) = laid(cards, PileLayout.FAN, deck = Deck.OVAL)

private fun backs(count: Int) = fan(List(count) { null })
