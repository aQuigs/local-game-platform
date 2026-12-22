package com.sqftware.gamenight.games.blackjack

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.buyInOption
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.grouped
import com.sqftware.gamenight.table.laid

internal fun Blackjack.lessons(rules: Rules, house: House): List<Lesson> {
    val odds = blackjackPays.getValue(house.blackjackPays)
    val (won, bet) = odds.split(":")

    return listOfNotNull(
        goal(rules),
        betting(rules),
        Lesson("Number cards count what they say, and jacks, queens and kings count 10. An ace counts 11, or 1 if 11 would put you over $BEST.", title = "Counting your hand", shows = counting),
        Lesson(
            "An ace with a 10 or a face card, as your first two cards, is a blackjack. Unless the dealer has one too, it pays $odds at once, which is " +
                (if (won == bet) "as much as you bet." else "$won chips for every $bet you bet."),
            title = "Blackjack",
        ),
        Lesson(
            "Hit to take a card, or stand to stop. If you go over $BEST, you lose your bet at once. " +
                "As your first move${if (rules[doubleOption] == 0) "" else ", and only on ${doubleOption.said(rules[doubleOption])}"}, you can double your bet for exactly one more card." +
                (if (house.takesSurrender) " You can also surrender as your first move, to give up your hand for half your bet back." else "") +
                if (house.winsOnFive) " Five cards that don't go over $BEST win at once, whatever the dealer has." else "",
            title = "Your turn",
        ),
        if (house.splits) splitting(rules, house, aces = " Split aces get no more cards than that.") else null,
        Lesson(
            "If the dealer shows an ace, a 10 or a face card, the dealer checks the hidden card before anyone plays. If the two make a blackjack, the hand is over, and only another blackjack ties it." +
                insuring(house),
            title = "The dealer",
        ),
        dealing(house, ifTied = if (house.winsTies) "you lose, unless you both have a blackjack" else "you get your bet back"),
        ending,
    )
}

internal fun Spanish21.lessons(rules: Rules, house: House): List<Lesson> = listOfNotNull(
    goal(rules),
    betting(rules),
    Lesson(
        "This is blackjack without the 10s: only jacks, queens and kings count 10. Other cards count what they say, but an ace counts 11, or 1 if 11 would put you over $BEST.",
        title = "Counting your hand",
        shows = counting,
    ),
    Lesson(
        "A $BEST of yours always wins, and at once. It pays 1:1, which is as much as you bet, but these pay more unless you doubled. A hand that pays 3:2 wins 3 chips for every 2 you bet. " +
            "A blackjack is an ace with a face card as your first two cards, and wins even if the dealer has one too.",
        title = "The best 21s",
        shows = bestPaid(house),
    ),
    house.matching?.let {
        Lesson(
            "Before the cards come, you can also bet ${rules[limits.smallestBetOption].grouped} that one of your first two cards will match the one that the dealer shows. " +
                "Each that does pays ${it.rank}:1, or ${it.suited}:1 if its suit matches too.",
            title = "Match the Dealer",
        )
    },
    Lesson(
        "Hit to take a card, or stand to stop. If you go over $BEST, you lose your bet at once. As your first move, you can surrender to give up your hand for half your bet back.",
        title = "Your turn",
    ),
    Lesson("You can double at any time, for twice your bet and exactly one more card. If you don't like that card, rescue takes back half of the doubled bet and gives up the rest."),
    splitting(rules, house),
    Lesson(
        "If the dealer shows an ace or a face card, the dealer checks the hidden card before anyone plays. If the two make a blackjack, the hand is over." + insuring(house),
        title = "The dealer",
    ),
    dealing(house, ifTied = "you get your bet back"),
    ending,
)

private fun TwentyOne.goal(rules: Rules) =
    Lesson("Have the most chips at the end. Everyone buys in for ${rules[buyInOption].dollars} in chips and plays against the dealer, not each other, so you can also play alone.")

private fun TwentyOne.betting(rules: Rules): Lesson {
    val bets = limits.bets(rules, rules[buyInOption])

    return Lesson("Bet from ${bets.first().grouped} to ${bets.last().grouped}, and you get two cards. Get closer to $BEST than the dealer without going over.")
}

private fun insuring(house: House) =
    if (house.insures) " If the dealer shows an ace, you can first insure your bet for half as much. Insurance pays 2:1 if the dealer has a blackjack, and is lost if not." else ""

private fun TwentyOne.splitting(rules: Rules, house: House, aces: String = "") = Lesson(
    "With two cards that count the same, you can split them into two hands, the second with a bet as big as the first. " +
        "Each gets its second card when its turn comes, and you can split again, up to $MOST_HANDS hands.$aces",
    title = "Splitting",
    shows = twoHands(rules, house),
)

private fun dealing(house: House, ifTied: String) = Lesson(
    "Once everyone has played, the dealer turns over the hidden card, and takes cards until they come to $DEALER_STANDS or more" +
        "${if (house.hitsSoft) ", but doesn't stop at a $DEALER_STANDS with an ace that counts 11" else ""}. " +
        "If you beat the dealer, or the dealer goes over $BEST, you win as much as you bet. If you tie, $ifTied. " +
        "The ${if (house.decks == 1) "deck is" else "${house.decks} decks are"} shuffled ${if (house.dealt == 0) "before every hand" else "between hands, once ${house.dealt}% of the cards have been dealt or too few are left"}.",
)

private val ending = Lesson(
    "There is no last hand. Before you bet, you can cash out with what you have, and buy back in while others still play. Until the deal, Clear bets takes your bet back. The game ends when everyone has cashed out.",
    title = "Cashing out",
)

private val counting: Illustration get() {
    val hands = listOf("KC 8D", "AH 6C", "AH 6C 9D", "KC 8D 5S", "AS KD").map { cards(it) }.map { hand ->
        hand to when {
            hand.isBlackjack -> "$BEST with your first two cards: a blackjack."
            hand.isBust -> "${hand.total}: over $BEST, so you lose."
            hand.isSoft -> "${hand.total}, as the ace counts 11."
            hand.any { it.rank == Rank.ACE } -> "${hand.total}, as the ace counts 1."
            else -> "${hand.joinToString(" and ") { "${it.count}" }} make ${hand.total}."
        }
    }

    return Illustration(hands.map { (hand, comesTo) -> Scene(laid(hand), comesTo) }, hands.joinToString(" ") { (hand, comesTo) -> "${hand.joinToString()}: $comesTo" })
}

private fun Spanish21.bestPaid(house: House): Illustration {
    val odds = mapOf(150 to "3:2", 200 to "2:1", 300 to "3:1")
    val hands = listOf(
        "AH KC" to "A blackjack pays",
        "2C 3D 4H 5S 7C" to "5 cards pay",
        "2C 2H 3D 4S 4H 6C" to "6 cards pay",
        "AD 2C 2H 3D 3S 4H 6C" to "7 cards or more pay",
        "7C 7D 7S" to "7-7-7 or 6-7-8 pays",
        "6H 7H 8H" to "7-7-7 or 6-7-8 in one suit pays",
        "6S 7S 8S" to "7-7-7 or 6-7-8 in spades pays",
    ).map { (hand, name) -> cards(hand).let { it to "$name ${odds[if (it.isBlackjack) house.blackjackPays else pays(it)]}." } }

    return Illustration(hands.map { (hand, pays) -> Scene(laid(hand, PileLayout.FAN), pays) }, hands.joinToString(" ") { (_, pays) -> pays })
}

/** The game deals and splits them. */
private fun TwentyOne.twoHands(rules: Rules, house: House): Illustration {
    val you = Seat(0)

    fun TwentyOneState.saying(word: Move) = generateSequence(choices(this, you).single { it.move == word }.effect(word)) { onward(it) }.last()

    fun TwentyOneState.shown() = TableView(
        (1..2).map { hand(you, it) }.filter { table[it].isNotEmpty() }.map { PileView(it, "Hand", PileLayout.FAN, table[it]) },
    )

    val placed = laidOut(players = 1, cards("3D KC 9S 8D 7H 8C"), rules).saying(bet(limits.bets(rules, rules[buyInOption]).first()))
    val dealt = if (house.matching == null) placed else placed.saying(noMatch)

    return Illustration(listOf(Scene(dealt.shown(), next = dealt.saying(split).saying(stand).shown())), "8♣ and 8♦ are split into two hands, which then get K♣ and 3♦.")
}
