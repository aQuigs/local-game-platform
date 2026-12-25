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
import com.sqftware.gamenight.table.Standing
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.closeTo
import kotlin.math.min
import kotlin.math.roundToInt

/** How many cells of the board there are to a side of it. */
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

private val wholeBoard = bare(0, 0, SIDE, SIDE)

/** The board from above, or while the trap has all the attention, the trap alone. */
internal fun MouseTrapState.view(viewer: Seat): TableView {
    val isTrapAlone = when (phase) {
        is Phase.Building, is Phase.Placed, is Phase.Launched, is Phase.Caught -> true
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
        closely = if (isTrapAlone) null else closely(),
    )
}

/** What the mouse that is to move may come to, which stays the same as it goes there, or the mice to pick one from. What is printed all over the board is too small to read on a phone. */
private fun MouseTrapState.closely(): PilePlace.Cell? {
    val spaces = when (phase) {
        Phase.Roll -> reach(spaces[turn.index])
        is Phase.Rolling -> reach(spaces[phase.mouse.index])
        is Phase.Walking -> reach(phase.from)
        is Phase.Sent -> listOf(phase.from, phase.to)
        is Phase.Robbing -> (phase.rivals + turn).map { spaces[it.index] }
        is Phase.Cranking -> (movable + turn).map { spaces[it.index] }
        else -> return null
    }

    return PrintedBoard.MOUSETRAP.closeTo(spaces.map { MIDDLES[it] }.map { (right, down) -> bare(right / 10 - 10, down / 10 - 9, 20, 19) }).takeIf { contenders.outcome == null && it.columns < SIDE }
}

/** Where up to three mice stand under the cage, clear of the post and of each other. */
private val UNDER = listOf(Standing(1020, 860, 90), Standing(860, 1140, 22), Standing(1100, 1140, 202))

/** Where those that share a space stand in one row beside the trap, for want of room for two. */
private val ABREAST = (8..20) + (34..44) + 48

/** How far off the middle of its space a mouse stands beside the trap, in hundredths of a centimeter, to be clear of the parts there, the crank as it turns and the cage as it comes down. */
private val ASIDE = mapOf(
    10 to (-30 to 45), 11 to (30 to 60), 16 to (0 to 90), 17 to (0 to 90), 18 to (-30 to 90), 19 to (45 to 45), 34 to (-30 to 0),
    41 to (0 to -30), 43 to (0 to -30), 44 to (0 to -30), 45 to (-120 to 0), 47 to (-180 to 60), 48 to (-180 to 60),
)

/** Where so many mice on a [space] stand beside the trap, clear of all of that and of each other, as those on the board from above need not be. */
private fun standing(space: Int, mice: Int): List<Standing> {
    if (space == WHEEL) return UNDER

    fun Int.scaled() = this * BOARD_WIDE * 10 / SIDE
    val (right, near) = MIDDLES[space]
    val (more, nearer) = ASIDE[space] ?: (0 to 0)
    val across = if (space in ABREAST) mice else min(mice, 2)
    val last = (mice - 1) / across

    return List(mice) { Standing((right.scaled() + more + (it % across - (across - 1) / 2.0) * 240).roundToInt(), (near.scaled() + nearer + (it / across - last / 2.0) * 420).roundToInt()) }
}

/** The trap with how it goes off, if it does or has, and the mice under its cage and around it. */
private fun MouseTrapState.trapAlone(): PileView {
    val going = when (phase) {
        is Phase.Launched -> phase.reaction
        is Phase.Caught -> phase.reaction
        else -> null
    }

    val beside = contenders.stillIn.groupBy { spaces[it.index] }.flatMap { (space, mice) -> mice.map { it.index }.zip(standing(space, mice.size)) }

    return PileView(MouseTrap.trap, "The trap", PileLayout.STACK, listOfNotNull(trap.copy(beside = beside.toMap()), going), kind = PieceKind.CONTRAPTION)
}

private fun MouseTrapState.board(): List<PileView> {
    val mice = MICE.piles(contenders.seats.map { foot(spaces[it.index]) }) { seat -> "space ${spaces[seat.index]}" }

    return listOf(
        PileView(MouseTrap.trap, "The trap, ${trap.built} parts of it", PileLayout.STACK, listOf(trap), wholeBoard, kind = PieceKind.CONTRAPTION),
        PileView(MouseTrap.die, "Die", PileLayout.ROW, listOf(Die(face)), PilePlace.InMiddle, kind = PieceKind.DIE, rolls = listOf(rolls)),
        cheesePile(PileId("cheese"), pile).copy(place = PilePlace.InMiddle),
    ) + contenders.stillIn.map { mice[it.index] }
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
