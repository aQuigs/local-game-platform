package com.sqftware.gamenight.games.tictactoe3d

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val isIn4D = rules[TicTacToe3D.fourthOption]
    val endsAtLine = !isIn4D && rules[TicTacToe3D.firstLineOption]
    val counts = if (endsAtLine) "" else " One marble can finish several lines at once, and they all count."
    val turnAndLines = if (isIn4D) {
        listOf(
            Lesson("Red goes first. Put one of your marbles in any empty space, on any shelf of the three sets. Nothing can go in the very middle of the middle set, where the steel stud is.", title = "Your turn"),
            Lesson("A line can lie on one shelf, run through the three shelves of a set, or run through all three sets. Wherever it lies, its marbles are in a straight row with even gaps between them.$counts", title = "Lines", shows = waysIn4D),
        )
    } else {
        listOf(
            Lesson("Red goes first. Put one of your marbles in any empty space, on any of the three shelves. Only the very first marble can't go in the center of the middle shelf.", title = "Your turn"),
            Lesson("A line can lie on one shelf, or run through all three, straight down or at a slant.$counts", title = "Lines", shows = ways),
        )
    }

    return listOf(Lesson(if (endsAtLine) "Be the first to get three of your marbles in a line." else "Get three of your marbles in a line, as often as you can.")) +
        turnAndLines +
        if (endsAtLine) {
            Lesson("With three players, every space can fill up before anyone has a line. Then it's a tie.")
        } else {
            Lesson("The game ends when every space is full. Whoever has made the most lines wins.", title = "Winning")
        }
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

/** Those that need no more than one set are the same in each. */
private val waysIn4D get() = Illustration(
    listOf(
        made("In one set", Space(0, 0, 0), Space(2, 2, 2), Space(1, 1, 1), isIn4D = true),
        made("Same space", Space(0, 1, 1), Space(3, 1, 1), Space(6, 1, 1), isIn4D = true),
        made("Step by step", Space(0, 2, 0), Space(3, 1, 1), Space(6, 0, 2), isIn4D = true),
        made("Shelf by shelf", Space(0, 0, 0), Space(4, 1, 0), Space(8, 2, 0), isIn4D = true),
    ),
    "Red has made a line on each of four boards with three sets of shelves: from corner to opposite corner of the left set, in the center of the top shelf of all three sets, over their top shelves from the front left corner of the first to the back right corner of the last, and from the top shelf of the left set through the middle shelf of the next to the bottom shelf of the right one, a space nearer each time.",
)

/** The shelves once red has made a line with the last of these marbles. */
private fun made(says: String, vararg reds: Space, isIn4D: Boolean = false): Scene {
    val order = listOf(reds[0], Space(0, 0, 2), reds[1], Space(2, 2, 0), reds[2])
    val after = TicTacToe3DState(red = Seat(0), marbles = order.withIndex().associate { (turn, space) -> space to Seat(turn % 2) }, isIn4D = isIn4D)
    check(after.made == listOf(reds.toSet()))
    val board = after.shelves.print

    return Scene(TicTacToe3D.view(after, Seat(0)).part(0 until board.columns, 0 until board.rows), says)
}
