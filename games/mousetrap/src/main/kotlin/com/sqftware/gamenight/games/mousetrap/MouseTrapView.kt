package com.sqftware.gamenight.games.mousetrap

import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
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

/** The parts of the trap by their numbers, as the sheet of 1994 has them. */
private val PARTS = listOf(
    "base A", "gear stand", "red gear", "crank", "yellow gear", "stop sign", "lamp post", "boot", "stairs", "bucket", "metal marble", "base B",
    "rain gutter", "plumbing", "helping hand", "thing-a-ma-jig", "bathtub", "second metal marble", "diving board", "diver", "base C", "washtub", "cage post", "cage",
)

/** It as it is spoken of. A base goes by its letter. */
internal fun thePart(number: Int) = PARTS[number - 1].let { if (it.startsWith("base")) it else "the $it" }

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
    val (right, down) = ContraptionPlan.drawn.above.middle(number).map { (it * CELLS - PLACE / 2).roundToInt().coerceIn(0, SIDE - PLACE) }

    return bare(right, down, PLACE, PLACE)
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

    return PileView(MouseTrap.trap, "The trap", PileLayout.STACK, listOfNotNull(trap, going) + underCage.map(MICE::pawn), kind = PieceKind.CONTRAPTION)
}

private fun MouseTrapState.board(): List<PileView> {
    val isPlaced = phase is Phase.Placed
    val building = if (!isPlaced && phase !is Phase.Building) {
        emptyList()
    } else {
        val next = trap.built + 1
        val part = Token(TokenSheet.MOUSETRAPPARTS.picture(trap.built), PARTS[trap.built])

        listOf(
            PileView(MouseTrap.box, "Box", PileLayout.STACK, listOfNotNull(part.takeUnless { isPlaced }), boxPlace, kind = PieceKind.PART),
            PileView(MouseTrap.place, "Place for ${thePart(next)}", PileLayout.STACK, listOfNotNull(part.takeIf { isPlaced }), placeOf(next), kind = PieceKind.PART),
        )
    }
    val mice = MICE.piles(contenders.seats.map { foot(spaces[it.index]) }) { seat -> "space ${spaces[seat.index]}" }

    return listOf(
        PileView(MouseTrap.trap, "The trap, ${trap.built} parts of it", PileLayout.STACK, listOf(trap), wholeBoard, kind = PieceKind.CONTRAPTION),
        PileView(MouseTrap.die, "Die", PileLayout.STACK, listOf(Die(face)), diePlace, kind = PieceKind.DIE, rolls = listOf(rolls)),
        cheesePile(PileId("cheese"), pile).copy(place = cheesePlace),
    ) + building + contenders.stillIn.map { mice[it.index] }
}

private fun MouseTrapState.cheeses() = contenders.stillIn.map { cheesePile(PileId("cheese", it), cheese[it.index]) }

private fun cheesePile(id: PileId, pieces: Int) = PileView(id, "", PileLayout.STACK, listOfNotNull(cheese.takeIf { pieces > 0 }), kind = PieceKind.TOKEN, counts = listOf(pieces).filter { it > 0 })

private fun MouseTrapState.ask() = when (phase) {
    is Phase.Building -> "Place ${thePart(trap.built + 1)}"
    is Phase.Robbing -> "Take cheese from whom?"
    is Phase.Cranking -> when {
        phase.move != null -> "1 cheese a roll"
        underCage.isEmpty() -> "Move whose mouse?"
        trap.isSet -> "Turn the crank, slowly"
        else -> "Set each loose piece"
    }
    else -> ""
}
