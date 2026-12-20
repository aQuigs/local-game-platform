package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.paragraphs

/** [TwentyOne] as most know it. */
object Blackjack : TwentyOne() {
    /** The smallest bets pay 3:2 in whole chips. */
    override val limits = Limits("blackjack", fewest = 100, smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("blackjack.shoe", "Decks", choices = listOf(1, 2, 4, 6, 8), default = 6)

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
    override val players = 1..5
    override val inPlay = MidGame(12, deal = 2)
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

    override fun howToPlay(rules: Rules) = opening(rules) + paragraphs(
        betting(rules) + " Number cards count what they say, jacks, queens and kings 10, and aces 1 or 11, whichever is better.",
        "An ace with a 10 or a face card, as your first two cards, is a blackjack: it pays ${blackjackPaysOption.said(rules[blackjackPaysOption])} at once, unless the dealer has one too.",
        insuring(rules),
        "With an ace, a 10 or a face card showing, the dealer checks the hidden card before anyone plays. On a blackjack the hand is over, and only another blackjack ties it.",
        "On your turn, hit to take a card or stand to stop. Go over $BEST and you lose your bet at once. " +
            "Double, as your first move${if (rules[doubleOption] == 0) "" else " and only on ${doubleOption.said(rules[doubleOption])}"}, doubles your bet for exactly one more card.",
        "With two cards that count the same, you can split them into two hands, the second with a bet as big as the first. Each gets its second card when its turn comes, and you can split again, up to $MOST_HANDS hands. Split aces get no more cards than that."
            .takeIf { rules[splitOption] },
        "Surrender, as your first move, gives up your hand for half your bet back.".takeIf { rules[surrenderOption] },
        dealing(rules) + " Beat the dealer and you win as much as you bet. ${if (rules[tiesOption]) "Tie and you lose, unless you both have a blackjack" else "Tie and you get your bet back"}.",
        "Five cards that don't go over $BEST win at once, whatever the dealer has.".takeIf { rules[fiveCardsOption] },
        shuffling(rules),
    )
}
