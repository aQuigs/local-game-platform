package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.decksOption
import com.sqftware.gamenight.table.Before
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count

/** Uno as it has long been played. */
object Uno : UnoGame() {
    val stack = RuleOption.Switch("uno.stack", "Stack draw cards", default = false)
    val drawUntil = RuleOption.Switch("uno.drawUntil", "Draw until you can play", default = false)
    val sevenZero = RuleOption.Switch("uno.sevenZero", "7 swaps hands, 0 passes them", default = false)
    val decks = decksOption("uno.decks") { it * 10 }.copy(before = Before.As(1))
    override val target = RuleOption.Pick("uno.target", "Points that win the game", choices = listOf(0, 200, 500), default = 0, words = mapOf(0 to "One hand"))

    override val name = "Uno"
    override val overview = "Match the color or the number. Skip, reverse and draw four your friends, and don't forget to say Uno when you have one card left."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val players = 2..MOST_SEATED
    override val usualMost = 10
    override val playedWith = Deck.OVAL
    override val options = listOf(stack, drawUntil, sevenZero, decks, target)
    override val inPlay get() = recordedUno

    override val cards: List<ColorCard> = CardColor.entries.flatMap { color ->
        val numbers = (0..9).map { ColorCard(CardSign.NUMBER, it, color) }
        val actions = listOf(ColorCard(CardSign.SKIP, color = color), ColorCard(CardSign.REVERSE, color = color), ColorCard(CardSign.PLUS, 2, color))

        numbers + numbers.drop(1) + actions + actions
    } + List(4) { listOf(ColorCard(CardSign.WILD), ColorCard(CardSign.WILD_DRAW, 4)) }.flatten()

    override fun decks(players: Int, rules: Rules) = rules[decks]

    override fun house(rules: Rules) = House(if (rules[stack]) Stacking.ALIKE else Stacking.NONE, drawsUntil = rules[drawUntil], sevenZero = rules[sevenZero], challenges = true)

    override fun howToPlay(rules: Rules) = lessons(rules)

    override val stats = statsWith(
        count("Bluffs") { seat -> this.seat == seat && starts { it.bluff == true } },
        count("Bluffs caught") { seat -> moveOf(seat) == challenge && before.bluff == true },
    )
}
