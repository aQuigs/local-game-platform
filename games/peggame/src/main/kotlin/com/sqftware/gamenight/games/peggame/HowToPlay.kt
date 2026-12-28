package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.part

internal val lessons: List<Lesson> get() = listOf(
    Lesson("Jump the tees off the board one at a time, and leave as few as you can. Leaving only one takes some thinking."),
    Lesson("Tap the hole to leave empty. Any of the ${HOLES.size} will do. A tee goes into each of the others.", title = "Set up"),
    Lesson(
        "A tee jumps in a straight line over one tee right beside it, into the hole just past that. The hole has to be empty. The tee it jumped over comes off the board. Tap or drag a tee, then the hole it goes to.",
        title = "Jump",
        shows = jump,
    ),
    Lesson("A tee can't jump over an empty hole, over two tees at once, or into a hole that's full.", title = "What can't jump", shows = stuck),
    Lesson("The game ends by itself when no tee can jump. The board has a name for you: if you leave one, you're genius. Two is purty smart, three is just plain dumb, and four or more is just plain “eg-no-ra-moose”.", title = "The end"),
    Lesson("With friends, each of you plays on a board of your own, all at once, and whoever leaves the fewest tees wins. There's no hurry. Once you're done, tap a player's name to look at their board.", title = "With friends"),
)

private val ann = Seat(0)

/** How large what marks a hole is, in cells of the board. */
private const val MARK = 24

/** With tees in these holes alone, each by its row and its place there, from 1. */
private fun with(vararg holes: Pair<Int, Int>): Pegs = holes.map { (row, place) -> holeAt(row, place) }.let { full -> Pegs(Pegs().setBut(0).holes.mapIndexed { hole, tee -> tee.takeIf { hole in full } }) }

/** The board from its row [top] down, without the tees beside it. What marks an empty hole lies in that, and not where a tee would stand. */
private fun Pegs.scene(top: Int): TableView {
    val print = PrintedBoard.PEGGAME
    val board = piles(ann).zip(HOLES) { pile, hole -> if (pile.pieces.isEmpty()) pile.copy(place = print.cellAt(hole.name, MARK, MARK)) else pile }

    return TableView(board, board = print).part(0 until print.columns, Hole(top, 1).cell().row until print.rows)
}

private val jump: Illustration get() {
    val before = with(3 to 1, 4 to 2, 4 to 4, 5 to 1)
    val made = before.jumps.single { it.from == holeAt(3, 1) && it.over == holeAt(4, 2) }

    return Illustration(
        listOf(
            Scene(before.scene(top = 3), "Before", goes = setOf(PegGame.hole(ann, made.to)), takes = setOf(PegGame.hole(ann, made.over))),
            Scene(before.after(made).scene(top = 3), "After"),
        ),
        "A tee in the third row jumps down over the one next to it in the fourth, into the empty hole in the fifth. The one it jumped over is gone.",
        inOrder = true,
    )
}

private val stuck: Illustration get() {
    fun of(caption: String, from: Int, to: Int, pegs: Pegs): Scene {
        check(pegs.jumps.none { it.from == from && it.to == to })

        return Scene(pegs.scene(top = 5), caption, isAllowed = false)
    }

    return Illustration(
        listOf(
            of("Nothing to jump", holeAt(5, 1), holeAt(5, 3), with(5 to 1)),
            of("Two in the way", holeAt(5, 1), holeAt(5, 4), with(5 to 1, 5 to 2, 5 to 3)),
            of("No empty hole", holeAt(5, 1), holeAt(5, 3), with(5 to 1, 5 to 2, 5 to 3, 5 to 4, 5 to 5)),
        ),
        "In the bottom row, a tee by itself has nothing to jump over. One beside two tees can't jump over both. In a full row, there is no empty hole to jump into.",
    )
}
