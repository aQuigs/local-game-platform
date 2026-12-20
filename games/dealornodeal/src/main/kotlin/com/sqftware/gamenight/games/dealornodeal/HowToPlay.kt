package com.sqftware.gamenight.games.dealornodeal

import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal.bankerOption
import com.sqftware.gamenight.games.dealornodeal.DealOrNoDeal.sums
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Everyone is a contestant, with ${sums.size} cases of their own. You take turns on stage, a round at a time, and whoever wins the most money wins the game. You can also play alone."),
    Lesson(
        "Each of your cases has a different sum in it, from a penny to a million dollars. Pick one to keep. Nobody knows what's in it. Then open ${CALLS.first()} of the others, one at a time.",
        title = "Your cases",
        shows = opened,
    ),
    Lesson(
        "Every sum you find is one that isn't in your case, so it goes dark on the board. " +
            if (rules[bankerOption]) {
                "The player after you is the banker, unless you play alone, and calls with an offer to buy your case. They pick from three sums or type their own. Bankers want to win too, so they'll try to get it cheap."
            } else {
                "Then the banker calls with an offer to buy your case. The more money is left on the board, and the longer you've played, the better the offers."
            },
        title = "The banker's offer",
        shows = offered,
    ),
    Lesson(
        "If you deal, the money is yours and you're done. If you say no deal, you play on when it's your turn again. You open 5 cases then, and after that 4, 3, 2, and then 1 at a time, with a new offer after each round. " +
            "If you turn down the last offer, only your case and one other are left. Keep yours or trade, and you win what's inside.",
        title = "Deal or no deal",
    ),
)

private val across = 0 until PrintedBoard.STUDIO.columns

/** The rows of the set with the board of sums, and those under it with the cases on the steps of the stage. */
private val board = 0 until 52
private val steps = 52 until PrintedBoard.STUDIO.rows

/** With a larger sum in each case than in the one before it. */
private fun stage(phase: Phase, own: Int? = null, vararg opened: Int) = DealState(seed = 0, Seat(0), hasBanker = false, listOf(Stage(sums, own, opened.toList())), phase, notice = Notice(""))

private val opened = Illustration(
    listOf(Scene(stage(Phase.PICKING).view(isBanker = false).part(across, steps), "Pick your case"), Scene(stage(Phase.OPENING, own = 17, 4, 10).view(isBanker = false).part(across, steps), "Open others")),
    "First, all ${sums.size} cases stand on the stage. Then a contestant has taken case 17 to keep, and opened two others. The last of those shows the ${sums[9].money} in it.",
    inOrder = true,
)

private val offered = checkNotNull(DealOrNoDeal.onward(stage(Phase.CALLING, own = 17, 4, 10, 13, 16, 19, 24))).run {
    Illustration(
        listOf(Scene(view(isBanker = false).part(across, board))),
        "All ${sums.size} sums are in two columns, and the ${stage.opened.size} that were found are dark. Between the columns is the contestant's own case, and under it the banker's offer of ${stage.offers.last().money}.",
    )
}
