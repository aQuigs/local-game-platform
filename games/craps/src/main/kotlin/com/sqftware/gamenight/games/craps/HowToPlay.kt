package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val (goal, ending, smallest, placing) = Craps.limits.howToPlay(rules, round = "roll")

    return listOfNotNull(
        goal,
        Lesson(
            "While the puck is OFF, the next roll is a come-out roll. The shooter bets on the Pass Line or Don't Pass, and throws the dice. A 7 or 11 wins for the Pass Line, and 2, 3 or 12 loses. Any other number is the point, and the puck goes ON it.",
            title = "The come-out roll",
            shows = Illustration(
                listOf(
                    Bet.pass.on("On 7 or 11, the Pass Line", point = null, Throw(3, 4), Throw(5, 6)),
                    Bet.pass.on("On 2, 3 or 12, the Pass Line", point = null, Throw(1, 1), Throw(1, 2), Throw(6, 6)),
                    Bet.pass.on("On any other number, which is then the point, the Pass Line", point = null, Throw(2, 4)),
                ),
                "On a come-out roll, 3 and 4 make 7, and 5 and 6 make 11, so the Pass Line wins. Two 1s, a 1 and a 2, or two 6s make it lose. 2 and 4 make 6, which is then the point.",
            ),
        ),
        Lesson(
            "Then the shooter throws until the point comes up again, and the Pass Line wins, or a 7 does, and it loses. A 7 here is a seven-out, and the dice pass to the next player.",
            title = "The point",
            shows = Illustration(
                listOf(
                    Bet.pass.on("If the point is $POINT, on a $POINT the Pass Line", POINT, Throw(1, 5)),
                    Bet.pass.on("On a 7, the Pass Line", POINT, Throw(2, 5)),
                    Bet.pass.on("On any other number, the Pass Line", POINT, Throw(4, 5)),
                ),
                "The point is $POINT. 1 and 5 make $POINT again, so the Pass Line wins. 2 and 5 make 7, so it loses. 4 and 5 make 9, which changes nothing.",
            ),
        ),
        Lesson(
            "Don't Pass is the other way around, but a 12 on the come-out roll wins nothing. Come and Don't Come are the same two bets, made while the puck is ON: the next roll is their come-out roll, and they move to a point of their own.",
            title = "The other lines",
        ),
        Lesson(
            "Once a bet has a point, tap it again to put odds on it, which pay what they are truly worth. " +
                "With the shooter, their limit is ${rules[Craps.oddsOption].let { if (it == Craps.BY_POINT) "3 times your bet on 4 and 10, 4 times on 5 and 9, and 5 times on 6 and 8" else "$it times your bet" }}. Against the shooter, it is what wins as much as that. " +
                "A Come bet is on its number by then. A Pass Line or Come bet with a point has to stay, but its odds can come back. In the picture, there is a bet on the Pass Line with odds next to it, and a bet placed on 8.",
            title = "Odds",
            shows = felt(rules),
        ),
        Lesson(
            "Tap a number to place a bet on it. The bet wins each time that number comes up before a 7, but not on a come-out roll. Winnings are rounded down, so to be paid in full, bet multiples of 5 on 4, 5, 9 and 10, and of 6 on 6 and 8.",
            title = "Placing a number",
        ),
        Lesson(
            "The Field wins or loses on the next roll: 3, 4, 9, 10 and 11 pay 1:1, 2 pays 2:1 and 12 pays ${Bet.field(rules[Craps.fieldOption]).pays[12]}. Any Craps is on 2, 3 or 12 coming next, and the bets in the box are on the dice they show coming next, but for the white pairs. " +
                "Those are the hardways. They win if their number comes up as a pair before it does any other way or a 7 does, but not on a come-out roll.",
            title = "The Field and the box",
            shows = Illustration(
                listOf(
                    Bet.Hard(6).on("On two 3s, Hard 6", point = 8, Throw(3, 3)),
                    Bet.Hard(6).on("On any other 6, or a 7, Hard 6", point = 8, Throw(2, 4), Throw(1, 5), Throw(3, 4)),
                ),
                "The hardway on 6 wins on two 3s. It loses on 2 and 4, on 1 and 5, and on a 7.",
            ),
        ),
        Lesson(
            "The Horn splits your bet between 2, 3, 11 and 12 on the next roll, the World between those and a 7, and C and E between any craps and 11. Each pays what one part wins less what the others lose, so on a 7 the World only keeps your bet. " +
                "To be paid in full, bet multiples of 4 on the Horn, 5 on the World and 2 on C and E.",
        ).takeIf { rules[Craps.hornOption] },
        Lesson(
            "All Small wins if 2, 3, 4, 5 and 6 all come up before a 7, All Tall if 8, 9, 10, 11 and 12 do, and Make 'Em All if all ten do. Each number is marked once it comes up, until a 7 clears them all. " +
                "Bet on them before the first roll of the game, or the first after a 7. Then they have to stay.",
            shows = tracker(rules),
        ).takeIf { rules[Craps.allOption] },
        Lesson("Big 6 and Big 8 win when their number comes up before a 7, on a come-out roll too. They pay less than a bet placed on the same number.").takeIf { rules[Craps.bigOption] },
        placing.copy(title = "Placing bets"),
        Lesson("A bet that wins stays where it is, for you to take back or leave, and only what it won goes to your chips. So the Pass Line stays for the next come-out roll. Odds, and Come bets that moved to a number, come back with what they won."),
        smallest,
        ending.copy(title = "Cashing out"),
    )
}

private const val POINT = 6

/** What becomes of a bet on each of these throws alike. */
private fun Bet.on(what: String, point: Int?, vararg thrown: Throw): Scene {
    val does = when (thrown.map { after(it, point, since = emptySet()) }.distinct().single()) {
        is Verdict.Wins -> "wins"
        Verdict.Loses -> "loses"
        else -> "stays"
    }

    return Scene(TableView(thrown.flatMap { laid(it.dice, kind = PieceKind.DIE).piles }), "$what $does.")
}

private fun felt(rules: Rules) = Illustration(
    listOf(Scene(table(rules, Bet.pass to 5, Bet.Odds(isDont = false) to 10, Bet.Place(8) to 6).part(0..119, 0..91))),
    "The felt of the table, with the puck ON $POINT. There are chips on the Pass Line, along the near edge, with more next to them for odds, and chips on the 8.",
)

private fun tracker(rules: Rules) =
    listOf(Scene(table(rules, since = setOf(4, POINT)).part(0..49, 82..91), "4 and $POINT came up, so All Small still needs 2, 3 and 5.")).captioned()

/** With each of these [bets] up, in times the smallest there is. */
private fun table(rules: Rules, vararg bets: Pair<Bet, Int>, since: Set<Int> = emptySet()): TableView {
    val shooter = Seat(0)
    val stakes = bets.fold(Craps.limits.stakes<Bet>(players = 1, rules)) { up, (on, times) -> up.put(shooter, on, rules[Craps.limits.smallestBetOption] * times) }

    return Craps.view(CrapsState(seed = 0, rules, stakes, shooter, Throw(2, 4), Notice(""), POINT, since), shooter)
}
