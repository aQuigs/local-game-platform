package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Limits
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.paragraphs

/** [TwentyOne] without the 10s, for which the house makes up by how freely it is played and what a 21 pays. */
object Spanish21 : TwentyOne() {
    /** The smallest bets pay 3:2 in whole chips. */
    override val limits = Limits("spanish21", fewest = 200, smallest = listOf(10, 50, 100, 1_000, 10_000))
    val decksOption = RuleOption.Pick("spanish21.decks", "Decks", choices = listOf(6, 8), default = 6)
    val matchOption = RuleOption.Switch("spanish21.match", "Match the Dealer bet", default = true)
    val insuranceOption = RuleOption.Switch("spanish21.insurance", "Insurance against an ace", default = true)
    val softOption = RuleOption.Switch("spanish21.soft", "Dealer hits a soft 17", default = false)

    override val name = "Spanish 21"
    override val players = 1..5
    override val options = limits.options + listOf(decksOption, matchOption, insuranceOption, softOption)
    override val inPlay = MidGame(90, deal = 1)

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

    override fun howToPlay(rules: Rules) = opening(rules) + paragraphs(
        "It's blackjack without the 10s: only jacks, queens and kings count 10. Other cards count what they say, and aces 1 or 11, whichever is better.",
        betting(rules),
        "A $BEST of yours always wins, and at once. An ace with a face card, as your first two cards, is a blackjack and pays 3:2, even if the dealer has one too.",
        "Some ways to a $BEST pay more, unless you doubled: five cards or more, 6-7-8 and 7-7-7. With those last two in one suit, they pay even more, and the most in spades.",
        matching(rules).run {
            "Before the cards come, you can also bet ${rules[limits.smallestBetOption].grouped} that one of your first two cards will match the one that the dealer shows. Each that does pays $rank:1, or $suited:1 if its suit matches too."
        }.takeIf { rules[matchOption] },
        insuring(rules),
        "With an ace or a face card showing, the dealer checks the hidden card before anyone plays. On a blackjack the hand is over.",
        "On your turn, hit to take a card or stand to stop. Go over $BEST and you lose your bet at once. Surrender, as your first move, gives up your hand for half your bet back.",
        "Double at any time, for twice your bet and exactly one more card. If you don't like that card, rescue takes back half of the doubled bet and gives up the rest.",
        "With two cards that count the same, you can split them into two hands, the second with a bet as big as the first. Each gets its second card when its turn comes, and you can split again, up to $MOST_HANDS hands.",
        dealing(rules) + " Beat the dealer and you win as much as you bet. Tie and you get your bet back.",
        shuffling(rules),
    )

    override fun worths(rules: Rules) = listOf(
        worth("Blackjack", "3:2", listOf(Card(Rank.ACE, Suit.HEARTS), Card(Rank.KING, Suit.CLUBS))),
        worth("7 cards or more", "3:1"),
        worth("6 cards", "2:1"),
        worth("5 cards", "3:2"),
        worth("6-7-8 or 7-7-7", "3:2", listOf(Suit.CLUBS, Suit.DIAMONDS, Suit.SPADES).map { Card(Rank.SEVEN, it) }),
        worth("Of one suit", "2:1", List(3) { Card(Rank.SEVEN, Suit.HEARTS) }),
        worth("Of spades", "3:1", List(3) { Card(Rank.SEVEN, Suit.SPADES) }),
        worth("Any other 21", "1:1"),
    )

    private fun worth(name: String, worth: String, cards: List<Card> = emptyList()) = Worth(name, worth, PieceKind.CARD, cards)
}
