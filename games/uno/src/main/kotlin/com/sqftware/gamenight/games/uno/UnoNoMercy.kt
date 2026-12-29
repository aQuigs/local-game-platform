package com.sqftware.gamenight.games.uno

import com.sqftware.gamenight.cards.decksFor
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
import com.sqftware.gamenight.table.most

/** Uno Show 'Em No Mercy: with harsher cards, draw cards that add up from player to player, and too many cards in hand putting a player out, unless the table plays on. */
object UnoNoMercy : UnoGame() {
    override val target = RuleOption.Pick("unoNoMercy.target", "Points that win the game", choices = listOf(0, 500, 1000), default = 0, words = mapOf(0 to "One hand"))

    /** How many cards in hand put a player out, where any do. */
    internal const val LIMIT = 25

    val mercy = RuleOption.Switch("unoNoMercy.mercy", "$LIMIT cards put you out", default = true)

    override val name = "Uno No Mercy"
    override val overview = "Uno with the gloves off. Draw cards go up to ten and stack up, and if you ever hold 25 cards, you're out."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val players = 2..MOST_SEATED
    override val usualMost = 6
    override val playedWith = Deck.MERCILESS
    override val options = listOf(mercy, target)
    override val inPlay get() = recordedUnoNoMercy

    override val cards: List<ColorCard> = CardColor.entries.flatMap { color ->
        fun some(count: Int, sign: CardSign, number: Int = 0) = List(count) { ColorCard(sign, number, color) }

        (0..9).flatMap { some(2, CardSign.NUMBER, it) } + some(3, CardSign.PLUS, 2) + some(2, CardSign.PLUS, 4) +
            some(3, CardSign.SKIP) + some(2, CardSign.SKIP_ALL) + some(3, CardSign.REVERSE) + some(3, CardSign.DISCARD_ALL)
    } + List(8) { listOf(ColorCard(CardSign.WILD_REVERSE_DRAW, 4), ColorCard(CardSign.WILD_ROULETTE)) }.flatten() +
        List(4) { listOf(ColorCard(CardSign.WILD_DRAW, 6), ColorCard(CardSign.WILD_DRAW, 10)) }.flatten()

    override fun decks(players: Int, rules: Rules) = decksFor(players, usualMost)

    override fun house(rules: Rules) = House(Stacking.AS_MUCH, drawsUntil = true, sevenZero = true, limit = if (rules[mercy]) LIMIT else Int.MAX_VALUE)

    override fun howToPlay(rules: Rules) = mercilessLessons(rules)

    override val stats = statsWith(
        most("Most drawn at once") { seat ->
            when {
                before.stage == Stage.ANSWER && moveOf(seat)?.isDraw == true -> minOf(before.penalty, house(before.rules).limit - before.table[hand(seat)].size)
                before.stage == Stage.REVEAL && after.stage != Stage.REVEAL && before.turn == seat -> before.table[turnedUp].size
                else -> null
            }
        },
    )
}
