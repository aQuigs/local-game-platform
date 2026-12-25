package com.sqftware.gamenight.games.mexicantrain

import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.hasFeet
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
import com.sqftware.gamenight.table.dominoPile
import com.sqftware.gamenight.table.endToEnd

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
    (if (rules.hasFeet) Lesson(
        "A double needs three tiles on it, and nothing else can be played until it has them, or no more are left that fit. If you play one, you have to " +
            (if (rules[MexicanTrain.anywhereOption]) "play another tile right away, on it or on any train you can." else "put the first tile on it right away.") +
            " Then everyone in turn adds one if they can. If you can't, draw a tile. Your train opens only if the double still has nothing on it. Each of the three goes on as a branch of that train.",
        title = "Chicken foot",
        shows = foot,
    ) else Lesson(
        "If you play a double, you have to " +
            (if (rules[MexicanTrain.anywhereOption]) "play another tile right away, on it or on any train you can. If you leave it uncovered" else "cover it with another tile right away. If you can't") +
            ", the next player has to cover it, and nothing else can be played until someone does.",
        title = "Doubles",
        shows = double,
    )).takeIf { rules[MexicanTrain.doublesOption] },
)

private val matching: Illustration get() {
    val train = listOf(engine, Domino(HIGHEST, 4))

    fun adding(tile: Domino, says: String): Scene {
        val turned = tile.from(train.last().second)

        return Scene(endToEnd(train + (turned ?: tile)), says, isAllowed = turned != null)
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

    fun train(id: PileId, says: String) = Scene(lane(listOf(engine) + state.trains.getValue(id), isOpen = id.seat in state.open), says, isAllowed = id in allowed)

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
    listOf(Scene(endToEnd(listOf(engine, Domino(HIGHEST, 4), Domino(4, 4), Domino(4, 9))), "The last tile covers the double four.")),
    "A double four lies across a train that ended in a 4. The tile after it, with a 4 and a 9, covers it.",
)

private val foot: Illustration get() {
    val train = listOf(Domino(HIGHEST, 4), Domino(4, 4))
    // Slanted off the corners of the double, as they are laid on a real table
    val toes = listOf(Domino(4, 9), Domino(4, 1), Domino(4, 6)).mapIndexed { row, tile ->
        dominoPile(PileId("$tile"), "", PileLayout.STACK, listOf(tile), PilePlace.Cell(3, row, Shade.BARE, columns = 2, turn = 225 + 45 * row))
    }
    val lying = endToEnd(train).piles.map { it.copy(place = (it.place as PilePlace.Cell).copy(row = 1)) }

    return Illustration(
        listOf(Scene(TableView(lying + toes), "Three tiles on the double four")),
        "A double four lies across a train that ended in a 4. Three tiles with a 4 go out from its other side, one straight on and one slanted off each corner, like the toes of a chicken's foot.",
    )
}

/** A train of these [tiles], and past one that [isOpen] its marker. */
private fun lane(tiles: List<Domino>, isOpen: Boolean): TableView {
    val train = endToEnd(tiles)
    val past = PilePlace.Cell(train.piles.sumOf { (it.place as PilePlace.Cell).columns }, 0, Shade.BARE)
    val marker = PileView(PileId("marker"), "", PileLayout.STACK, emptyList(), past, chips = MexicanTrain.marker, kind = PieceKind.DOMINO)

    return if (isOpen) train.copy(piles = train.piles + marker) else train
}
