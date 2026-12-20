package com.sqftware.gamenight.games.chutesandladders

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson("Be the first to reach square $GOAL, at the top left."),
    Lesson("Spin on your turn, and your pawn goes that many squares. It starts beside square 1 and follows the numbers, right along one row and left along the next."),
    Lesson(
        "If your pawn stops at the bottom of a ladder, it climbs to the top. If it stops at the top of a chute, it slides all the way down. If it only passes one, or stops at the other end, nothing happens.",
        title = "Ladders and chutes",
        shows = Illustration(
            ride(4) + ride(16),
            "A pawn that stops on 4, at the bottom of a ladder, climbs to 14. A pawn that stops on 16, at the top of a chute, slides down to 6.",
            inOrder = true,
        ),
    ),
    Lesson(
        "Any number of pawns can share a square. " +
            if (rules[ChutesAndLadders.exact]) "You need the exact number to land on $GOAL. If you spin more than that, you stay where you are." else "You don't need the exact number to land on $GOAL. Any spin that takes you that far wins.",
    ),
)

/** A pawn that has stopped on [from], and where that takes it, by what happens by itself. */
private fun ride(from: Int): List<Scene> {
    val seat = Seat(0)
    val stopped = ChutesAndLaddersState(seed = 0, Rules.DEFAULT, seat, squares = listOf(from, 0), said = Notice(""))
    val there = generateSequence(stopped, ChutesAndLadders::onward).last()
    val to = there.squares[seat.index]

    return listOf(stopped to "Stop on $from", there to "${if (to > from) "Climb" else "Slide"} to $to").map { (state, caption) -> Scene(ChutesAndLadders.view(state, seat).part(33..88, 86..123), caption) }
}
