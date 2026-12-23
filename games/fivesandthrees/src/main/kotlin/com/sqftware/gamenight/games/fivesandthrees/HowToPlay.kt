package com.sqftware.gamenight.games.fivesandthrees

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.endToEnd

internal fun lessons(rules: Rules): List<Lesson> {
    val target = rules[FivesAndThrees.targetOption]

    return listOf(
        Lesson("Be the first to peg ${if (rules[FivesAndThrees.exactOption]) "exactly $target" else "$target"} points on the board. You score when the two ends of a line of dominoes add up to a multiple of 5 or 3. Four play as two teams, with partners across from each other."),
        Lesson(
            "Any tile can start the line. After that, add a tile to either end of it. The halves that touch have to match, and a double goes across the line. " +
                "If you can play, you have to. If you can't, knock on the table to pass. Nobody draws: tiles that weren't dealt stay out of the hand.",
            title = "Your turn",
        ),
        Lesson(
            "Once your tile is down, add up the two ends of the line. If the total is a multiple of 5, you score a point for each five in it. If it's a multiple of 3, you score a point for each three. A total of 15 is both. " +
                "A double at an end counts both of its halves. The first tile scores too, by adding up its halves. Then peg your points.",
            title = "Scoring",
            shows = scoring,
        ),
        Lesson(
            "Playing your last tile scores 1 more point and ends the hand. In teams, play goes on until both partners are out, and that's when they score it. " +
                "A hand also ends when nobody can play, and then nobody scores for it. The next player to the left starts the next hand.",
            title = "Going out",
        ),
        Lesson(
            if (rules[FivesAndThrees.exactOption]) {
                "You have to land on $target exactly. If a tile scores more than you still need, you get none of its points."
            } else {
                "You win as soon as you reach $target, even with points to spare."
            },
            title = "Winning",
        ),
    )
}

private val scoring: Illustration get() = listOf(
    DominoLine(Domino(6, 6), right = listOf(Domino(6, 3))),
    DominoLine(Domino(6, 2), right = listOf(Domino(2, 3))),
    DominoLine(Domino(4, 1)),
    DominoLine(Domino(3, 6), right = listOf(Domino(6, 6), Domino(6, 5))),
).map { line -> Scene(endToEnd(line.tiles), line.told) }.captioned()

/** How its ends add up, and what that scores. */
private val DominoLine.told: String get() {
    val sum = "${ends.joinToString(" + ") { "${it.dots}" }} = $open"
    val parts = listOf(5 to "five", 3 to "three").filter { (part) -> open % part == 0 }.map { (part, name) -> Count(open / part, name, "${name}s") }

    return if (parts.isEmpty()) "$sum, which scores nothing." else "$sum: ${parts.joinToString(" and ")}, for ${points(worth(open))}."
}
