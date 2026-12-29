package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Traits

/** [TwentyOne] as most know it. */
object Blackjack : TwentyOne() {
    /** The smallest bets pay 3:2 in whole chips. */
    override val limits = Limits("blackjack", smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("blackjack.shoe", "Decks", choices = listOf(1, 2, 4, 6, 8), default = 6, most = mapOf(1 to HANDS_A_DECK, 2 to 2 * HANDS_A_DECK))

    /** The penetration: in hundredths of the cards. */
    val shuffleOption =
        RuleOption.Pick("blackjack.penetration", "Dealt before a shuffle", choices = listOf(0, 50, 65, 75, 85), default = 75, words = mapOf(0 to "One hand") + listOf(50, 65, 75, 85).associateWith { "$it%" })

    /** In hundredths of the bet. */
    val blackjackPaysOption = RuleOption.Pick("blackjack.blackjackPays", "Blackjack pays", choices = listOf(150, 120, 100), default = 150, words = blackjackPays)

    /** The lowest total that may be doubled, where not just any may. */
    val doubleOption = RuleOption.Pick("blackjack.double", "Double on", choices = listOf(0, 9, 10), default = 0, words = mapOf(0 to "Any", 9 to "9–11", 10 to "10–11"))
    val splitOption = RuleOption.Switch("blackjack.split", "Split pairs", default = true)
    val surrenderOption = RuleOption.Switch("blackjack.surrender", "Surrender for half your bet", default = false)
    val insuranceOption = RuleOption.Switch("blackjack.insuring", "Insurance against an ace", default = true)
    val fiveCardsOption = RuleOption.Switch("blackjack.fiveCards", "Five cards win", default = false)
    val softOption = RuleOption.Switch("blackjack.soft", "Dealer hits a soft 17", default = false)
    val tiesOption = RuleOption.Switch("blackjack.ties", "Dealer wins ties", default = false)

    override val name = "Blackjack"
    override val overview = "Get closer to 21 than the dealer without going over. Hit, stand, double or split, and hope for an ace and a ten."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val players = 1..MOST_SEATED
    override val usualMost = 7
    override val inPlay get() = recordedBlackjack
    override val glimpse = MidGame(4, deal = 1, seats = 1)
    override val options = limits.options + listOf(
        decksOption,
        shuffleOption,
        blackjackPaysOption,
        doubleOption,
        splitOption,
        surrenderOption,
        insuranceOption,
        fiveCardsOption,
        softOption,
        tiesOption,
    )

    private const val HIGHEST_DOUBLE = 11

    override fun house(rules: Rules) = House(
        decks = rules[decksOption],
        dealt = rules[shuffleOption],
        blackjackPays = rules[blackjackPaysOption],
        doubles = if (rules[doubleOption] == 0) 0..BEST else rules[doubleOption]..HIGHEST_DOUBLE,
        splits = rules[splitOption],
        takesSurrender = rules[surrenderOption],
        insures = rules[insuranceOption],
        winsOnFive = rules[fiveCardsOption],
        hitsSoft = rules[softOption],
        winsTies = rules[tiesOption],
    )

    override fun pack(rules: Rules) = pack(rules[decksOption])

    override fun howToPlay(rules: Rules) = lessons(rules, house(rules))
}
