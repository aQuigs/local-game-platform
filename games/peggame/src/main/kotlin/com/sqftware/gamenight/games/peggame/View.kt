package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Point
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.cellAt
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.outlines

// In cells of the board, as tools/peggame.html draws them: a tee as it stands, with its foot so far down, and as it lies
private const val WIDE = 20
private const val TALL = 50
private const val FOOT = 47
private const val LONG = 54
private const val THICK = 20

/** The ring around a hole to choose, which reaches as far as the next one's. */
private const val RING_WIDE = 32
private const val RING_TALL = 24

/** The colors, from the top of a full board down, each with one tee more than the one before. */
private val COLORS = listOf("Blue", "White", "Yellow", "Orange")

/** Each tee by its number, as it stands, is held and lies. A name of its own has every screen know which of a color went where. */
private class Tee(number: Int) {
    private val color = COLORS.indices.first { number < (it + 1) * (it + 4) / 2 }
    private val name = "${COLORS[color]} tee ${number - color * (color + 3) / 2 + 1}"

    // By turns on either side of the far corner of the board, head to foot, and short enough to lie clear of any that stands
    private val down = number / 2
    private val side = number % 2
    private val isBack = (side + down) % 2 == 1

    val standing = Token(picture(row = 0), name, held = picture(row = 1))
    val lying = Token(picture(row = if (isBack) 3 else 2), name)
    val beside = bare(if (side == 0) 1 else PrintedBoard.PEGGAME.columns - LONG - 1, 2 + down * 25 / 2, LONG, THICK)

    private fun picture(row: Int) = TokenSheet.GOLFTEES.picture(COLORS.size * row + color)
}

private val tees = List(TEES, ::Tee)

/** What lights a hole that can be left empty. */
internal fun ring(name: String) = Token(TokenSheet.GOLFTEES.picture(COLORS.size * 4), name)

internal val Hole.title: String get() = "Row ${row + 1}, hole ${place + 1}"

private fun cell(hole: PileId, columns: Int, rows: Int, up: Int): PilePlace.Cell {
    val corners = PrintedBoard.PEGGAME.outlines.getValue(hole.name).corners

    return PrintedBoard.PEGGAME.cellAt(Point(corners.map { it.x }.average().toInt(), corners.map { it.y }.average().toInt()), columns, rows, up)
}

/** Close around it, as large as its ring. */
internal fun around(hole: PileId) = cell(hole, RING_WIDE, RING_TALL, up = RING_TALL / 2)

/** The row of cells that the tees of a row, from 1, reach up to. */
internal fun from(row: Int): Int = cell(PegGame.hole(Seat(0), HOLES.indexOf(Hole(row - 1, 0))), WIDE, TALL, up = FOOT).row

internal fun Pegs.piles(seat: Seat): List<PileView> {
    fun pile(id: PileId, label: String, tee: Token?, place: PilePlace) = PileView(id, label, PileLayout.STACK, listOfNotNull(tee), place, kind = PieceKind.MODEL)

    val board = holes.mapIndexed { index, tee ->
        val id = PegGame.hole(seat, index)
        // Until its player has chosen a hole, each is touched by itself, whatever would stand before it
        val place = if (isSet) cell(id, WIDE, TALL, up = FOOT).copy(shade = Shade.OUTLINED) else around(id)

        pile(id, HOLES[index].title, tee?.let { tees[it].standing }, place)
    }

    return board + (tees.indices - holes.filterNotNull().toSet()).map { pile(PileId("off$it", seat), "", tees[it].lying, tees[it].beside) }
}

internal fun PegGameState.shownTo(seat: Seat): TableView {
    val (own, watched) = hands[seat.index]
    val shown = watched ?: seat

    return TableView(
        hands[shown.index].pegs.piles(shown),
        watched?.let { Notice("This is ${it.named}'s board") } ?: PegGame.outcome(this)?.takeIf { hands.size > 1 }?.lastWord() ?: own.notice,
        hands.flatMapIndexed { index, (pegs) -> pegs.facts(setOf(Seat(index))) },
        board = PrintedBoard.PEGGAME,
        ask = if (own.isSet) "" else "Tap the hole to leave empty",
    )
}

/** What the board itself calls whoever leaves so many. */
private val Pegs.verdict get() = listOf("genius", "purty smart", "just plain dumb").getOrElse(left - 1) { "just plain “eg-no-ra-moose”" }

private val Pegs.notice: Notice? get() = if (!isOver) null else Notice("You leave $left: you're $verdict", sound = if (left == 1) Sound.CHEER else if (left > 3) Sound.JEER else null)

private fun Pegs.facts(own: Set<Seat>): List<Fact> = listOfNotNull(Fact("Tees", "$left", own).takeIf { isSet }, Fact(verdict, seats = own).takeIf { isOver })
