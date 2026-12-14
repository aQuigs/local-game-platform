package com.sqftware.gamenight.games.craps

import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.bare

/**
 * A place on the felt, where a chip goes on the first of its [bets] that can be added to. What is on any of them lies there, unless it
 * [shows] elsewhere: a line goes around the corner of the table, and its odds lie beside it.
 */
internal class Spot(val label: String, val cell: PilePlace.Cell, vararg val bets: Bet, val shows: List<Bet> = bets.asList(), name: String = label) {
    val pile = PileId(name)
}

/** Where everything lies on [com.sqftware.gamenight.table.PrintedBoard.CRAPS]. */
internal object Felt {
    private fun box(point: Int, row: Int, rows: Int) = bare(22 + 16 * POINTS.indexOf(point), row, 16, rows)

    val dice = PileId("dice")
    val puck = PileId("puck")

    val diceCell = bare(80, 108, 38, 30)
    val rackCell = bare(8, 140, 104, 15)

    private const val PUCK = 9

    /** Over the box of the [point], or while there is none on the don't come bar. */
    fun puckCell(point: Int?) = if (point == null) bare(11, 20, 10, 10) else box(point, row = 2, rows = 9).run { copy(column = column + columns - PUCK, columns = PUCK) }

    /** Where [spot] is, which the puck leaves less room for where it lies beside it. */
    fun cellOf(spot: Spot, point: Int?) = if (Bet.ComeOn(point ?: 0, isDont = true) in spot.bets) spot.cell.run { copy(columns = columns - PUCK) } else spot.cell

    private fun line(isDont: Boolean, place: PilePlace.Cell, around: PilePlace.Cell, odds: PilePlace.Cell): List<Spot> {
        val name = if (isDont) "Don't pass" else "Pass line"
        val flat = Bet.Line(isDont)
        val added = Bet.Odds(isDont)

        return listOf(
            Spot(name, place, flat, added, shows = listOf(flat)),
            Spot(name, around, flat, added, shows = emptyList(), name = "$name, around the corner"),
            Spot("$name odds", odds, added),
        )
    }

    /** Over a number itself, which is also a place to bet on it while no come bet lies there. */
    private fun come(point: Int): Spot {
        val come = arrayOf<Bet>(Bet.Odds(isDont = false, point), Bet.ComeOn(point, isDont = false))

        return Spot("Come, $point", box(point, row = 11, rows = 9), *come, Bet.Place(point), shows = come.toList())
    }

    val spots: List<Spot> =
        line(isDont = false, bare(10, 72, 108, 10), around = bare(2, 2, 8, 70), odds = bare(2, 83, 116, 8)) +
            line(isDont = true, bare(17, 62, 78, 10), around = bare(10, 31, 7, 31), odds = bare(95, 62, 23, 10)) +
            listOf(
                Spot("Come", bare(17, 31, 101, 16), Bet.Come(isDont = false)),
                Spot("Don't come", bare(10, 2, 12, 17), Bet.Come(isDont = true)),
                Spot("Field", bare(20, 47, 98, 15), Bet.field),
            ) +
            POINTS.flatMap { point ->
                listOf(
                    Spot("Don't come, $point", box(point, row = 2, rows = 9), Bet.Odds(isDont = true, point), Bet.ComeOn(point, isDont = true)),
                    come(point),
                    Spot("Place $point", box(point, row = 20, rows = 11), Bet.Place(point)),
                )
            } +
            listOf(
                Spot("Hard 6", bare(2, 93, 38, 10), Bet.Hard(6)),
                Spot("Hard 10", bare(40, 93, 38, 10), Bet.Hard(10)),
                Spot("Hard 8", bare(2, 103, 38, 10), Bet.Hard(8)),
                Spot("Hard 4", bare(40, 103, 38, 10), Bet.Hard(4)),
                Spot("Ace-deuce", bare(2, 113, 25, 9), Bet.only(3)),
                Spot("Snake eyes", bare(27, 113, 26, 9), Bet.only(2)),
                Spot("Boxcars", bare(53, 113, 25, 9), Bet.only(12)),
                Spot("Eleven", bare(2, 122, 76, 8), Bet.only(11)),
                Spot("Any seven", bare(2, 130, 76, 8), Bet.anySeven),
                Spot("Any craps", bare(80, 93, 38, 13), Bet.anyCraps),
            )
}
