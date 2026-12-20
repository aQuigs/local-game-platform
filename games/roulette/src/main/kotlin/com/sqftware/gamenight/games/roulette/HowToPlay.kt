package com.sqftware.gamenight.games.roulette

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = Roulette.limits.howToPlay(rules, round = "spin")

    return listOf(
        goal,
        Lesson("Bet on where you think the ball will land, then say Spin. You can also say it without a bet, to sit one out. The wheel spins once everyone has.", title = "Each spin"),
        Lesson(
            "A chip on a number is on that one alone. On the line between two it is on both, and where four meet it is on all of them. " +
                "At the right end of a row it is on those three, and on the line between two rows there, on all six. The fewer numbers a bet is on, the more it pays.",
            title = "Betting on numbers",
            shows = chips(rules),
        ),
        Lesson(
            "The boxes on the left and at the bottom are a dozen numbers each, or half of them: red or black, odd or even, low or high. " +
                (if (rules.hasDoubleZero) "0 and 00 are neither red nor black, odd nor even. Bets in those boxes lose to both." else "0 is neither red nor black, odd nor even. Bets in those boxes lose to it.") +
                if (rules[Roulette.halfOption]) " But a bet on half of the numbers then loses only half, and the odd chip if there is one." else "",
            title = "The boxes",
        ),
        placing.copy(title = "Placing bets"),
        Lesson("Bets that win stay where they are, for you to take back or leave, and Same bets has you bet just as you did on the last spin."),
        smallest,
        ending.copy(title = "Cashing out"),
    )
}

/** A chip in the middle of the numbers, moved from one place to the next. */
private fun chips(rules: Rules): Illustration {
    val you = Seat(0)
    val start = Roulette.start(players = 1, rules, seed = 0)
    val bets = listOf(Bet(17) to "17 alone", Bet(17, 20) to "17 or 20", Bet(16, 17, 18) to "16, 17 or 18", Bet(17, 18, 20, 21) to "17, 18, 20 or 21", Bet((16..21).toSet()) to "any from 16 to 21")

    // Without the many places that have no chip, which would make the guide too long for a friend elsewhere
    fun betting(bet: Bet) = Roulette.view(start.copy(stakes = start.stakes.put(you, bet, start.stakes.worths.first())), you).part(40..163, 98..157).run { copy(piles = piles.filter { it.chips.isNotEmpty() }) }

    return Illustration(
        bets.map { (bet, numbers) -> Scene(betting(bet), "A chip on $numbers pays ${bet.pays}:1.") },
        "A chip on 17 is on that number alone. On the line under it, it is on 17 and 20. At the right end of the row, it is on 16, 17 and 18. Where 17, 18, 20 and 21 meet, it is on those four, and at the end of the line between their rows, on all six numbers from 16 to 21.",
    )
}
