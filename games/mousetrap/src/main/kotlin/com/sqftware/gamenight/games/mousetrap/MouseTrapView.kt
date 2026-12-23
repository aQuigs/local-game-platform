package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.math.roundToInt

/** How many cells of the board there are to a centimeter, and to a side of it. Under that is bare table. */
private const val CELLS = 2.2
internal const val SIDE = 110

private val MICE = Pawns(PrintedBoard.MOUSETRAP, TokenSheet.MOUSETRAPMICE, size = 11, spots = listOf(-4 to -2, 4 to -2, -4 to 4, 4 to 4), called = "mouse")

private val cheese = Token(TokenSheet.MOUSETRAPMICE.picture(4), "Cheese")

/** The parts of the trap by their numbers, as the sheet of 1994 has them, and where each goes: so many centimeters from the left and from the far edge of the board. */
private val PARTS = listOf(
    "base A" to (28.0 to 37.3), "gear stand" to (36.6 to 41.0), "red gear" to (36.6 to 40.4), "crank" to (36.6 to 43.0), "yellow gear" to (35.0 to 36.3),
    "stop sign" to (22.0 to 40.0), "lamp post" to (17.0 to 37.8), "boot" to (10.6 to 39.3), "stairs" to (11.5 to 26.0), "bucket" to (10.6 to 34.5),
    "metal marble" to (10.6 to 34.5), "base B" to (37.0 to 15.0), "rain gutter" to (24.0 to 22.0), "plumbing" to (40.0 to 20.0), "helping hand" to (36.3 to 28.5),
    "thing-a-ma-jig" to (37.6 to 23.0), "bathtub" to (40.0 to 15.7), "second metal marble" to (36.8 to 26.0), "diving board" to (36.0 to 12.0), "diver" to (31.0 to 11.3),
    "base C" to (20.0 to 10.6), "washtub" to (22.6 to 10.7), "cage post" to (10.6 to 10.2), "cage" to (10.6 to 10.2),
)

private fun partName(number: Int) = PARTS[number - 1].first

/** It as it is spoken of. A base goes by its letter. */
internal fun thePart(number: Int) = partName(number).let { if (it.startsWith("base")) it else "the $it" }

/** The middle of each space, in tenths of a cell from the left and from the far edge, traced from the board. */
private val MIDDLES = listOf(
    97 to 457, 100 to 548, 100 to 600, 92 to 670, 95 to 740, 100 to 822, 90 to 910, 85 to 985, 145 to 1015, 207 to 1010,
    280 to 990, 345 to 980, 400 to 990, 478 to 992, 567 to 970, 640 to 955, 700 to 985, 765 to 1005, 825 to 1000, 893 to 1005,
    965 to 1015, 1025 to 970, 1010 to 910, 1005 to 850, 1015 to 770, 1015 to 705, 1025 to 635, 985 to 550, 1013 to 470, 1005 to 402,
    990 to 335, 1013 to 270, 1023 to 200, 1018 to 125, 985 to 60, 910 to 68, 848 to 85, 788 to 98, 712 to 90, 622 to 75,
    530 to 80, 465 to 90, 370 to 80, 285 to 80, 203 to 80, 120 to 148, 88 to 252, 155 to 333, 245 to 355, 218 to 219,
)

internal fun foot(space: Int): Foot = MIDDLES[space].let { (right, down) -> right / 10.0 to down / 10.0 + 5 }

/** On the table under the board: the die, the next part out of the box, and the pile of cheese. */
private val diePlace = bare(4, 115, 16, 16)
private val boxPlace = bare(40, 112, 24, 24)
private val cheesePlace = bare(88, 114, 18, 18)

private val wholeBoard = bare(0, 0, SIDE, SIDE)

/** Where the part of that number goes. */
private fun placeOf(number: Int): PilePlace.Cell {
    val (right, down) = PARTS[number - 1].second
    fun from(middle: Double) = (middle * CELLS - PLACE / 2).roundToInt().coerceIn(0, SIDE - PLACE)

    return bare(from(right), from(down), PLACE, PLACE)
}

private const val PLACE = 20

/** The board from above, or while the trap has all the attention, the trap alone. */
internal fun MouseTrapState.view(viewer: Seat): TableView {
    val isTrapAlone = when (phase) {
        is Phase.Launched, is Phase.Caught -> true
        is Phase.Cranking -> phase.move == null && underCage.isNotEmpty()
        else -> false
    }

    return TableView(
        if (isTrapAlone) listOf(trapAlone()) + cheeses() else board() + cheeses(),
        said,
        listOf(Fact("Trap", "${trap.built} of ${Contraption.PARTS} parts")) + MICE.facts(contenders.seats) + (contenders.seats - contenders.stillIn).map { Fact("Caught", seats = setOf(it)) },
        holdsTaps = false,
        board = if (isTrapAlone) null else PrintedBoard.MOUSETRAP,
        ask = if (viewer == turn) ask() else "",
    )
}

/** The trap with how it goes off, if it does or has, and the mice under its cage. */
private fun MouseTrapState.trapAlone(): PileView {
    val going = when (phase) {
        is Phase.Launched -> phase.reaction
        is Phase.Caught -> phase.reaction
        else -> null
    }

    return PileView(MouseTrap.trap, "The trap", PileLayout.STACK, listOfNotNull(trap.copy(turns = phase is Phase.Cranking), going) + underCage.map(MICE::pawn), kind = PieceKind.CONTRAPTION)
}

private fun MouseTrapState.board(): List<PileView> {
    val next = trap.built + 1
    val part = Token(TokenSheet.MOUSETRAPPARTS.picture(trap.built), if (trap.isBuilt) "" else partName(next))
    val isPlaced = phase is Phase.Placed
    val building = if (!isPlaced && phase !is Phase.Building) {
        emptyList()
    } else {
        listOf(
            PileView(MouseTrap.box, "Box", PileLayout.STACK, listOfNotNull(part.takeUnless { isPlaced }), boxPlace, kind = PieceKind.TOKEN),
            PileView(MouseTrap.place, "Place $next", PileLayout.STACK, listOfNotNull(part.takeIf { isPlaced }), placeOf(next), kind = PieceKind.TOKEN),
        )
    }
    val mice = MICE.piles(contenders.seats.map { foot(spaces[it.index]) }) { seat -> "space ${spaces[seat.index]}" }

    return listOf(
        PileView(MouseTrap.trap, "The trap, ${trap.built} parts of it", PileLayout.STACK, listOf(trap), wholeBoard, kind = PieceKind.CONTRAPTION),
        PileView(MouseTrap.die, "Die", PileLayout.STACK, listOf(Die(face)), diePlace, kind = PieceKind.DIE, rolls = listOf(rolls)),
        cheesePile(PileId("cheese"), pile).copy(place = cheesePlace),
    ) + building + contenders.stillIn.sortedBy { it.index }.map { mice[it.index] }
}

private fun MouseTrapState.cheeses() = contenders.stillIn.sortedBy { it.index }.map { cheesePile(PileId("cheese", it), cheese[it.index]) }

private fun cheesePile(id: PileId, pieces: Int) = PileView(id, "Cheese", PileLayout.STACK, listOfNotNull(cheese.takeIf { pieces > 0 }), kind = PieceKind.TOKEN, counts = listOf(pieces).filter { it > 0 })

private fun MouseTrapState.ask() = when (phase) {
    is Phase.Building -> "Place ${thePart(trap.built + 1)}"
    is Phase.Robbing -> "Take cheese from whom?"
    is Phase.Cranking -> when {
        phase.move != null -> "1 cheese a roll"
        underCage.isEmpty() -> if (cheese[turn.index] > 0) "Move whose mouse?" else ""
        trap.isSet -> "Turn the crank, slowly"
        else -> "Set each loose piece"
    }
    else -> ""
}
