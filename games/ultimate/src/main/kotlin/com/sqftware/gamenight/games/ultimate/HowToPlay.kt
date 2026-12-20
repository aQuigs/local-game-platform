package com.sqftware.gamenight.games.ultimate

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.part

private val x = Seat(0)
private val o = x.other

internal val howToPlay = listOf(
    Lesson("Win three small boards in a line. Win a small board by getting three of your marks in a line in it."),
    Lesson(
        "X goes first, anywhere. After that, the square you pick says which small board the other player goes in next. If that board is already won or full, they can go in any other.",
        title = "Where you can go",
        shows = sent,
    ),
    Lesson("A small board that fills up with no winner counts for nobody. If every board is won or full and nobody has three in a line, it's a tie.", title = "Winning", shows = won),
)

private val sent: Illustration get() {
    val after = UltimateState(x).going(Square(5, 5))

    return Illustration(
        listOf(Scene(after.shown, "X went in the top right square of a small board, so O has to go in the top right board.", goes = UltimateTicTacToe.choices(after, o).mapTo(HashSet()) { (it.move as Move.Play).to })),
        "X is in the top right square of the middle board. O can go in any square of the top right board, and nowhere else.",
    )
}

private val won: Illustration get() {
    val marks = listOf(Square(6, 6) to x, Square(7, 7) to x, Square(6, 8) to o, Square(8, 7) to o, Square(4, 1) to x, Square(5, 2) to o, Square(7, 4) to o, Square(1, 5) to x)
    val last = UltimateState(x, marks.toMap(), won = mapOf(Square(0, 0) to x, Square(1, 1) to x, Square(0, 2) to o), last = Square(5, 2)).going(Square(8, 8))
    val over = checkNotNull(UltimateTicTacToe.onward(last))
    check(over.winners == setOf(x))

    return Illustration(
        listOf(Scene(over.shown, "X has three small boards in a line, and wins. A large mark shows who won each board.")),
        "X has won the bottom left, middle and top right boards, which are in a line, and so wins the game. O has won only the top left board.",
    )
}

private fun UltimateState.going(square: Square) = UltimateTicTacToe.choices(this, turn).single { (it.move as Move.Play).to == square.pile }.run { effect(move) }

private val UltimateState.shown: TableView get() = UltimateTicTacToe.view(this, x).part(0..8, 0..8)
