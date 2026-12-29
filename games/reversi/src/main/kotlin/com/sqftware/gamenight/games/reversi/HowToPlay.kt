package com.sqftware.gamenight.games.reversi

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

private val black = Seat(0)

internal val howToPlay = listOf(
    Lesson("Have the most discs of your color when nobody can move."),
    Lesson(
        "Black goes first. Place a disc so that one or more of the other player's are in a straight line between it and another of yours. Then tap each line you caught to flip it to your color.",
        title = "Your turn",
        shows = turn,
    ),
    Lesson("A line can go in any direction, and you can catch several at once. It can't have a gap in it. If there is nowhere you can catch any, your turn is skipped.", title = "Catching a line", shows = lines),
    Lesson(
        "With three or four players, you play Rolit, with balls that have a side of each color. The most balls of your color win once the board is full. With three players, nobody has the fourth color.",
        title = "Three or four players",
        shows = rolit,
    ),
    Lesson(
        "One line can hold balls of several colors. You have to catch some if you can. If you can't, place a ball beside any other, even diagonally, so nobody's turn is skipped.",
        title = "Rolling balls",
        shows = rolling,
    ),
)

private val turn get() = turn(
    // The last two let white move next, or the game would be over
    ReversiState(black, discs(black, "f3 e5 h6") + discs(black.other, "d3 e3 d4 h7")),
    from = "c3", to = "f5", says = listOf("Black's turn", "Place a disc", "Flip the lines"),
    "Two white discs lie in a row with a black one past them, and one more white disc has a black one past it on a diagonal. Black places a disc at the other end of both lines, and all three white discs flip to black.",
)

private val lines get() = Illustration(
    listOf(
        line("BWWB ", "This catches both white discs."),
        line("BW WB", "There's a gap in the line."),
        line("BWW  ", "There's no black disc at the other end."),
    ),
    "Black places a disc beside a white one. With two white discs in a row and then a black one, it catches both. With a gap between the white discs, or with no black one past them, it catches none.",
)

private val rolit get() = Illustration(
    listOf(Scene(Rolit.start(black, players = 4).run { Reversi.view(this, black) })),
    "The board starts with a square of four balls in the middle: green and blue, with yellow and red under them. Red, yellow, green and blue play in that order.",
)

private val rolling get() = turn(
    ReversiState(black, discs(Seat(1), "d5") + discs(Seat(2), "e5") + discs(black, "f5"), players = 4),
    from = "c5", to = "f5", says = listOf("Red's turn", "Place a ball", "Roll the line"),
    "A yellow and a green ball lie in a row, with a red one past them. Red places a ball at the other end, and both roll over to red.",
)

/** What black, or red, catches with a piece placed at the corner that the part of the board goes [from], up [to] the other. */
private fun turn(before: ReversiState, from: String, to: String, says: List<String>, spoken: String): Illustration {
    val target = square(from).pile
    val placed = Reversi.choices(before, black).single { (it.move as Move.Play).to == target }.run { effect(move) }
    val caught = generateSequence(placed) { state -> if (state.caught.isEmpty()) null else Reversi.choices(state, black).first().run { effect(move) } }.last()

    return Illustration(listOf(before, placed, caught).zip(says) { state, said -> Scene(state.part(from, to), said, goes = setOfNotNull(target.takeIf { state == before })) }, spoken, inOrder = true)
}

/** A disc that black places at the left of these, marked for whether it can go there. */
private fun line(text: String, says: String): Scene {
    val placed = Square(0, 0)
    val others = text.withIndex().filter { (column, disc) -> column > 0 && disc != ' ' }.associate { (column, disc) -> Square(column, 0) to if (disc == 'B') black else black.other }
    val isAllowed = Reversi.choices(ReversiState(black, others), black).any { (it.move as Move.Play).to == placed.pile }

    return Scene(ReversiState(black, others + (placed to black), last = placed).part("a1", "e1"), says, isAllowed = isAllowed)
}

private fun discs(seat: Seat, squares: String) = squares.split(" ").associate { square(it) to seat }

/** As black sees it from one corner to the other. */
private fun ReversiState.part(from: String, to: String): TableView {
    val (near, far) = listOf(from, to).map { board.cell(square(it), isTurned = false) }

    return Reversi.view(this, black).part(near.column..far.column, far.row..near.row)
}
