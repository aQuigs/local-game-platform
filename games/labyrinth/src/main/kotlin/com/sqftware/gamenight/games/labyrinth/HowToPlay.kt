package com.sqftware.gamenight.games.labyrinth

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson(
        "Roll a steel ball along the line on the board, from the arrow to ✱ $FINISH, past the holes. The farther you get, the more you score. " +
            if (rules[Labyrinth.rounds] == 1) "The highest score wins." else "After ${rules[Labyrinth.rounds]} rounds, the highest total wins.",
    ),
    Lesson(
        "Tilt your phone to roll your ball. However you hold your phone as the count ends, that is level. In a browser, press and hold your board to tilt it toward your finger. Everyone plays the same board at once, each on their own phone.",
        title = "Tilting",
    ),
    Lesson(
        "If your ball falls into a hole, your round is over and you score the number by that hole. The ball in this picture fell in at ${fallen.score}, so it scores ${fallen.score}. " +
            "Where a hole has two numbers, it's the one for how far along the line you'd got. Reach ✱ to score $FINISH. " +
            "A round ends once every ball has fallen in or reached the end, or after 2 minutes, when a ball still rolling scores the last number it passed.",
        title = "Scoring",
        shows = Illustration(
            listOf(Scene(TableView(Labyrinth.view(LabyrinthState(rounds = 1, boards = listOf(fallen), count = 0), Seat(0)).piles.map { it.copy(label = "${fallen.score} points") }))),
            "A line winds through a wooden board with walls and numbered holes. A steel ball has fallen into the hole at ${fallen.score}.",
        ),
    ),
)

private val fallen = Layout.holes.indexOfFirst { it.numbers == listOf(19) }.let { Board(Layout.holes[it].at, hole = it) }
