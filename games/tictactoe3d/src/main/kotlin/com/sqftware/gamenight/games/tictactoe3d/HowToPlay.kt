package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val endsAtLine = rules[TicTacToe3D.firstLineOption]
    val counts = if (endsAtLine) "" else " One marble can finish several lines at once, and they all count."

    return listOfNotNull(
        Lesson(if (endsAtLine) "Be the first to get three of your marbles in a line." else "Get three of your marbles in a line, as often as you can."),
        Lesson("Red goes first. Put one of your marbles in any empty space, on any of the three shelves. Only the very first marble can't go in the center of the middle shelf.", title = "Your turn"),
        Lesson("A line can lie on one shelf, or run through all three, straight down or at a slant.$counts", title = "Lines", shows = ways),
        Lesson("The game ends when every space is full. Whoever has made the most lines wins.", title = "Winning").takeIf { !endsAtLine },
    )
}

private val ways get() = Illustration(
    listOf(
        made("On one shelf", Space(1, 1, 0), Space(1, 1, 2), Space(1, 1, 1)),
        made("Straight down", Space(0, 1, 0), Space(1, 1, 0), Space(2, 1, 0)),
        made("Step by step", Space(0, 1, 0), Space(2, 1, 2), Space(1, 1, 1)),
        made("Across corners", Space(0, 0, 0), Space(2, 2, 2), Space(1, 1, 1)),
    ),
    "Red has made a line on each of four sets of shelves: along a row of the middle shelf, in the same space of all three shelves, one space farther to the right on each shelf down, and from a back corner of the top shelf through the center to the opposite front corner of the bottom one.",
)

/** The shelves once red has made a line with the last of these marbles. */
private fun made(says: String, vararg reds: Space): Scene {
    val order = listOf(reds[0], Space(0, 0, 2), reds[1], Space(2, 2, 0), reds[2])
    val after = TicTacToe3DState(red = Seat(0), marbles = order.withIndex().associate { (turn, space) -> space to Seat(turn % 2) })
    check(after.made == listOf(reds.toSet()))

    return Scene(TicTacToe3D.view(after, Seat(0)).part(0 until PrintedBoard.SHELVES.columns, 0 until PrintedBoard.SHELVES.rows), says)
}
