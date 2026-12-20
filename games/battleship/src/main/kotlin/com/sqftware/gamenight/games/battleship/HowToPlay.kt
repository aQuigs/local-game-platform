package com.sqftware.gamenight.games.battleship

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
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("Sink the other player's five ships before they sink yours."),
    Lesson(
        "First put your ships on your tray, across or down. The picture shows how many holes long each one is. Tap a ship, then where its first hole goes, or drag it there. Tap it again to turn it, or shuffle them all.",
        title = "Your fleet",
        shows = fleet,
    ),
    Lesson("Ships can't touch, even at a corner.", title = "Keeping apart", shows = touching(rules[Battleship.touchOption])).takeIf { !rules[Battleship.touchOption] },
    Lesson(
        when (rules[Battleship.shotsOption]) {
            Battleship.SALVO -> "Take turns. Fire one shot for each of your ships still afloat: put a peg in a hole of your grid for each, and fire them all at once."
            Battleship.UNTIL_A_MISS -> "Take turns. Put a peg in a hole of your grid and fire. After a hit, fire again."
            else -> "Take turns. Put a peg in a hole of your grid and fire."
        },
        title = "Your turn",
    ),
    Lesson(
        "The other player's answer comes by itself: a red peg for a hit, a white one for a miss. " +
            if (rules[Battleship.namingOption]) "They name the ship that is hit, and say when it is sunk." else "Once every hole of a ship is hit, it is sunk, and they say which one it was.",
        title = "Hits and misses",
        shows = shots,
    ),
)

private val fleet get() = Illustration(
    Ship.entries.map { ship -> Scene(sea(columns = ship.size, rows = 1, mapOf(ship to Lying(Square(0, 0)))), "${ship.word.replaceFirstChar(Char::titlecase)}: ${ship.size}") },
    "The five ships: ${Ship.entries.joinToString { "a ${it.word}, ${it.size} holes long" }}.",
)

private fun touching(canTouch: Boolean): Illustration {
    val cruiser = mapOf(Ship.CRUISER to Lying(Square(0, 0)))

    fun beside(lying: Lying, says: String) =
        Scene(sea(columns = 4, rows = 3, cruiser + (Ship.DESTROYER to lying)), says, isAllowed = cruiser.allowing(Ship.DESTROYER, canTouch)(lying))

    return Illustration(
        listOf(beside(Lying(Square(1, 2)), "Apart"), beside(Lying(Square(1, 1)), "Side by side"), beside(Lying(Square(3, 1), isDown = true), "At a corner")),
        "Two ships can lie with a row of holes between them. They can't lie side by side, or touch at a corner.",
    )
}

private val shots: Illustration get() {
    val (you, foe) = Seat(0) to Seat(1)
    val theirs = mapOf(Ship.DESTROYER to Lying(Square(1, 1)))
    val shots = listOf(Square(0, 0), Square(1, 1), Square(2, 1))

    val scenes = shots.indices.map { last ->
        val fired = BattleshipState(Rules.DEFAULT, first = you, seed = 0, fleets = listOf(emptyMap(), theirs), volleys = shots.take(last + 1).map { Volley(you, listOf(it)) })
        val hits = fired.hits(you)
        val pegs = fired.shots(you).zip(hits) { square, isHit -> square to if (isHit) Case.redAbove else Case.whiteAbove }

        Scene(sea(columns = 4, rows = 3, theirs, pegs.toMap()), if (fired.sunk(foe).isNotEmpty()) "Sunk" else if (hits.last()) "Hit" else "Miss")
    }

    return Illustration(
        scenes,
        "Three shots at a destroyer, which is hidden from whoever fires. The first misses and gets a white peg. The second hits one of its two holes and gets a red peg. The third hits the other, and the destroyer is sunk.",
        inOrder = true,
    )
}

/** Some of a tray, which as a whole is one picture, with a [fleet] on it and [pegs] on that. */
private fun sea(columns: Int, rows: Int, fleet: Fleet, pegs: Map<Square, Token> = emptyMap()): TableView {
    fun pile(name: String, piece: Token?, place: PilePlace.Cell, label: String = "") = PileView(PileId(name), label, PileLayout.STACK, listOfNotNull(piece), place, kind = PieceKind.MODEL)

    // Its label is printed on a dyed square, where a dot looks like a hole
    val water = (0 until rows).flatMap { row -> (0 until columns).map { pile(Square(it, row).called, null, PilePlace.Cell(it, row, dye = Dye.BLUE), label = "•") } }
    val ships = fleet.map { (ship, lying) ->
        val (across, down) = if (lying.isDown) 1 to ship.size else ship.size to 1

        pile(ship.word, Case.model(ship, lying.isDown, isAbove = true), PilePlace.Cell(lying.first.column, lying.first.row, Shade.BARE, across, down))
    }

    return TableView(water + ships + pegs.map { (square, peg) -> pile("peg ${square.called}", peg, PilePlace.Cell(square.column, square.row, Shade.BARE)) })
}
