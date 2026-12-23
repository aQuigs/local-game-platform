package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.games.uno.UnoNoMercy.LIMIT
import com.sqftware.gamenight.games.uno.UnoNoMercy.mercy
import com.sqftware.gamenight.games.uno.UnoNoMercy.target
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned

private val reverseDraw = ColorCard(CardSign.WILD_REVERSE_DRAW, 4)
private val roulette = ColorCard(CardSign.WILD_ROULETTE)

private fun drawFour(color: CardColor) = ColorCard(CardSign.PLUS, 4, color)

private fun wildDraw(count: Int) = ColorCard(CardSign.WILD_DRAW, count)

internal fun mercilessLessons(rules: Rules): List<Lesson> {
    val isOneHand = rules[target] == 0
    val isMerciful = rules[mercy]
    val aim = "Be the first to get rid of all your cards" + if (isMerciful) ", or the last player left." else "."
    val counts = when {
        !isOneHand -> "If you win the hand, you score for every card the others still hold${if (isMerciful) ", and $KNOCKED_OUT for each player who is out" else ""}."
        isMerciful -> "Players still in place by what they hold, the fewest points first, ahead of whoever is out."
        else -> "Everyone else places by what they hold, the fewest points first."
    }

    return listOfNotNull(
        Lesson(if (isOneHand) aim else "Be the first to reach ${rules[target]} points. You score by winning a hand. To win it: ${aim.replaceFirstChar(Char::lowercase)}"),
        Lesson(
            "Play a card that matches the last one's color, number or symbol. A wild goes on anything. If you can't play, or don't want to, draw until you play a card.",
            title = "Your turn",
            shows = UnoNoMercy.matches(roulette),
        ),
        Lesson(
            "If a draw card is played on you, you can add one of your own, in any color, that draws as many or more. Then the next player draws all of it, or adds another. Whoever draws misses a turn.",
            title = "Stacking draw cards",
            shows = stacks,
        ),
        Lesson("The colored ones still have to match the last card. After a wild, the next card has to match the color that was named, or be wild too.", title = "Special cards", shows = specials),
        Lesson("With $LIMIT cards or more in your hand, you're out${if (isOneHand) "" else " until the next hand"}.", title = "The mercy rule").takeIf { isMerciful },
        sayingUno,
        Lesson(
            "$counts A number card counts its number.",
            title = "Points",
            shows = UnoNoMercy.worth(number(7, CardColor.RED), skip, drawFour(CardColor.BLUE), roulette, wildDraw(10)),
        ),
    )
}

private val stacks: Illustration get() = with(UnoNoMercy) {
    fun stacked(last: ColorCard, card: ColorCard) =
        Triple(last, card, if (card.draws < last.draws) "${card.draws} is fewer than ${last.draws}" else "Makes ${last.draws + card.draws} to draw")

    plays(
        stacked(drawTwo(CardColor.RED), drawTwo(CardColor.BLUE)),
        stacked(drawFour(CardColor.GREEN), wildDraw(6)),
        stacked(wildDraw(6), drawFour(CardColor.YELLOW)),
    ) { answers(it) }
}

private val specials: Illustration get() = with(UnoNoMercy) {
    val held = listOf(ColorCard(CardSign.DISCARD_ALL, color = CardColor.BLUE), number(3, CardColor.BLUE), number(8, CardColor.BLUE), number(5, CardColor.RED))
    val turnedUp = listOf(number(2, CardColor.YELLOW), number(9, CardColor.RED), number(4, CardColor.GREEN))

    listOf(
        skips,
        scene(ColorCard(CardSign.SKIP_ALL, color = CardColor.RED), "Skip Everyone: you play again."),
        reverses,
        Scene(fan(held), "Discard All: every card of its color in your hand goes with it.", fan(held.leftBy(0))),
        scene(drawFour(CardColor.BLUE), "+2 and +4: the next player draws that many and misses a turn."),
        scene(wildDraw(6), "Wild +6 and +10: you name the color, and the next player draws that many and misses a turn."),
        scene(reverseDraw, "Wild Reverse +4: you name the color, turns go around the other way, and the next player that way draws 4 and misses a turn. With two players, that's you."),
        scene(roulette, "Color Roulette: the next player names a color, here green, turns cards over until one comes, takes them all and misses a turn.", next = fan(turnedUp)),
        swapsHands,
        passesHands,
    ).captioned()
}
