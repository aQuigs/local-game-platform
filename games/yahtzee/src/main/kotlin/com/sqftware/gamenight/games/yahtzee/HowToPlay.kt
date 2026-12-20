package com.sqftware.gamenight.games.yahtzee

import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.laid

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson("Have the most points once everyone has filled their column of the score sheet. You can also play alone, for the best total you can get."),
    Lesson(
        "On your turn, roll the five dice. Tap any you want to keep, and roll the rest again, up to ${Yahtzee.ROLLS} rolls in all. Then choose a line of the sheet to score your dice on. " +
            "You use each line only once, so when nothing fits, you have to take a 0 somewhere.",
        title = "Your turn",
        shows = Illustration(
            listOf(rolled(dice(4, 1, 4, 6, 2), "Here you could keep the two 4s."), rolled(dice(4, 4, 4, 3, 6), "Another 4. Keep all three."), rolled(dice(4, 4, 4, 4, 2), "That's four of a kind.")),
            "Say you roll two 4s and keep them, then another, and then a fourth: that's four of a kind.",
        ),
    ),
    Lesson(
        "Each of the top six lines, Ones to Sixes, scores only the dice with that number. If those lines come to ${Scored.ENOUGH} or more, you get a bonus of ${Scored.BONUS}. Three of each number is just enough.",
        title = "Ones to Sixes",
        shows = scored(Box.FIVES to dice(5, 5, 2, 5, 1)),
    ),
    Lesson(
        "Each of the other lines needs its dice to fit, or scores 0. Only Chance takes any dice at all.",
        title = "The other lines",
        shows = scored(
            Box.THREE_OF_A_KIND to dice(5, 5, 5, 2, 1),
            Box.FOUR_OF_A_KIND to dice(6, 6, 6, 6, 3),
            Box.FULL_HOUSE to dice(3, 3, 3, 5, 5),
            Box.SMALL_STRAIGHT to dice(2, 3, 4, 5, 2),
            Box.LARGE_STRAIGHT to dice(2, 3, 4, 5, 6),
            Box.YAHTZEE to dice(4, 4, 4, 4, 4),
            Box.CHANCE to dice(6, 2, 5, 1, 6),
        ),
    ),
    Lesson(
        "If you scored ${Box.YAHTZEE_POINTS} for a Yahtzee, each one after that gets you a bonus of ${Yahtzee.EXTRA}. Once your Yahtzee line is used, even for a 0, you have to score another Yahtzee on the line for its number. " +
            "If that line is used too, the Yahtzee counts as anything you like on the other lines, such as a large straight.",
        title = "More Yahtzees",
    ).takeIf { rules[Yahtzee.extrasOption] },
)

private fun scored(vararg rolls: Pair<Box, List<Die>>): Illustration {
    val said = rolls.map { (box, dice) -> dice to box.says(box.points(dice)) }

    return Illustration(said.map { (dice, says) -> rolled(dice, says) }, said.joinToString(" ") { (dice, says) -> "With ${dice.joinToString { "${it.face}" }}: $says" })
}

private fun rolled(dice: List<Die>, caption: String) = Scene(laid(dice, kind = PieceKind.DIE), caption)

/** What it takes, for dice that score so many [points]. */
private fun Box.says(points: Int): String = when (this) {
    Box.THREE_OF_A_KIND, Box.FOUR_OF_A_KIND -> "$label scores all five dice added up: $points here."
    Box.FULL_HOUSE -> "$label scores $points: three of one number and two of another."
    Box.SMALL_STRAIGHT -> "$label scores $points: four numbers in a row."
    Box.LARGE_STRAIGHT -> "$label scores $points: five numbers in a row."
    Box.YAHTZEE -> "$label scores $points: five of a kind."
    Box.CHANCE -> "$label scores any dice added up: $points here."
    else -> "The $label line scores $points here."
}

private fun dice(vararg faces: Int) = faces.map(::Die)
