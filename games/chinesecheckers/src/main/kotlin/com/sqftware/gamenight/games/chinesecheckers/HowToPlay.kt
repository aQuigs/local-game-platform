package com.sqftware.gamenight.games.chinesecheckers

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal val lessons = listOf(
    Lesson("Be the first to move all ${point(0).size} of your marbles to the point of the star across from yours."),
    Lesson(
        "On your turn, move one marble to any empty hole next to it, or hop it over a marble right beside it to the empty hole just past that one. You can hop over anyone's marble, and nothing is captured. " +
            "After a hop, the same marble can hop again and again, in any direction. Tap your marble and then the hole where it ends up, or drag it there.",
        title = "Your turn",
        shows = moves,
    ),
    Lesson(
        "A marble can hop through the other points of the star, but can't stop there. Once it is in the point across from yours, it can't leave that point. " +
            "If someone else's marble is still in that point once all of yours have left your own, and you can't reach an empty hole there, you can move onto that marble to swap places with it. " +
            "A marble of yours that's already there can do so only with one farther in. So nobody can block you by staying.",
        title = "The points of the star",
    ),
)

private val moves: Illustration get() {
    val (you, other) = listOf(Seat(0), Seat(1))
    val others = listOf(Hex(-1, 1), Hex(1, 0), Hex(2, -1))
    val state = ChineseCheckersState(players = 2, marbles = mapOf(Hex(-2, 2) to you) + others.associateWith { other }, turn = you)
    val goes = ChineseCheckers.choices(state, you).map { (it.move as Move.Play).to }.toSet()

    return Illustration(
        listOf(Scene(TableView(ChineseCheckers.view(state, you).piles), goes = goes)),
        "A red marble can go to any of the five empty holes around it. The sixth has a blue marble, so the red one can hop over that, and then over the next blue marble, and the next.",
    )
}
