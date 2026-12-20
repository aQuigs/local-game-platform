package com.sqftware.gamenight.games.fourinarow

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal val howToPlay = listOf(
    Lesson("Be the first to get four of your discs in a line."),
    Lesson("Red goes first. Tap a column to drop a disc down it.", title = "Your turn"),
    Lesson("A line can go across, up and down, or diagonally. If the board fills up first, it's a tie.", title = "Winning", shows = wins),
)

private val wins get() = Illustration(
    listOf(
        won("Across", 0, 0, 1, 1, 2, 1, 3),
        won("Up and down", 1, 2, 1, 0, 1, 2, 1),
        won("Diagonal", 0, 1, 1, 2, 3, 2, 2, 3, 3, 0, 3),
    ),
    "Three boards that red has won: with four red discs next to each other in a row, with four on top of each other, and with four on a diagonal.",
)

/** The part of a board where red has won with the last of the discs dropped in these [columns]. */
private fun won(says: String, vararg columns: Int): Scene {
    val over = columns.fold(FourInARowState(red = Seat(0))) { state, column ->
        FourInARow.choices(state, state.turn).single { (it.move as Move.Play).to == FourInARow.pile(column) }.run { effect(move) }
    }
    check(over.line.size == FourInARow.LINE)

    return Scene(FourInARow.view(over, Seat(0)).part(0 until FourInARow.LINE, 0..0), says)
}
