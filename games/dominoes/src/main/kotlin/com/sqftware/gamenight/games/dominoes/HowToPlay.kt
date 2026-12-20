package com.sqftware.gamenight.games.dominoes

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView

internal fun lessons(rules: Rules) = listOf(
    Lesson("Be the first to reach ${rules[Dominoes.targetOption]} points. Get rid of all your tiles, and you score a point for every dot on the tiles the others still hold."),
    Lesson(
        "Whoever has the highest double starts each hand with it. After that, add a tile to either end of the line. The halves that touch have to match. If your tile fits both ends, tap the one you want.",
        title = "Your turn",
        shows = matching,
    ),
    Lesson(
        if (rules[Dominoes.drawOption]) {
            "If you can't play, draw from the boneyard until you can. The last two tiles there are never drawn. Once only they are left, you pass instead."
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

private val matching: Illustration get() {
    val line = listOf(Domino(6, 6), Domino(6, 4))

    fun adding(tile: Domino, says: String): Scene {
        val turned = tile.from(line.last().second)

        return Scene(inLine(line + (turned ?: tile)), says, isAllowed = turned != null)
    }

    return Illustration(
        listOf(adding(Domino(4, 1), "A 4 goes against a 4."), adding(Domino(2, 5), "A 2 can't go against a 4.")),
        "The line ends in a 4. A tile with a 4 and a 1 can be added to it, with the 4s against each other. A tile with a 2 and a 5 can't.",
    )
}

/** These [tiles] end to end, with any double across the line. */
private fun inLine(tiles: List<Domino>): TableView {
    val starts = tiles.runningFold(0) { at, tile -> at + if (tile.isDouble) 1 else 2 }

    return TableView(
        tiles.zip(starts) { tile, start ->
            val place = PilePlace.Cell(start, 0, Shade.BARE, columns = if (tile.isDouble) 1 else 2, turn = if (tile.isDouble) 0 else 270)

            PileView(PileId("$tile"), "", PileLayout.STACK, listOf(tile), place, kind = PieceKind.DOMINO)
        },
    )
}
