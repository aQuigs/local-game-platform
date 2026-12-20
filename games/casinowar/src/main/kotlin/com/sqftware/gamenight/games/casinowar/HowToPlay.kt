package com.sqftware.gamenight.games.casinowar

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.casinowar.CasinoWar.BURNED
import com.sqftware.gamenight.games.casinowar.CasinoWar.bonusOption
import com.sqftware.gamenight.games.casinowar.CasinoWar.dealer
import com.sqftware.gamenight.games.casinowar.CasinoWar.decksOption
import com.sqftware.gamenight.games.casinowar.CasinoWar.discard
import com.sqftware.gamenight.games.casinowar.CasinoWar.goToWar
import com.sqftware.gamenight.games.casinowar.CasinoWar.limits
import com.sqftware.gamenight.games.casinowar.CasinoWar.tieOption
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = limits.howToPlay(rules, round = "hand")

    return listOf(
        goal,
        Lesson(
            "Bet in your circle, then say Deal. You and the dealer each get a card, from ${if (rules[decksOption] == 1) "one deck" else "${rules[decksOption]} decks"}. " +
                "If your card is higher, you win as much as you bet. If it is lower, you lose your bet. Aces are high, and suits don't matter.",
            title = "Each hand",
            shows = firstCards(rules),
        ),
        Lesson(
            "If you tie, you can go to war, with a second bet as big as your first. The dealer burns $BURNED cards, which means nobody plays them, and you each get one more. " +
                "If your new card is higher than the dealer's or ties it, your second bet wins as much as it is, while your first only comes back. If it is lower, you lose both bets." +
                if (rules[bonusOption]) " If you tie again, you also win a bonus as big as your first bet." else "",
            title = "Going to war",
            shows = war(rules),
        ),
        Lesson("Instead of going to war, you can surrender, which gives you half your bet back but not the odd chip. With too few chips left to match your bet, you can only surrender."),
        placing.copy(title = "Placing bets"),
        Lesson("You can also bet that your first card ties the dealer's. That pays ${rules[tieOption]}:1, whatever you do about the tie."),
        Lesson("Bets that win stay where they are, but for the second of a war, for you to take back or leave, and Same bets has you bet just as you did on the last hand."),
        smallest,
        ending.copy(title = "Cashing out"),
    )
}

private val you = Seat(0)

/** How a hand goes that you bet on, from [dealt] in the order given, step by step. */
private fun hand(dealt: String, rules: Rules): Sequence<CasinoWarState> {
    val laidOut = CasinoWar.laidOut(players = 1, cards(dealt).reversed(), rules)
    val stakes = laidOut.stakes.run { put(you, Bet.CARD, worths.first()) }

    return generateSequence(laidOut.copy(stakes = stakes, isPlaying = true), CasinoWar::onward)
}

/** Your last card and the dealer's, and which of them won. */
private fun CasinoWarState.shown(): Scene {
    val gained = stakes.gained(you)
    val best = if (gained > 0) CasinoWar.cards(you) else dealer.takeIf { gained < 0 }
    val piles = listOf(CasinoWar.cards(you), dealer).map { PileView(it, "Card", PileLayout.ROW, table[it].takeLast(1), glow = if (it == best) mapOf(0 to Glow.WON) else emptyMap()) }
    val (yours, theirs) = piles.map { table[it.id].last().rank.word }

    return Scene(TableView(piles), "Your $yours ${if (you in toAnswer) "ties with" else if (gained > 0) "beats" else "loses to"} the dealer's $theirs.")
}

private fun firstCards(rules: Rules) = listOf("9H 6C", "4S KD").map { hand(it, rules).last().shown() }.let { scenes -> scenes.captioned() }

private fun war(rules: Rules): Illustration {
    val tie = hand("8C 8D 3H QC 6S JS 5H", rules).last()
    val atWar = CasinoWar.choices(tie, you).single { it.move == goToWar }.effect(goToWar)
    val fought = generateSequence(atWar, CasinoWar::onward).last()
    val burned = fought.table[discard].map { null }

    val scenes = listOf(tie.shown(), Scene(laid(burned), "The dealer burns ${burned.size} cards."), fought.shown())

    return scenes.captioned(inOrder = true)
}
