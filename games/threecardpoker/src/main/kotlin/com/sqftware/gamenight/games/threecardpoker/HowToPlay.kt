package com.sqftware.gamenight.games.threecardpoker

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.EACH
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.dealer
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.limits
import com.sqftware.gamenight.games.threecardpoker.ThreeCardPoker.play
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.dealtOut
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = limits.howToPlay(rules, round = "hand")

    return listOf(
        goal,
        Lesson(
            "Bet on the Ante, on Pair Plus or on both, then say Deal. The Ante is a bet that your three cards will beat the dealer's. Pair Plus is a bet that they make a pair or better, whatever the dealer has.",
            title = "Before the deal",
        ),
        Lesson(
            "These are from the highest to the lowest, with what they pay. A straight beats a flush here, since it is harder to get with three cards. Aces are high, but ace, 2, 3 is the lowest straight. Suits don't matter. Of two hands alike, the one with higher cards wins.",
            title = "What beats what",
            shows = order,
        ),
        Lesson(
            "Look at your cards. If you play, you bet as much again as your Ante, so you can't put more than half of your chips there. If you fold, you lose your Ante and your Pair Plus too, and nobody sees your cards.",
            title = "Play or fold",
        ),
        Lesson(
            "Then the dealer's cards are turned up. With queen high or better, the dealer qualifies: the higher hand wins, and pays 1:1 on both your Ante and your Play. On a tie, you get both back. With less than queen high, your Ante wins 1:1 anyway, and your Play only comes back.",
            title = "The dealer's hand",
            shows = showdowns(rules),
        ),
        Lesson("If you played a straight or better, you also win the Ante Bonus, even if the dealer beats you. Pair Plus pays by your cards alone.", title = "Bonuses"),
        placing.copy(title = "Placing bets"),
        Lesson("An Ante or a Pair Plus that wins stays where it is, for you to take back or leave, and Same bets has you bet just as you did on the last hand."),
        smallest,
        ending.copy(title = "Cashing out"),
    )
}

private val you = Seat(0)

/** One of each kind, from the highest, with what it pays, or else what it goes by. */
private val order = listOf("6H 7H 8H", "9C 9D 9S", "4S 5D 6C", "2D 8D JD", "QH QC 5S", "2C 9H KD").map { cards(it) }.map { cards ->
    val kind = cards.hand.kind
    val pays = listOfNotNull("Pair Plus ${kind.pays}:1".takeIf { kind.pays > 0 }, "Ante Bonus ${kind.bonus}:1".takeIf { kind.bonus > 0 })

    Scene(laid(cards), if (pays.isEmpty()) "None of these: its highest card counts, so this is ${cards.hand}" else pays.joinToString(", ", prefix = "${kind.label}: "))
}.captioned()

/** Your cards and the dealer's, once you have played these [dealt], yours first. */
private fun showdown(dealt: String, rules: Rules): Scene {
    val laidOut = ThreeCardPoker.laidOut(players = 1, cards(dealt).dealtOut(EACH).flatten().reversed(), rules)
    val asked = generateSequence(laidOut.copy(stakes = laidOut.stakes.run { put(you, Bet.ANTE, worths.first()) }.closed(), hands = 1, isPlaying = true), ThreeCardPoker::onward).last()
    val over = generateSequence(ThreeCardPoker.choices(asked, you).single { it.move == play }.effect(play), ThreeCardPoker::onward).last()
    val seen = ThreeCardPoker.view(over, you)
    val hands = listOf(ThreeCardPoker.cards(you), dealer).map { id -> checkNotNull(seen.pile(id)).copy(layout = PileLayout.FAN, place = PilePlace.InMiddle) }

    return Scene(TableView(hands), "${checkNotNull(seen.notice).text}.")
}

private fun showdowns(rules: Rules) = listOf("8C 8H 3D KS JD 4C", "AC 9H 5D 7S 7D QC", "10C 6H 5D JS 9D 4C").map { showdown(it, rules) }.captioned("Your cards come first, then the dealer's.")
