package com.sqftware.gamenight.games.goldenballs

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named

private val WIDE = PrintedBoard.STUDIO.columns
private val TALL = PrintedBoard.STUDIO.rows

/** The room for a name plate over the balls, and how much lower the front row stands than the back. */
private const val NAME = 9
private const val STEP = 3

/** The most that a ball is given of the set. */
private const val LARGEST = 18

/** The rows that the last two's balls lie in around the bin, by the first column of each. */
private val around = mapOf(28 to listOf(9, 26, 43, 60), 45 to listOf(5, 64), 62 to listOf(1, 17, 34, 51, 67))

private val closed = Panel(PanelMake.BALL)
private val empty = Panel(PanelMake.YELLOW_BALL)
private val split = Panel(PanelMake.YELLOW_BALL, "SPLIT")
private val steal = Panel(PanelMake.RED_BALL, "STEAL")

private fun openBall(ball: Int) = if (ball == KILLER) Panel(PanelMake.RED_BALL, "KILLER") else Panel(PanelMake.YELLOW_BALL, ball.dollars)

internal fun GoldenState.view(seat: Seat) = TableView(
    when (phase) {
        Phase.TABLE -> won(row = 10) + onTable()
        Phase.CHOOSING, Phase.OPENED, Phase.DONE -> won(row = 13) + left.flatMapIndexed { side, each -> choosing(each, side, seenBy = seat) }
        else -> left.flatMapIndexed { index, each -> held(each, index, seenBy = seat) }
    },
    if (phase == Phase.VOTING && seat in votes) Notice("Your vote is in. You can still change it.") else notice,
    facts() + secrets(seat),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.OPENING -> "Open your front row"
        Phase.VOTING -> "Who should go?"
        Phase.BINNING -> "You're out"
        Phase.TABLE -> if (isBinning) "Pick a ball to bin" else "Pick a ball to win"
        Phase.CHOOSING -> "Peek, and choose one"
        else -> ""
    },
)

/** The balls of [of] under their name, in a part of the set for each player left. */
private fun GoldenState.held(of: Seat, index: Int, seenBy: Seat): List<PileView> {
    val columns = if (left.size > 3) 2 else 1
    val (wide, tall) = WIDE / columns to TALL / ((left.size + columns - 1) / columns)
    val isAlone = columns > 1 && index == left.lastIndex && index % columns == 0
    val (column, row) = (if (isAlone) wide / 2 else index % columns * wide) to index / columns * tall

    val isDrawing = phase in Phase.DRAWING..Phase.DRAWN && of in tied
    val count = if (isDrawing) 1 else each
    // Two rows, where there is the height for it
    val isStacked = count == 4
    val size = if (isStacked) LARGEST else minOf(LARGEST, wide / count)

    fun place(at: Int): PilePlace.Cell {
        val isFront = at < front
        // Behind the gaps between those in front
        val slot = if (isDrawing) 0 else if (isStacked) at % 2 else if (isFront) at * 2 + 1 else (at - front) * 2
        val lower = if (!isFront || isDrawing) 0 else if (isStacked) size else STEP

        return bare(column + (wide - size * if (isStacked) 2 else count) / 2 + slot * size, row + NAME + lower, size, size)
    }

    val balls = if (isDrawing) {
        listOf((if (phase == Phase.DRAWING) closed else if (of == loser) openBall(KILLER) else empty).at(place(0), GoldenBalls.ball(of, 0), "Ball"))
    } else {
        hands.getValue(of).mapIndexed { at, ball ->
            val id = GoldenBalls.ball(of, at)
            val isOpen = phase in Phase.BARED..Phase.BINNING || id in opened
            val isPeekedAt = !isOpen && at >= front && (of == seenBy || seenBy in out)

            (if (isOpen) openBall(ball) else closed).at(place(at), id, if (at < front) "Front ball" else "Back ball").copy(secret = if (isPeekedAt) listOf(openBall(ball)) else emptyList())
        }
    }

    return balls + plate(of, column + wide / 2, row)
}

/** The name of [of], around the [middle] of their balls. */
private fun plate(of: Seat, middle: Int, row: Int) = Panel(PanelMake.PLATE, of.named).at(bare(middle - 18, row + 1, 36, NAME - 2), GoldenBalls.plate(of))

/** What has been won, over the balls that it comes from. */
private fun GoldenState.won(row: Int): List<PileView> {
    val stand = (0 until 5).map { index -> PileView(GoldenBalls.stand(index), "Won", PileLayout.STACK, listOfNotNull(won.getOrNull(index)?.let(::openBall)), bare(2 + index * 16, row, 16, 16), kind = PieceKind.PANEL) }

    return stand + Panel(PanelMake.SUM, total.dollars, lead = "Total").at(bare(0, 0, WIDE, row - 1), PileId("total"))
}

/** The balls yet to be taken, the last that was binned, and what everyone knows is still to come, having seen it go into the machine. */
private fun GoldenState.onTable(): List<PileView> {
    val places = around.flatMap { (row, columns) -> columns.map { bare(it, row, 16, 16) } }
    val balls = (table.indices - taken.toSet()).map { closed.at(places[it], GoldenBalls.onTable(it), "Ball ${it + 1}") }
    val binned = taken.filterIndexed { turn, _ -> turn % 2 == 0 }.lastOrNull()?.let { openBall(table[it]).at(bare(35, 44, 14, 14), PileId("binned"), "Binned") }
    val inPlay = remaining.filter { it != KILLER }.sortedDescending().joinToString("  ") { it.dollars }.ifEmpty { "No money" }

    return balls + listOfNotNull(
        binned,
        Panel(PanelMake.DISH).at(bare(28, 57, 28, 5), GoldenBalls.dish, "Bin"),
        Panel(PanelMake.PLAIN, inPlay, lead = "Still on the table").at(bare(0, 80, WIDE, 12), PileId("play")),
    )
}

/** The two balls of [of], and then the one that they chose, larger. */
private fun GoldenState.choosing(of: Seat, side: Int, seenBy: Seat): List<PileView> {
    val column = side * WIDE / 2
    val isOver = phase != Phase.CHOOSING

    val balls = (0..1).filter { !isOver || steals[of] == (it == stealsAt(of)) }.map { index ->
        val inside = if (index == stealsAt(of)) steal else split
        val id = GoldenBalls.choice(of, index)

        if (isOver) inside.at(bare(column + 4, 47, 34, 34), id, "Ball") else closed.at(bare(column + 1 + index * 20, 47, 20, 20), id, "Ball").copy(secret = if (of == seenBy) listOf(inside) else emptyList())
    }

    return balls + plate(of, column + WIDE / 4, row = 37)
}

private fun GoldenState.facts(): List<Fact> {
    val table = when {
        phase >= Phase.CHOOSING -> Fact("Playing for", total.dollars)
        phase == Phase.TABLE -> Fact("Killers left", "${remaining.count { it == KILLER }}")
        else -> Fact("Round", "${out.size + 1} of ${players - 2}")
    }
    val seats = left.map { seat ->
        val count = heard.count { it == seat }

        Fact(
            when {
                phase == Phase.VOTING && seat in votes -> "Voted"
                phase == Phase.CHOOSING && seat in steals -> "Chosen"
                count > 0 -> "$count vote${if (count == 1) "" else "s"}"
                else -> "In"
            },
            seats = setOf(seat),
        )
    }

    return seats + out.map { Fact("Out", seats = setOf(it)) } + table
}

/** What [seat] has chosen itself. */
private fun GoldenState.secrets(seat: Seat) = listOfNotNull(
    votes[seat]?.takeIf { phase == Phase.VOTING }?.let { Fact("Your vote", seats = setOf(it), isSecret = true) },
    steals[seat]?.takeIf { phase == Phase.CHOOSING }?.let { Fact(if (it) "You steal" else "You split", isSecret = true) },
)
