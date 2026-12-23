package com.sqftware.gamenight.games.triominoes

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Triomino
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules) = listOf(
    Lesson(
        "Score points by laying three-sided tiles. " +
            if (rules[Triominoes.targetOption] == Triominoes.ONE_ROUND) "Whoever has the most after one round wins." else "Once someone has ${rules[Triominoes.targetOption]}, that round is the last, and whoever has the most wins.",
    ),
    Lesson(
        "Whoever has the highest triple, like 5-5-5, starts with it and scores ${Triominoes.OPENING} extra. Starting with 0-0-0 scores ${Triominoes.OPENING_ZEROS}. With no triples, the highest tile starts.",
        title = "Starting a round",
    ),
    Lesson(
        "Lay a tile against one on the table. The numbers have to match at every corner that touches. You score the three numbers on your tile. " +
            "If nothing fits, or you don't want to play, draw a tile and lose ${Triominoes.DRAWN} points, up to three times. If the third doesn't fit either, lose ${Triominoes.STUCK} more, and your turn is over.",
        title = "Your turn",
        shows = matching,
    ),
    Lesson(
        "To build a bridge, match one side of your tile, and the corner across from it. To close a hexagon, lay the last of six tiles around a point." +
            if (rules[Triominoes.extendOption]) " A tile that adds to a bridge by matching two sides, without closing a hexagon, scores $BRIDGE more too." else "",
        title = "Bridges and hexagons",
        shows = bonuses,
    ),
    Lesson("Whoever runs out of tiles scores ${Triominoes.OUT}, plus the numbers on everyone else's. If nobody can play, everyone loses what's on their own tiles.", title = "The end of a round"),
)

private val matching: Illustration get() {
    val first = mapOf(Place(0, 0) to Triomino(1, 3, 5))

    fun laying(tile: Triomino, says: String): Scene {
        val place = Place(1, 0)
        val fitted = first.fitted(tile, place)

        return Scene(shown(first + (place to (fitted ?: tile.copy(isUp = place.isUp)))), says, isAllowed = fitted != null)
    }

    val fits = Triomino(1, 2, 3)

    return Illustration(
        listOf(laying(fits, "The 1s match, and so do the 3s. This tile scores ${fits.points}."), laying(Triomino(1, 2, 4), "The 1s match, but a 4 can't go against a 3.")),
        "A tile with 1, 3 and 5 lies on the table. A tile with 1, 2 and 3 fits beside it, with the 1s together and the 3s together, and scores ${fits.points}. A tile with 1, 2 and 4 doesn't fit there, since its 4 would be at the 3.",
    )
}

private val bonuses: Illustration get() {
    val bridge = listOf(
        Place(0, 1) to Triomino(1, 4, 0),
        Place(1, 1) to Triomino(4, 5, 0),
        Place(2, 1) to Triomino(4, 4, 5),
        Place(2, 0) to Triomino(3, 4, 4),
        Place(3, 0) to Triomino(3, 3, 4),
        Place(3, -1) to Triomino(2, 3, 3),
        Place(2, -1) to Triomino(0, 2, 3),
        Place(1, -1) to Triomino(0, 3, 3),
        Place(0, 0) to Triomino(3, 4, 1),
    )
    val hexagon = listOf(
        Place(0, 1) to Triomino(4, 0, 3),
        Place(1, 1) to Triomino(0, 1, 3),
        Place(2, 1) to Triomino(0, 1, 1),
        Place(2, 0) to Triomino(0, 1, 0),
        Place(1, 0) to Triomino(4, 0, 0),
        Place(0, 0) to Triomino(4, 0, 4),
    )

    return Illustration(
        listOf(finished(bridge) { "Bridge: +$it" }, finished(hexagon) { "Hexagon: +$it" }),
        "To build a bridge, the last tile matches one side of a tile, and the corner across from that side matches another tile. That scores $BRIDGE more. " +
            "To close a hexagon, the last tile fills the gap that five tiles leave around a point. That scores $HEXAGON more.",
    )
}

/** What the last of these tiles earns by where it lies, once each has been fitted to those before it. */
private fun finished(tiles: List<Pair<Place, Triomino>>, says: (more: Int) -> String): Scene {
    val before = tiles.dropLast(1).fold(emptyMap<Place, Triomino>()) { laid, tile -> laid.with(tile) }
    val bonus = checkNotNull(before.bonus(tiles.last().first, extending = false))

    return Scene(shown(before.with(tiles.last())), says(bonus.points))
}

private fun Map<Place, Triomino>.with(tile: Pair<Place, Triomino>) = this + (tile.first to checkNotNull(fitted(tile.second, tile.first)))

private fun shown(laid: Map<Place, Triomino>): TableView {
    val round = Triominoes.deal(listOf(listOf(Triomino(0, 0, 0)), listOf(Triomino(0, 0, 1)))).copy(laid = laid)
    val tiles = Triominoes.view(round, Seat(0)).piles.filter { it.place is PilePlace.Cell && it.pieces.isNotEmpty() }
    val places = tiles.map { it.place as PilePlace.Cell }

    return TableView(tiles).part(places.minOf { it.column }..places.maxOf { it.column }, places.minOf { it.row }..places.maxOf { it.row })
}
