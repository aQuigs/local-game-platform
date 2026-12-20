package com.sqftware.gamenight.games.mexicantrain

import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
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

private val engine = Domino(HIGHEST, HIGHEST)

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("Get rid of your tiles. When someone has played their last, everyone else adds up the dots they still hold. Whoever has the fewest after ${rules[MexicanTrain.roundsOption]} rounds wins."),
    Lesson(
        "Every train starts from the engine, the double in the middle: the double twelve in the first round, the double eleven in the next, and so on. On your turn, add one tile to a train. The halves that touch have to match.",
        title = "Your turn",
        shows = matching,
    ),
    Lesson(
        "You can play on your own train, on the Mexican Train, or on anyone's train that is open. If you can play, you have to. If you can't, draw a tile. If that doesn't fit either, your train is open, and everyone can play on it until you do. " +
            "An open train has a marker. If nobody can play and there are no tiles left to draw, the round is over, and everyone adds up their dots.",
        title = "Where you can play",
        shows = trains,
    ),
    Lesson(
        "If you play a double, you have to cover it with another tile right away. If you can't, the next player has to, and nothing else can be played until someone does.",
        title = "Doubles",
        shows = double,
    ).takeIf { rules[MexicanTrain.doublesOption] },
)

private val matching: Illustration get() {
    val train = listOf(engine, Domino(HIGHEST, 4))

    fun adding(tile: Domino, says: String): Scene {
        val turned = tile.from(train.last().second)

        return Scene(inLine(train + (turned ?: tile)), says, isAllowed = turned != null)
    }

    return Illustration(
        listOf(adding(Domino(4, 9), "A 4 goes against a 4."), adding(Domino(6, 2), "A 6 can't go against a 4.")),
        "A train starts from the double twelve and ends in a 4. A tile with a 4 and a 9 can be added to it, with the 4s against each other. A tile with a 6 and a 2 can't.",
    )
}

private val trains: Illustration get() {
    val (you, closed, open) = List(3, ::Seat)
    val state = MexicanTrain.deal(engine, listOf(listOf(Domino(4, 9), Domino(0, 0)), listOf(Domino(1, 0)), listOf(Domino(2, 0)))).copy(
        trains = mapOf(
            MexicanTrain.train(you) to listOf(Domino(HIGHEST, 7), Domino(7, 4)),
            MexicanTrain.mexicanTrain to listOf(Domino(HIGHEST, 1), Domino(1, 4)),
            MexicanTrain.train(closed) to listOf(Domino(HIGHEST, 10), Domino(10, 4)),
            MexicanTrain.train(open) to listOf(Domino(HIGHEST, 3), Domino(3, 4)),
        ),
        open = setOf(open),
    )
    val allowed = MexicanTrain.choices(state, you).map { (it.move as Move.Play).to }

    fun train(id: PileId, says: String) = Scene(inLine(listOf(engine) + state.trains.getValue(id), isOpen = id.seat in state.open), says, isAllowed = id in allowed)

    return Illustration(
        listOf(
            train(MexicanTrain.train(you), "Your own train"),
            train(MexicanTrain.mexicanTrain, "The Mexican Train"),
            train(MexicanTrain.train(closed), "Someone else's train"),
            train(MexicanTrain.train(open), "Someone else's open train, with a marker"),
        ),
        "Four trains. You can play on your own, on the Mexican Train, and on someone else's that has a marker beside it. You can't play on someone else's that has none.",
    )
}

private val double get() = Illustration(
    listOf(Scene(inLine(listOf(engine, Domino(HIGHEST, 4), Domino(4, 4), Domino(4, 9))), "The last tile covers the double four.")),
    "A double four lies across a train that ended in a 4. The tile after it, with a 4 and a 9, covers it.",
)

/** These [tiles] end to end, with any double across the line, and past a train that [isOpen] its marker. */
private fun inLine(tiles: List<Domino>, isOpen: Boolean = false): TableView {
    val starts = tiles.runningFold(0) { at, tile -> at + if (tile.isDouble) 1 else 2 }
    val laid = tiles.zip(starts) { tile, start ->
        val place = PilePlace.Cell(start, 0, Shade.BARE, columns = if (tile.isDouble) 1 else 2, turn = if (tile.isDouble) 0 else 270)

        PileView(PileId("$tile"), "", PileLayout.STACK, listOf(tile), place, kind = PieceKind.DOMINO)
    }
    val marker = PileView(PileId("marker"), "", PileLayout.STACK, emptyList(), PilePlace.Cell(starts.last(), 0, Shade.BARE), chips = MexicanTrain.marker, kind = PieceKind.DOMINO)

    return TableView(laid + listOfNotNull(marker.takeIf { isOpen }))
}
