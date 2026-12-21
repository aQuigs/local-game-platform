package com.sqftware.gamenight.games.horseracing

import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.bare

/** Where everything lies on [com.sqftware.gamenight.table.PrintedBoard.HORSE_RACING], as tools/horseracing.html draws it. */
internal object Board {
    val screen = PileId("screen")
    val screenCell = bare(4, 4, 232, 40)
    val rackCell = bare(16, 275, 208, 30)

    // The top of the first row, how tall each is, how wide a place to bet is on a row and under them, and where the odds of the bets under them are
    private const val TOP = 56
    private const val ROW = 17
    private const val WIDE = 46
    private const val EXOTICS = 228
    private const val EXOTIC = 40

    /** How wide the odds are, at the left of a place, as chips lie in its middle, and how tall. */
    private const val ODDS = 18
    private const val LINE = 11

    /** What is a seat's own, the numbers it is yet to pick, those it has and the odds of a bet on them, is in piles of its own. */
    fun number(horse: Int, seat: Seat) = PileId("number${horse + 1}", seat)
    fun pick(at: Int, seat: Seat) = PileId("pick${at + 1}", seat)
    fun odds(kind: Kind, seat: Seat) = PileId("${kind.label} odds", seat)

    fun name(horse: Int) = PileId("name${horse + 1}")
    fun spot(kind: Kind, horse: Int? = null) = PileId("${kind.label}${horse?.plus(1) ?: ""}")
    fun odds(kind: Kind, horse: Int) = PileId("${kind.label}${horse + 1} odds")

    fun numberCell(horse: Int) = bare(4, TOP + ROW * horse, 20, ROW)
    fun nameCell(horse: Int) = bare(24, TOP + ROW * horse, 74, ROW)
    fun spotCell(kind: Kind, horse: Int) = bare(98 + WIDE * kind.ordinal, TOP + ROW * horse, WIDE, ROW)
    fun oddsCell(kind: Kind, horse: Int) = spotCell(kind, horse).run { copy(row = row + (ROW - LINE) / 2, columns = ODDS, rows = LINE) }
    fun pickCell(at: Int) = bare(82 + 39 * at, 197, 36, 18)

    fun spotCell(kind: Kind) = bare(5 + WIDE * Kind.exotic.indexOf(kind), EXOTICS, WIDE, EXOTIC)
    fun oddsCell(kind: Kind) = spotCell(kind).run { copy(row = row + rows - LINE, rows = LINE) }

    val straight: Map<PileId, Bet> = straightBets.associateBy { spot(it.kind, it.horses.single()) }
}
