package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.square

internal fun lessons(rules: Rules) = listOfNotNull(
    Lesson("Keep your stone on the board longer than everyone else. It follows the paths on the tiles that you and the others lay."),
    Lesson("Everyone gets ${Tsuro.HELD} tiles, which only they see. In turn, each player sets their stone on any mark along the edge of the board.", title = "The start"),
    Lesson(
        "Lay one of your tiles on the square in front of your stone, turned any way you like. Your stone goes along its path as far as it leads, over every tile it comes to, " +
            "and so does any other stone in front of that square. Then you draw a tile.",
        title = "Your turn",
        shows = following,
    ),
    Lesson(
        "A stone whose path leads to the edge is out. " +
            if (rules[Tsuro.leaving]) "You may lay a tile that does that to your own stone, or that runs it into another."
            else "You can't lay a tile that does that to your own stone, unless every tile you hold does, whichever way you turn it. You may run into another stone, though.",
        title = "Off the board",
        shows = leaving(rules),
    ),
    Lesson(
        "The tiles of a player who is out are shuffled into the draw pile. With ${Tsuro.DRAGONS_FROM} or more players, the first who can't draw because the pile is empty takes the dragon tile. " +
            "Once there are tiles again, that player gives the dragon back and draws first. Then everyone draws in turn, one tile at a time, until all have ${Tsuro.HELD} or the pile is empty. If the player with the dragon is out, it goes to the next one with fewer than ${Tsuro.HELD} tiles.",
        title = "The dragon tile",
        shows = Illustration(listOf(Scene(laid(listOf(DRAGON), kind = PieceKind.SQUARE_TILE))), "It has the head of a red dragon on it."),
    ),
    if (rules[Tsuro.bonus]) Lesson("With ${Tsuro.DRAGONS_FROM} or more players, if your tile sends others off the board, you may swap any of your tiles for as many of theirs before the rest are shuffled into the draw pile.", title = "Elimination bonus") else null,
    Lesson("The last stone on the board wins. If the last ones leave it together, or there are no more tiles to lay, their players share the win.", title = "Winning"),
)

private val white = Seat(0)
private val blue = Seat(1)

/** White's turn, near the top left corner, with other stones and tiles as given. */
private fun turn(tile: Tile, stones: Map<Seat, Spot>, laid: Map<Square, Tile>) =
    TsuroState(Rules.DEFAULT, 0, white, List(3) { listOf(tile.number, tile.number) }, emptyList(), laid, stones + (Seat(2) to Spot(square("f1"), 5)), phase = Phase.Laying)

/** White's turn, with Blue's stone in front of the same square. */
private fun meeting(tile: Tile) = turn(tile, mapOf(white to Spot(square("b5"), 6), blue to Spot(square("b5"), 1)), mapOf(square("a5") to Tile(26), square("b6") to Tile(9)))

/** The top left of the board, so many squares each way. */
private fun TsuroState.shown(squares: Int = 3): TableView = (0..squares * SQUARE + MARGIN - 4).let { Tsuro.view(this, Seat(2)).part(it, it) }

/** With [tile] laid there and the stones on their ways. */
private fun TsuroState.laying(tile: Tile) = checkNotNull(Tsuro.onward(with(Tsuro) { lay(0, tile) }))

private val following: Illustration get() {
    val tile = Tile(9)
    val before = meeting(tile)
    val after = checkNotNull(Tsuro.onward(before.laying(tile)))

    return Illustration(listOf(Scene(before.shown(), next = after.shown())), "White lays a tile on the square that its stone and Blue's both face. Each stone follows its own path across the new tile to the far end of that.")
}

private fun leaving(rules: Rules): Illustration {
    val corner = Tile(16)
    val byTheEdge = turn(corner, mapOf(white to Spot(square("a6"), 5)), mapOf(square("a5") to Tile(26)))

    // Turned so, it may usually not be laid, for what that would come to
    val off = byTheEdge.laying(corner.copy(quarters = 1))

    return listOf(
        Scene(byTheEdge.laying(corner).shown(2), "This way, the stone stays on the board."),
        Scene(off.shown(2), "Turned a quarter, the same tile takes it off.", isAllowed = if (rules[Tsuro.leaving]) null else false),
        Scene(meeting(Tile(1)).laying(Tile(1)).shown(), "These two stones run into each other, and both are out."),
    ).captioned()
}
