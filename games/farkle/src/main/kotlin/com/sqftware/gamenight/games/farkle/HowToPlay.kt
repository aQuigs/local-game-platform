package com.sqftware.gamenight.games.farkle

import com.sqftware.gamenight.games.farkle.Farkle.scoring
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.grouped

internal fun lessons(rules: Rules): List<Lesson> {
    val target = rules[Farkle.targetOption].grouped
    val opening = rules[Farkle.openingOption]
    val scoring = rules.scoring

    return listOf(
        Lesson("Have the most points once someone has reached $target."),
        Lesson(
            "Roll the six dice. All the dice that score start out picked, and a tap puts one back. Keep at least one of them and roll the rest, as many times as you like. What you keep adds to your points for the turn. " +
                "But if nothing you roll scores, that's a Farkle. You lose all your points for the turn, and it's the next player's turn.",
            title = "Your turn",
            shows = scoring.turn(),
        ),
        Lesson(
            "A 1 scores ${scoring.score(1)} and a 5 scores ${scoring.score(5)}. Any other number only scores as part of a set. Three of a kind score 100 times their number, but three 1s score ${scoring.score(1, 1, 1).grouped}. " +
                "Four, five or six of a kind, a straight, three pairs and two triplets score more, as listed above. A set has to come in one roll. Dice that you kept from an earlier roll never add to one.",
            title = "What scores",
            shows = scoring.sets(),
        ),
        Lesson("If all six dice score, you have hot dice. Keep them all, and you can roll all six again.", title = "Hot dice", shows = scoring.hotDice()),
        Lesson(
            "Bank before you Farkle, and your points for the turn are added to your score, with everything that scores in your last roll." +
                (if (opening > 0) " The first time you bank, you need at least ${opening.grouped} points from that turn." else "") +
                " Once someone reaches $target, everyone else has one last turn to beat them.",
            title = "Banking",
        ),
    )
}

private fun Scoring.turn(): Illustration {
    val (first, second, last) = listOf(listOf(1, 2, 4, 4, 4, 6), listOf(5, 3), listOf(2))
    val kept = score(1, 4, 4, 4)
    val both = kept + score(5)
    check(scorers(last).isEmpty())

    return Illustration(
        listOf(
            Scene(rolled(first), "A 1 and three 4s score ${kept.grouped}. Keep them, and roll the other two."),
            Scene(rolled(second), "A 5 makes it ${both.grouped}. Keep it, and roll the last one."),
            Scene(rolled(last), "A 2 scores nothing. That's a Farkle, and you lose all ${both.grouped}."),
        ),
        "You roll 1, 2, 4, 4, 4 and 6. The 1 and the three 4s score ${kept.grouped}, so you keep them and roll the other two. A 5 and a 3 come up. The 5 makes it ${both.grouped}, so you keep it and roll the last die. " +
            "It shows a 2, which scores nothing. That's a Farkle, and you lose all ${both.grouped} points.",
    )
}

private fun Scoring.sets(): Illustration {
    val (together, apart) = score(5, 5, 5) to score(5) + score(5, 5)

    return Illustration(
        listOf(
            Scene(rolled(listOf(5, 5, 5)), "Three 5s in one roll score ${together.grouped}."),
            Scene(rolled(listOf(5)), "A 5, and then two more in a later roll, score only ${apart.grouped}.", next = rolled(listOf(5, 5))),
        ),
        "Three 5s in one roll score ${together.grouped}. A 5, and then two more in a later roll, score only ${apart.grouped}.",
    )
}

private fun Scoring.hotDice(): Illustration {
    val dice = listOf(1, 3, 3, 3, 5, 5)
    check(scorers(dice).size == dice.size)

    return Illustration(listOf(Scene(rolled(dice), "All six score")), "In a roll of 1, 3, 3, 3, 5 and 5, all six dice score.")
}

private fun Scoring.score(vararg dice: Int) = checkNotNull(of(dice.asList())).points

/** With those that score nothing dimmed. */
private fun Scoring.rolled(dice: List<Int>) =
    TableView(listOf(PileView(Farkle.dice, "", PileLayout.ROW, dice.map(::orange), kind = PieceKind.DIE, faded = dice.indices.toSet() - scorers(dice))))
