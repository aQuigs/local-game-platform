package com.sqftware.gamenight.games.abalone

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> {
    val start = Start.entries[rules[Abalone.startOption]]

    return listOf(
        Lesson("Push ${Abalone.TO_WIN} marbles of other players off the board."),
        Lesson("Two players each start with ${start.rows.count { it == '1' }} marbles ${start.told}. Black goes first."),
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
            "A line that moves along its row pushes a shorter line of other players' marbles: two against one, or three against one or two. There has to be an empty hole behind the marbles you push, or the edge of the board, where the last one goes off. " +
                "To push, tap your marble at the back and then their first one. A sideways move never pushes.",
            title = "Pushing",
            shows = pushes,
        ),
        Lesson(
            "Each of you has 11 marbles and plays alone, in turn clockwise. Those you push off lie in front of you, and the first to have ${Abalone.TO_WIN} there wins.",
            title = "Three players",
            shows = started(3, "At the start, each player's marbles lie in two rows along every other side of the board."),
        ),
        Lesson("The marbles you push don't have to be of one color.", shows = acrossColors),
        Lesson(
            "Partners sit across from each other, with nine marbles each. The first team to push off ${Abalone.TO_WIN} of the other team's marbles wins. Partners may not talk about the game.",
            title = "Four players",
            shows = started(4, "At the start, each player's marbles lie in rows of four, three and two along a side of the board, with black across from white and orange across from purple."),
        ),
        Lesson(
            "You can move your partner's marbles in a row with yours, and push with them too, as long as the marble at the back is your own. Sideways, the first one you move has to be yours.",
            shows = withPartner,
        ),
        Lesson("On your turn, you can resign, or offer a draw if there are two of you."),
    )
}

private val black = Seat(0)

private val ways: Illustration get() {
    val row = rowOf(Hex(-1, 0), 1, 1, 1)
    val up = Hex(0, -1)

    return Illustration(
        listOf(row.goes("Along the row", listOf(play(Hex(-1, 0), Hex(2, 0)))), row.goes("Sideways", row.marbles.keys.map { play(it, it + up) })),
        "Three white marbles lie in a row. Along the row, the front one goes to the next hole, and the others follow it. Sideways, each goes to a hole in the row above.",
    )
}

private val pushes get() = Illustration(
    rowOf(Hex(-2, 0), 1, 1, 0).pushing("Two push one") + rowOf(Hex(0, -1), 1, 1, 1, 0, 0).pushing("Three push two") + rowOf(Hex(-2, 0), 1, 1, 0, 0).pushing("Two on two"),
    "Two white marbles push one black marble along the row. At the edge of the board, three white marbles push two black ones, and the last of those goes off. Two white marbles can't push two black ones.",
    inOrder = true,
)

private fun started(players: Int, described: String) = Illustration(listOf(Abalone.start(players, Rules.DEFAULT, seed = 0).let { Scene(Abalone.view(it, it.black)) }), described)

private val acrossColors get() = Illustration(
    rowOf(Hex(-3, 0), 1, 1, 1, 0, 2, players = 3).pushing("Three push two"),
    "Three orange marbles push a black one and a blue one along the row.",
    inOrder = true,
)

private val withPartner get() = Illustration(
    rowOf(Hex(-3, 0), 1, 1, 3, 0, 2, players = 4).pushing("With a partner"),
    "Two orange marbles and the purple one in front of them push a black one and a white one along the row.",
    inOrder = true,
)

/** The turn of the seat after black, since black hardly shows on the board, with marbles of these [seats] side by side along a row, the first at [from]. */
private fun rowOf(from: Hex, vararg seats: Int, players: Int = 2) =
    AbaloneState(black, seats.withIndex().associate { (at, seat) -> from + Hex(at, 0) to Seat(seat) }, turn = black.after(players), said = null, players = players)

/** Once whoever's turn it is has made this move, or null where the rules don't allow it. */
private fun AbaloneState.making(move: Move): AbaloneState? = Abalone.choices(this, turn).singleOrNull { it.move == move }?.effect?.invoke(move)

private fun AbaloneState.goes(caption: String, moves: List<Move>): Scene {
    val after = moves.fold(this) { state, move -> checkNotNull(state.making(move)) }

    return Scene(around(Hex(0, 0)), caption, goes = (after.marbles.keys - marbles.keys).map { it.pile }.toSet())
}

/** The row of whoever's turn it is pushes those after it, and then what comes of it, if they can. */
private fun AbaloneState.pushing(caption: String): List<Scene> {
    val first = marbles.keys.first { marbles[it] !in team(turn) }
    val after = making(play(marblesOf(turn).first(), first))

    return listOfNotNull(Scene(around(first), caption, isAllowed = after != null), after?.let { Scene(it.copy(moved = emptySet()).around(first)) })
}

/** A strip of the board as black sees it, which is never turned around, with the row through this [hole] in the middle of it. */
private fun AbaloneState.around(hole: Hex): TableView {
    val (across, down) = hole.cell.middle

    return Abalone.view(this, black).part(across.toInt() - 27..across.toInt() + 26, down.toInt() - 10..down.toInt() + 10)
}
