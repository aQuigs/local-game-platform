package com.sqftware.gamenight.games.checkers

import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceColor
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

private val black = Seat(0)

internal fun lessons(rules: Rules) = listOf(
    Lesson("Take all of the other player's checkers, or leave them with no move."),
    Lesson(
        "Black goes first. Move one checker a turn, forward along a diagonal to the next dark square. Tap it and then where it goes, or drag it there.",
        title = "Your turn",
        shows = steps(isKing = false, "This checker can go to either dot.", "A black checker can go one square diagonally forward, to the left or to the right."),
    ),
    Lesson(
        "Jump over one of the other player's checkers to take it, if it is next to yours with an empty square past it. " +
            if (rules[Checkers.jumpOption]) {
                "If you can jump, you have to, and you keep jumping with that checker as long as you can."
            } else {
                "You can keep jumping with that checker as long as there is another to jump, or stop."
            },
        title = "Jumping",
        shows = jumps,
    ),
    Lesson(
        "A checker that reaches the far side becomes a king. Tap it to crown it. That ends your turn. Kings move and jump backward too.",
        title = "Kings",
        shows = steps(isKing = true, "This king can go to any of the four dots.", "A black king can go one square diagonally, forward or backward."),
    ),
    Lesson("If you both move 40 times in a row with nothing but kings, and nothing is jumped, it's a draw. So it is if the same position comes up three times.", title = "Draws"),
)

private fun steps(isKing: Boolean, says: String, described: String): Illustration {
    val from = square("c3")
    val alone = mapOf(from to Checker(PieceColor.BLACK, crowned = isKing))

    return Illustration(listOf(Scene(alone.part("b2", "d4"), says, goes = alone.stepsFrom(from, forward(black)).map { it.to }.piles)), described)
}

private val jumps: Illustration get() {
    fun scene(says: String, to: String, vararg red: String): Scene {
        val from = square("a1")
        val position = red.associate { square(it) to Checker(PieceColor.RED) } + (from to Checker(PieceColor.BLACK))
        val jumps = position.jumpsFrom(from)

        return Scene(position.part("a1", to), says, goes = jumps.map { it.to }.piles, takes = jumps.mapNotNull { it.over }.piles)
    }

    return Illustration(
        listOf(scene("One jump", to = "c3", "b2"), scene("Two jumps", to = "c5", "b2", "b4")),
        "A black checker jumps diagonally over a red one to the empty square past it. Another lands beside a second red checker, and jumps over that too.",
    )
}

/** One after another, each time over the only checker that there is to jump. */
private fun Position.jumpsFrom(from: Square): List<Step> {
    val jump = stepsFrom(from, forward(black)).singleOrNull { it.over != null } ?: return emptyList()

    return listOf(jump) + (this - setOfNotNull(from, jump.over) + (jump.to to getValue(from))).jumpsFrom(jump.to)
}

private val List<Square>.piles get() = mapTo(HashSet()) { it.pile }

/** As black sees it from one corner to the other. */
private fun Position.part(from: String, to: String): TableView {
    val (near, far) = listOf(from, to).map { board.cell(square(it), isTurned = false) }

    return Checkers.view(CheckersState(black, Rules.DEFAULT, this), black).part(near.column..far.column, far.row..near.row)
}
