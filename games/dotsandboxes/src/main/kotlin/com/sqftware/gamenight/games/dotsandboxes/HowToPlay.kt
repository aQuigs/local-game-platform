package com.sqftware.gamenight.games.dotsandboxes

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Have the most boxes once every line is drawn."),
    Lesson(
        "Take turns drawing a line between two dots next to each other, across or down. The sheet has ${rules[DotsAndBoxes.boxesOption]} boxes each way.${if (rules[DotsAndBoxes.boxesOption] > ONE_TAP) " Tap where your line goes, then tap there again to draw it." else ""} " +
            "Draw the fourth side of a box and it's yours: your initial goes in it, and you draw again. One line can close two boxes at once.",
        title = "Your turn",
        shows = Illustration(
            closing(listOf(Square(1, 3)), "The last side", "Your box") + closing(listOf(Square(1, 3), Square(3, 3)), "A shared side", "Two boxes"),
            "A box has three of its sides. You draw the fourth, and your initial goes in the box. Two boxes beside each other lack only the side they share, so drawing that one line gives you both.",
            inOrder = true,
        ),
    ),
)

/** These [boxes] of a small sheet with all of their lines but one, and then with that. */
private fun closing(boxes: List<Square>, before: String, after: String): List<Scene> {
    val side = Square(2, 3)
    val state = DotsState(boxes = 2, players = 2, turn = Seat(0), lines = boxes.flatMap { it.beside }.toSet() - side)
    val drawn = DotsAndBoxes.choices(state, state.turn).first { (it.move as Move.Play).to == side.pile }.run { effect(move) }

    return listOf(
        Scene(seen(state), before, goes = setOf(side.pile)),
        Scene(seen(checkNotNull(DotsAndBoxes.onward(drawn)).copy(last = null)), after),
    )
}

private fun seen(state: DotsState) = DotsAndBoxes.view(state, state.turn).part(0..5, 0..5)
