package com.sqftware.gamenight.games.blokus

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Polyomino.I3
import com.sqftware.gamenight.table.Polyomino.L4
import com.sqftware.gamenight.table.Polyomino.T4
import com.sqftware.gamenight.table.Polyomino.V3
import com.sqftware.gamenight.table.Polyomino.X
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.TileSet
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.table.showMoves

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Cover as many squares of the board as you can with your color, and leave the others no room for theirs."),
    Lesson(
        "Blue goes first, then yellow, red and green. The first piece of each color covers a corner of the board.",
        title = "Starting",
        shows = Illustration(listOf(scene("In a corner", V3.at(0, 0)), scene("Anywhere else", V3.at(3, 2))), "A blue piece may start in a corner of the board, but not in the middle."),
    ),
    Lesson(
        "Every piece after that touches one of its own color at a corner, but never along a side.",
        title = "Your turn",
        shows = Illustration(
            listOf(scene("At a corner", V3.at(0, 0), T4.at(2, 2)), scene("Along a side", V3.at(0, 0), T4.at(2, 1)), scene("Not at all", V3.at(0, 0), T4.at(4, 2))),
            "A second blue piece may touch the first at a corner. It may not touch it along a side, or lie apart from it.",
        ),
    ),
    Lesson(
        "Pieces of other colors may touch yours in any way.",
        title = "Other colors",
        shows = Illustration(listOf(scene("Side by side", V3.at(0, 0), X.at(3, 1, set = 1), T4.at(2, 2))), "A blue piece lies along the side of a yellow one, and touches another blue piece at a corner."),
    ),
    Lesson(
        "Turn a piece or flip it over before you place it.",
        title = "Any way around",
        shows = Illustration(listOf(scene("As it is", L4.at(2, 2), isJudged = false), scene("Turned", L4.at(2, 2, lie = 1), isJudged = false), scene("Flipped", L4.at(2, 2, lie = 4), isJudged = false)), "The same piece as it is, turned a quarter, and flipped over."),
    ),
    ending(rules),
    Lesson(
        if (rules[Blokus.teamsOption]) {
            "With 4 players, blue and red are partners against yellow and green, and count together. With 2 players, each has two of those colors. With 3, everyone takes turns with green, which counts for nobody."
        } else {
            "With 2 players, one has blue and red, and the other has yellow and green. With 3, everyone takes turns with green, which counts for nobody."
        },
        title = "Who has which color",
    ),
)

private fun ending(rules: Rules): Lesson {
    val canPass = !rules[showMoves]
    val passing = if (canPass) "If you can't find a place, you can pass, and try again on your next turn. " else ""
    val over = "A color with no room for any of its pieces is passed over from then on. When none can go${if (canPass) ", or all pass in a row" else ""}, "
    val scoring = if (rules[Blokus.advanced]) {
        "each square you have left takes away a point. A color with every piece laid gets 15 points, and 5 more if its single square went last. The most points win."
    } else {
        "whoever has the fewest squares left wins."
    }

    return Lesson(
        passing + over + scoring,
        title = "The end",
        shows = Illustration(listOf(scene("Blue is stuck", V3.at(0, 0), I3.at(2, 0, lie = 1, set = 1), isJudged = false)), "A yellow piece covers both squares where another blue piece could touch the first at a corner."),
    )
}

private const val SMALL = 7

private fun Polyomino.at(x: Int, y: Int, lie: Int = 0, set: Int = 0) = Laid(set, this, lie, x, y)

/** The last of these [laid] on a small board, as the rules have it if it [isJudged]. */
private fun scene(caption: String, vararg laid: Laid, isJudged: Boolean = true): Scene {
    val last = laid.last()

    return Scene(TableView(listOf(Blokus.pile(Tiling(SMALL, DYES.map { TileSet(it, Seat(0), emptyList()) }, laid.toList())))), caption, isAllowed = if (isJudged) last.fits(laid.toList().dropLast(1).room(last.set, SMALL)) else null)
}
