package com.sqftware.gamenight.games.peggame

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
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

// In cells of the board, as tools/peggame.html draws them: a tee as it stands, with its foot so far down, and as it lies
private const val WIDE = 20
private const val TALL = 50
private const val FOOT = 47
private const val LONG = 54
private const val THICK = 20

/** The colors, from the top of a full board down: two tees of the first, and of each one more than of the one before. */
private val COLORS = listOf("Blue", "White", "Yellow", "Orange")

/** A tee as it stands, is held and lies. A [name] of its own has every screen know which of a color went where. */
private class Tee(number: Int, private val color: Int, name: String) {
    // By turns on either side of the far corner of the board, head to foot, and short enough to lie clear of any that stands
    private val down = number / 2
    private val side = number % 2

    val standing = Token(picture(row = 0), name, held = picture(row = 1))
    val lying = Token(picture(row = 2 + (side + down) % 2), name)
    val beside = bare(if (side == 0) 1 else PrintedBoard.PEGGAME.columns - LONG - 1, 2 + down * 25 / 2, LONG, THICK)

    private fun picture(row: Int) = TokenSheet.GOLFTEES.picture(COLORS.size * row + color)
}

private val tees = COLORS.flatMapIndexed { color, name -> List(color + 2) { color to "$name tee ${it + 1}" } }.mapIndexed { number, (color, name) -> Tee(number, color, name) }

/** Where a tee stands in it. */
internal fun Hole.cell(): PilePlace.Cell = PrintedBoard.PEGGAME.cellAt(name, WIDE, TALL, up = FOOT).copy(shade = Shade.OUTLINED)

internal fun Pegs.piles(seat: Seat): List<PileView> {
    fun pile(id: PileId, label: String, tee: Token?, place: PilePlace) = PileView(id, label, PileLayout.STACK, listOfNotNull(tee), place, kind = PieceKind.MODEL)

    return HOLES.zip(holes) { hole, tee -> pile(PileId(hole.name, seat), hole.title, tee?.let { tees[it].standing }, hole.cell()) } +
        (tees.indices - holes.filterNotNull().toSet()).map { pile(PileId("off$it", seat), "Off the board", tees[it].lying, tees[it].beside) }
}

internal fun PegGameState.shownTo(seat: Seat): TableView {
    val (own, watched) = hands[seat.index]
    val shown = watched ?: seat

    return TableView(
        hands[shown.index].pegs.piles(shown),
        PegGame.outcome(this)?.takeIf { hands.size > 1 }?.lastWord() ?: watched?.let { Notice("This is ${it.named}'s board") } ?: own.notice,
        hands.flatMapIndexed { index, (pegs) -> pegs.facts(setOf(Seat(index))) },
        board = PrintedBoard.PEGGAME,
        ask = if (own.isSet) "" else "Tap the hole to leave empty",
    )
}

/** What the board itself calls whoever leaves so many. */
private val Pegs.verdict get() = listOf("genius", "purty smart", "just plain dumb").getOrElse(left - 1) { "just plain “eg-no-ra-moose”" }

private val Pegs.notice: Notice? get() = if (!isOver) null else Notice("You leave $left: you're $verdict", sound = if (left == 1) Sound.CHEER else if (left > 3) Sound.JEER else null)

private fun Pegs.facts(own: Set<Seat>): List<Fact> = listOfNotNull(Fact("Tees", "$left", own).takeIf { isSet }, Fact(verdict, seats = own).takeIf { isOver })
