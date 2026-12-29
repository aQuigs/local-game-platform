package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.Traits

/** [TwentyOne] without the 10s, for which the house makes up by how freely it is played and what a 21 pays. */
object Spanish21 : TwentyOne() {
    /** The smallest bets pay 3:2 in whole chips. */
    override val limits = Limits("spanish21", smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("spanish21.decks", "Decks", choices = listOf(6, 8), default = 6)
    val matchOption = RuleOption.Switch("spanish21.match", "Match the Dealer bet", default = true)
    val insuranceOption = RuleOption.Switch("spanish21.insurance", "Insurance against an ace", default = true)
    val softOption = RuleOption.Switch("spanish21.soft", "Dealer hits a soft 17", default = false)

    override val name = "Spanish 21"
    override val overview = "Blackjack without the tens but with more ways to win. A player's 21 always beats the dealer's, and some pay a bonus."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val players = 1..MOST_SEATED
    override val usualMost = 7
    override val options = limits.options + listOf(decksOption, matchOption, insuranceOption, softOption)
    override val inPlay get() = recordedSpanish21
    override val glimpse = MidGame(14, seats = 1)

    private fun matching(rules: Rules) = if (rules[decksOption] == 6) Matching(rank = 4, suited = 9) else Matching(rank = 3, suited = 12)

    override fun house(rules: Rules) = House(
        decks = rules[decksOption],
        doublesLate = true,
        isRescued = true,
        splitAcesPlay = true,
        takesSurrender = true,
        insures = rules[insuranceOption],
        hitsSoft = rules[softOption],
        isBestSafe = true,
        matching = matching(rules).takeIf { rules[matchOption] },
    )

    override fun pack(rules: Rules) = pack(rules[decksOption]).filter { it.rank != Rank.TEN }

    override fun pays(cards: List<Card>): Int {
        val ranks = cards.map { it.rank }.sorted()
        val suit = cards.map { it.suit }.distinct().singleOrNull()

        return when {
            ranks == List(3) { Rank.SEVEN } || ranks == listOf(Rank.SIX, Rank.SEVEN, Rank.EIGHT) -> if (suit == Suit.SPADES) 300 else if (suit != null) 200 else 150
            cards.size >= 7 -> 300
            cards.size == 6 -> 200
            cards.size == 5 -> 150
            else -> 100
        }
    }

    override fun howToPlay(rules: Rules) = lessons(rules, house(rules))
}
