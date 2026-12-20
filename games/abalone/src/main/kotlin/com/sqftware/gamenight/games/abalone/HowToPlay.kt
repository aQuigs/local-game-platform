package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val start = Start.entries[rules[Abalone.startOption]]

    return listOf(
        Lesson("Push ${Abalone.TO_WIN} of the other player's marbles off the board."),
        Lesson("You each start with ${start.rows.count { it == 'B' }} marbles ${start.told}. Black goes first."),
        Lesson(
            "On your turn, move one, two or three of your marbles that are in a row. They all go one hole the same way: along the row, or sideways. You can't move your own marble off the board.",
            title = "Your turn",
            shows = ways,
        ),
        Lesson(
            "To move along the row, tap the marble at the back and then the hole that the line moves into, or drag it there. To move only the front two of three, start from the middle one. " +
                "To move sideways, move one marble, then each other marble beside it in the row the same way, and tap Done.",
            title = "Making your move",
        ),
        Lesson(
            "A line that moves along its row pushes a shorter line of the other player's marbles: two against one, or three against one or two. There has to be an empty hole behind the marbles you push, or the edge of the board, where the last one goes off. " +
                "To push, tap your marble at the back and then their first one. A sideways move never pushes.",
            title = "Pushing",
            shows = pushes,
        ),
        Lesson("On your turn, you can offer a draw or resign."),
    )
}

private val black = Seat(0)
private val white = Seat(1)

private val ways: Illustration get() {
    val row = lined(0, -1..1)
    val up = Hex(0, -1)

    return Illustration(
        listOf(row.goes("Along the row", listOf(play(Hex(-1, 0), Hex(2, 0)))), row.goes("Sideways", row.marbles.keys.map { play(it, it + up) })),
        "Three white marbles lie in a row. Along the row, the front one goes to the next hole, and the others follow it. Sideways, each goes to a hole in the row above.",
    )
}

private val pushes get() = Illustration(
    lined(0, -2..-1, 0..0).pushing("Two push one") + lined(-1, 0..2, 3..4).pushing("Three push two") + lined(0, -2..-1, 0..1).pushing("Two on two"),
    "Two white marbles push one black marble along the row. At the edge of the board, three white marbles push two black ones, and the last of those goes off. Two white marbles can't push two black ones.",
    inOrder = true,
)

/** White's turn, since black hardly shows on the board: white's marbles and black's in the row so far [down] from the middle one, each so many holes to the right. */
private fun lined(down: Int, ours: IntRange, theirs: IntRange = IntRange.EMPTY) =
    AbaloneState(black, ours.associate { Hex(it, down) to white } + theirs.associate { Hex(it, down) to black }, turn = white, said = null)

/** Once white has made this move, or null where the rules don't allow it. */
private fun AbaloneState.after(move: Move): AbaloneState? = Abalone.choices(this, white).singleOrNull { it.move == move }?.effect?.invoke(move)

private fun AbaloneState.goes(caption: String, moves: List<Move>): Scene {
    val after = moves.fold(this) { state, move -> checkNotNull(state.after(move)) }

    return Scene(around(Hex(0, 0)), caption, goes = (after.marbles.keys - marbles.keys).map { it.pile }.toSet())
}

/** White's row pushes black's, and then what comes of it, if they can. */
private fun AbaloneState.pushing(caption: String): List<Scene> {
    val first = marblesOf(black).first()
    val after = after(play(marblesOf(white).first(), first))

    return listOfNotNull(Scene(around(first), caption, isAllowed = after != null), after?.let { Scene(it.copy(moved = emptySet()).around(first)) })
}

/** A strip of the board as black sees it, which is never turned around, with the row through this [hole] in the middle of it. */
private fun AbaloneState.around(hole: Hex): TableView {
    val (across, down) = hole.cell.middle

    return Abalone.view(this, black).part(across.toInt() - 27..across.toInt() + 26, down.toInt() - 10..down.toInt() + 10)
}
