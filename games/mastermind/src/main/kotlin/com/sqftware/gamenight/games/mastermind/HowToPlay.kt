package com.sqftware.gamenight.games.mastermind

import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules) = listOf(
    Lesson(
        "One player hides a code of four colored pegs, and the other has $GUESSES guesses to crack it. " +
            rules[Mastermind.codesOption].let { if (it == 1) "Then you switch." else "You take turns until each of you has had $it codes to crack." } + " Whoever needs fewer guesses wins.",
    ),
    Lesson(
        "Tap a color for each hole, from the left. Tap a peg to take it back, and the next color goes there. " +
            if (rules[Mastermind.repeatsOption]) "The same color can be in a code more than once." else "No color can be in a code more than once, but one can be in a guess.",
        title = "Making a code",
    ),
    Lesson(
        "Guess the same way. Each guess is scored with little pegs: a black one for each peg of the right color in the right hole, and a white one for each of a right color in the wrong hole. Which is which, you have to work out. " +
            "A code that is not cracked counts as ${GUESSES + 1} guesses.",
        title = "Guessing",
        shows = guesses,
    ),
)

/** What a guess scores, as [says] tells it. */
private class Scored(val guess: Pegs, val key: Key, val says: String)

private val guesses: Illustration get() {
    val code = listOf(Dye.RED, Dye.YELLOW, Dye.BLUE, Dye.BLACK)
    val scored = listOf(
        Scored(listOf(Dye.RED, Dye.GREEN, Dye.GREEN, Dye.GREEN), Key(right = 1, misplaced = 0), "Black: the red peg is in the right hole."),
        Scored(listOf(Dye.GREEN, Dye.RED, Dye.GREEN, Dye.GREEN), Key(right = 0, misplaced = 1), "White: the red peg is in the wrong hole."),
        Scored(listOf(Dye.RED, Dye.BLUE, Dye.YELLOW, Dye.GREEN), Key(right = 1, misplaced = 2), "Red is right, and blue and yellow are in the wrong holes."),
    )
    check(scored.all { code.key(it.guess) == it.key })

    val maker = Seat(0)
    val view = Mastermind.view(MastermindState(repeats = false, rounds = 2, maker, Stage.GUESSING, code, scored.map { it.guess } + listOf(List(HOLES) { null })), maker)

    return Illustration(
        listOf(Scene(view.row(0), "Say this is the code.")) + scored.mapIndexed { index, guess -> Scene(view.row(GUESSES - index), guess.says) },
        "Say the code is red, yellow, blue and black. Red and three greens score a black peg, since red is in the right hole. Green, red and two greens score a white peg, since red is in the wrong hole. " +
            "Red, blue, yellow and green score a black peg and two white ones.",
    )
}

/** The pegs in a [row] of the board, on brown squares, since the board as a whole is one picture. A score has room for one little peg for each hole. */
private fun TableView.row(row: Int): TableView {
    val pegs = piles.mapNotNull { pile ->
        val place = (pile.place as? PilePlace.Cell)?.takeIf { it.row == row && pile.pieces.isNotEmpty() }
        val gaps = if (pile.layout == PileLayout.SPREAD) (pile.pieces.size until HOLES).toSet() else emptySet()

        place?.let { pile.copy(place = it.copy(row = 0, shade = Shade.BARE), gaps = gaps) }
    }
    val squares = listOf(PilePlace.Cell(0, 0, Shade.DARK, columns = KEY)) + List(HOLES) { PilePlace.Cell(KEY + it, 0, Shade.DARK) }

    return TableView(squares.map { PileView(PileId("square ${it.column}"), "", PileLayout.STACK, emptyList(), it, kind = PieceKind.PIN) } + pegs)
}
