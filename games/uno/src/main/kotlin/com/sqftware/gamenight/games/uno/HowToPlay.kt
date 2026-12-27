package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.shuffledTogether
import com.sqftware.gamenight.games.uno.Uno.decks
import com.sqftware.gamenight.games.uno.Uno.drawUntil
import com.sqftware.gamenight.games.uno.Uno.sevenZero
import com.sqftware.gamenight.games.uno.Uno.stack
import com.sqftware.gamenight.games.uno.Uno.target
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

private val wild = ColorCard(CardSign.WILD)
private val wildDraw = ColorCard(CardSign.WILD_DRAW, 4)

internal fun number(number: Int, color: CardColor) = ColorCard(CardSign.NUMBER, number, color)

internal val skip = ColorCard(CardSign.SKIP, color = CardColor.YELLOW)

internal fun drawTwo(color: CardColor) = ColorCard(CardSign.PLUS, 2, color)

internal val reverse = ColorCard(CardSign.REVERSE, color = CardColor.GREEN)

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson((if (rules[target] == 0) "Be the first to get rid of all your cards." else "Be the first to reach ${rules[target]} points. You score by being the first to get rid of all your cards.") + shuffledTogether(rules[decks])),
    Lesson("Play a card that matches the last one's color, number or symbol. A wild goes on anything.", title = "Your turn", shows = Uno.matches(wild)),
    Lesson(
        if (rules[drawUntil]) {
            "If you can't play, or don't want to, draw until you play a card."
        } else {
            "If you can't play, or don't want to, draw a card. If it can be played, you can play it right away or keep it. If not, your turn is over."
        },
    ),
    Lesson("The colored ones still have to match the last card. After a wild or a wild +${wildDraw.number}, the next card has to match the color you named, or be wild too.", title = "Special cards", shows = specials(rules)),
    Lesson(
        "You can answer a +2 with a +2, or a wild +4 with a wild +4. Then the next player draws all of it, or adds another.",
        title = "Stacking draw cards",
        shows = listOf(drawTwo(CardColor.RED), drawTwo(CardColor.BLUE)).let { twos ->
            Illustration(listOf(Scene(Uno.fan(twos), next = Uno.backs(twos.sumOf { it.number }))), "A +2 on a +2 makes the next player draw ${twos.sumOf { it.number }}.")
        },
    ).takeIf { rules[stack] },
    Lesson(
        "You aren't supposed to play a wild +4 if you have the color that was asked for, but you can bluff. If one is played on you, you can challenge it. " +
            "If whoever played it was bluffing, they draw ${wildDraw.number}. If not, you draw ${wildDraw.number + WRONG}." + if (rules[stack]) " You can't challenge one that was added to another." else "",
        title = "Challenging a wild +4",
    ),
    sayingUno,
    Lesson(
        (if (rules[target] == 0) "The others place by what they still hold, the fewest points first." else "If you're the first to get rid of all your cards, you score for every card the others still hold.") +
            " A number card counts its number.",
        title = "Points",
        shows = Uno.worth(number(7, CardColor.RED), skip, reverse, drawTwo(CardColor.BLUE), wild, wildDraw),
    ),
)

internal val sayingUno = Lesson(
    "Say Uno when you're about to have one card left: tap Uno!, then play. If you forget, say it right after. Until the next player moves, anyone can catch you, and you draw $CAUGHT.",
    title = "Saying Uno",
)

internal fun UnoGame.worth(vararg cards: ColorCard) =
    Illustration(cards.map { Scene(fan(listOf(it)), "${it.points} points") }, cards.joinToString(postfix = ".") { "${it.points} points for a $it" })

/** What goes on what, as a [wild] of this deck does on anything. */
internal fun UnoGame.matches(wild: ColorCard) = plays(
    Triple(number(7, CardColor.RED), number(2, CardColor.RED), "Same color"),
    Triple(number(7, CardColor.RED), number(7, CardColor.BLUE), "Same number"),
    Triple(skip.copy(color = CardColor.RED), skip.copy(color = CardColor.BLUE), "Same symbol"),
    Triple(number(7, CardColor.RED), wild, "Wild"),
    Triple(number(7, CardColor.RED), number(2, CardColor.GREEN), "No match"),
) { fits(it) }

/** The last card with one played on it, and why it [isAllowed] or not, for each of [plays]. */
internal fun UnoGame.plays(vararg plays: Triple<ColorCard, ColorCard, String>, isAllowed: UnoState.(ColorCard) -> Boolean) = Illustration(
    plays.map { (last, card, why) -> Scene(fan(listOf(last, card)), why, isAllowed = after(last).isAllowed(card)) },
    plays.joinToString(" ") { (last, card, why) -> "$why: a $card on a $last." },
)

/** With [last] played, and nothing else on the table. */
internal fun UnoGame.after(last: ColorCard) = deal(hands = listOf(emptyList(), emptyList()), deck = emptyList(), discard = listOf(last))

/** What [card] [does], with the cards that it makes someone draw, or what else comes of it [next]. */
internal fun UnoGame.scene(card: ColorCard, does: String, next: TableView? = backs(card.draws).takeIf { card.draws > 0 }) = Scene(fan(listOf(card)), does, next)

internal val UnoGame.skips get() = scene(skip, "Skip: the next player misses a turn.")
internal val UnoGame.reverses get() = scene(reverse, "Reverse: turns go around the other way. With two players, it's a skip.")
internal val UnoGame.swapsHands get() = scene(number(7, CardColor.RED), "7: you swap hands with a player of your choice.")
internal val UnoGame.passesHands get() = scene(number(0, CardColor.GREEN), "0: everyone passes their hand to the next player.")

private fun specials(rules: Rules): Illustration = with(Uno) {
    val drawTwo = drawTwo(CardColor.BLUE)

    listOfNotNull(
        skips,
        reverses,
        scene(drawTwo, "+${drawTwo.number}: the next player draws ${drawTwo.number} and misses a turn."),
        scene(wild, "Wild: you name the color to play next, here blue.", next = fan(listOf(wild.copy(color = CardColor.BLUE)))),
        scene(wildDraw, "Wild +${wildDraw.number}: you name the color, and the next player draws ${wildDraw.number} and misses a turn."),
        swapsHands.takeIf { rules[sevenZero] },
        passesHands.takeIf { rules[sevenZero] },
    ).captioned()
}

internal fun UnoGame.fan(cards: List<ColorCard?>) = laid(cards, PileLayout.FAN, deck = playedWith)

internal fun UnoGame.backs(count: Int) = fan(List(count) { null })
