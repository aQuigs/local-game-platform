package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.DominoLine
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.endToEnd

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("This is the ${if (rules[Dominoes.drawOption]) "Draw" else "Block"} game, the plainest one played with dominoes. Be the first to reach ${rules[Dominoes.targetOption]} points. Get rid of all your tiles, and you score a point for every dot on the tiles the others still hold."),
    Lesson(
        "Whoever has the highest double starts each hand with it. After that, add a tile to an end of the line. The halves that touch have to match. If your tile fits more than one end, tap the one you want, or drag it there.",
        title = "Your turn",
        shows = matching,
    ),
    Lesson(
        "The double that starts the hand is the spinner. Once there is a tile on both its left and its right, you can also play off its top and its bottom, so the line can have four ends. Other doubles have only two sides to play on.",
        title = "The spinner",
        shows = spinner,
    ).takeIf { rules[Dominoes.spinnerOption] },
    Lesson(
        if (rules[Dominoes.drawOption]) {
            "If you can't play, draw from the boneyard until you can. The last two tiles there are never drawn. Once only they are left, you pass instead." +
                rules.drawingAnyway(Dominoes)
        } else {
            "If you can't play, you pass. Tiles that weren't dealt stay out of the hand."
        },
        title = if (rules[Dominoes.drawOption]) "Drawing" else "Passing",
    ),
    Lesson(
        "If nobody can play, the hand is over, and whoever has the fewest dots wins it. They score everyone else's dots minus their own. If there's a tie for the fewest, nobody scores.",
        title = "A blocked hand",
    ),
)

internal fun allFives(rules: Rules) = listOf(
    Lesson(
        "Be the first to reach ${rules[AllFives.targetOption]} points, which ends the game at once. You score each time your tile leaves the open ends of the line adding up to a multiple of 5, and again for winning a hand. " +
            "With four players, you play in teams of two, and your partner sits across from you.",
    ),
    Lesson(
        "Whoever has the highest double starts the first hand with it. After that, whoever won the last hand starts with any tile, or after a tie, the highest double starts again. Then everyone adds a tile to an end of the line in turn. The halves that touch have to match. " +
            "If your tile fits more than one end, tap the one you want, or drag it there.",
        title = "Your turn",
        shows = matching,
    ),
    Lesson(
        "After you play a tile, add up the open ends of the line. If they come to 5, 10, 15 or any other multiple of 5, you score that many points right away. A double at an end counts both of its halves.",
        title = "Scoring",
        shows = scoring,
    ),
    Lesson(
        "The first double anyone plays is the spinner. Once there is a tile on both its left and its right, you can also play off its top and its bottom, so the line can have four ends. " +
            "From then on the spinner itself no longer counts, and its top and its bottom count only once there is a tile on them. Other doubles have only two sides to play on.",
        title = "The spinner",
        shows = spinner,
    ),
    Lesson("If you can't play, draw from the boneyard until you can. Once it is empty, you pass instead." + rules.drawingAnyway(AllFives), title = "Drawing"),
    Lesson(
        "Whoever plays their last tile wins the hand, and scores the dots on the tiles that the others still hold, rounded to the nearest 5. A partner's tiles don't count. " +
            "If nobody can play, whoever has the fewest dots wins the hand, or the team with the fewest between them. Of that team, whoever has fewer dots starts the next hand. If there's a tie for the fewest, nobody scores.",
        title = "The end of a hand",
    ),
)

private fun Rules.drawingAnyway(game: DrawGame) = if (this[game.anywayOption]) " Even if you can play, you may draw first, as many tiles as you like." else ""

private val scoring: Illustration get() {
    fun line(first: Domino, second: Domino): Scene {
        val line = DominoLine(first).adding(second, DominoLine.RIGHT)
        val scores = AllFives.pointsFor(line) > 0
        val halves = line.ends.flatMap { end -> List(if (end.dots > end.number) 2 else 1) { end.number } }

        return Scene(endToEnd(line.tiles), "${halves.joinToString(" + ")} = ${line.open}" + if (scores) "" else ", no points", isAllowed = scores)
    }

    return Illustration(
        listOf(line(Domino(4, 2), Domino(2, 1)), line(Domino(2, 4), Domino(4, 4)), line(Domino(6, 2), Domino(2, 1))),
        "Three lines. The ends of the first are a 4 and a 1, which make 5, so it scores. The second ends in a 2 and a double 4, which make 10, so it scores too. The ends of the third are a 6 and a 1, which make 7, so it scores nothing.",
    )
}

private val matching: Illustration get() {
    val line = listOf(Domino(6, 6), Domino(6, 4))

    fun adding(tile: Domino, says: String): Scene {
        val turned = tile.from(line.last().second)

        return Scene(endToEnd(line + (turned ?: tile)), says, isAllowed = turned != null)
    }

    return Illustration(
        listOf(adding(Domino(4, 1), "A 4 goes against a 4."), adding(Domino(2, 5), "A 2 can't go against a 4.")),
        "The line ends in a 4. A tile with a 4 and a 1 can be added to it, with the 4s against each other. A tile with a 2 and a 5 can't.",
    )
}

private val spinner: Illustration get() {
    val onOneSide = DominoLine(spins = true).adding(Domino(6, 6), DominoLine.START).adding(Domino(6, 1), DominoLine.RIGHT)
    val onBothSides = onOneSide.adding(Domino(6, 4), DominoLine.LEFT)
    val tile = Domino(6, 3)

    fun above(line: DominoLine, says: String) = Scene(crossed(line.copy(up = listOf(tile))), says, isAllowed = DominoLine.UP in line.placesFor(tile))

    return Illustration(
        listOf(above(onBothSides, "Its left and right are covered."), above(onOneSide, "Its left is still open.")),
        "Two double sixes, each with a tile above it. The first has a tile on its left and its right too, so the one above is allowed. The second has none on its left, so it isn't.",
    )
}

/** A spinner with up to one tile on its left, on its right and above it, as they lie on the table: on squares as much taller than wide as a domino is, two to the width of one. */
private fun crossed(line: DominoLine): TableView {
    fun lying(pile: PileId, column: Int, row: Int, turn: Int): PileView? {
        // As high beside the spinner as that is, to be level with its middle
        val place = PilePlace.Cell(column, row, Shade.BARE, columns = if (turn % 180 == 0) 2 else 4, rows = 2, turn = turn)

        return line[pile].singleOrNull()?.let { dominoPile(pile, "", PileLayout.STACK, listOf(it), place) }
    }

    return TableView(
        listOfNotNull(
            lying(DominoLine.START, column = 4, row = 2, turn = 0),
            lying(DominoLine.LEFT, column = 0, row = 2, turn = 90),
            lying(DominoLine.RIGHT, column = 6, row = 2, turn = 270),
            lying(DominoLine.UP, column = 4, row = 0, turn = 180),
        ),
    )
}
