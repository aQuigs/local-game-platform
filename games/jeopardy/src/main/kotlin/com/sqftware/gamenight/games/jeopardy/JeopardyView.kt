package com.sqftware.gamenight.games.jeopardy

import com.sqftware.gamenight.games.jeopardy.Jeopardy.range
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.rowsFor
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.standing

private val SET = PrintedBoard.STUDIO.columns

/** How wide a category is, the widest that a podium gets, and how many stand abreast before they stand in two rows. */
private const val COLUMN = 14
private const val PODIUM = 28
private const val ABREAST = 6

/** The same to every seat, but for what it is asked. What is secret until it is shown is in none of it, not even for whoever wrote it. */
internal fun JeopardyState.view(seat: Seat): TableView = TableView(
    (if (phase == Phase.PICKING) board() else screen()) + seats(before.size).flatMap { if (before.size > ABREAST) smallPodium(it) else podium(it) },
    notice,
    listOf(if (isLast) Fact("Final Jeopardy") else Fact("Clues left", "${Jeopardy.clues.count() - gone.size}")) + seats(before.size).map { Fact(scores[it.index].dollars, seats = setOf(it)) },
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.PICKING -> "Pick a clue"
        Phase.WAGERING -> range(seat).let { "${if (seat in refused) "It has to be" else "Wager"} ${it.first.dollars} to ${it.last.dollars}" }
        Phase.BUZZING -> "Buzz in if you know it"
        Phase.ANSWERING -> "Type your answer"
        Phase.SHOWN if disputed.any { it.seat != seat } -> "Tap an answer if it was right"
        else -> ""
    },
    hasKeyboard = seat in asked,
    signs = Jeopardy.DIGITS,
)

private fun JeopardyState.board(): List<PileView> = boards[round].flatMapIndexed { column, category ->
    val left = column * COLUMN
    val deep = if (podiumRows > 2) 8 else 11
    val prices = category.clues.indices.map { row ->
        val clue = column * Category.DEEP + row
        val value = valueOf(clue).dollars

        (if (clue in gone) Panel(PanelMake.SCREEN) else Panel(PanelMake.PRICE, value)).at(bare(left, 14 + row * deep, COLUMN, deep), Jeopardy.price(clue), "${category.title} for $value")
    }

    prices + Panel(PanelMake.SCREEN, category.title).at(bare(left, 0, COLUMN, 14), PileId("category$column"))
}

/** One clue in place of the board, over a light that is on while anyone may buzz in. */
private fun JeopardyState.screen(): List<PileView> {
    val stake = if (isLast) null else if (isDailyDouble) wagers.values.singleOrNull() else valueOf(at)
    val shown = if (phase == Phase.WAGERING) Panel(PanelMake.PRICE, if (isLast) "FINAL JEOPARDY" else "DAILY DOUBLE") else Panel(PanelMake.SCREEN, clue.text)

    return listOfNotNull(
        Panel(PanelMake.SCREEN, category.title + stake?.let { " for ${it.dollars}" }.orEmpty()).at(bare(0, 0, SET, 8), PileId("heading")),
        shown.at(bare(0, 8, SET, 33), Jeopardy.screen, "Clue"),
        Panel(PanelMake.LIGHT).at(bare(0, 41, SET, 3), PileId("light"), "Light").takeIf { phase == Phase.BUZZING },
        // The keys cover the podiums
        Panel(PanelMake.CLOCK).at(bare(SET / 2 - 6, 42, 12, 12), PileId("clock"), "Clock").takeIf { asked.isNotEmpty() && Jeopardy.timer(this) != null },
        Panel(PanelMake.PRICE, clue.answers.first()).at(bare(0, 45, SET, 11), PileId("answer"), "The right answer").takeIf { phase >= Phase.SHOWN },
    )
}

/** What [seat] has and what it has answered, with a light between them that is on while it has time to. */
private fun JeopardyState.podium(seat: Seat): List<PileView> {
    val wide = minOf(PODIUM, SET / before.size)
    val left = (SET - wide * before.size) / 2 + wide * seat.index

    fun Pair<PileId, Panel>.over(row: Int, rows: Int, label: String = "", isFaded: Boolean = false) = second.at(bare(left, row, wide, rows), first, label, isFaded)

    return listOfNotNull(
        answer(seat)?.over(57, 13, "Answer", isFaded = isMoot(seat)),
        light(seat)?.over(71, 3, "Time"),
        money(seat).over(74, 9, "Money"),
        name(seat).over(83, 9),
    )
}

/** How many rows of podiums there are, where they are too many for one. */
private val JeopardyState.podiumRows get() = rowsFor(before.size)

/** One of several rows, whose screen has what [seat] answered in place of what it has. They are lower while the board is up, which leaves less room. */
private fun JeopardyState.smallPodium(seat: Seat): List<PileView> {
    val isCrowd = podiumRows > 2
    val tall = when {
        isCrowd -> 34 / podiumRows
        phase == Phase.PICKING -> 11
        else -> 17
    }
    val plate = if (isCrowd) 3 else 5
    val high = podiumRows * tall
    val podium = bare(0, PrintedBoard.STUDIO.rows - high, SET, high).standing(seat.index, before.size)

    fun Pair<PileId, Panel>.over(row: Int, rows: Int, label: String = "", isFaded: Boolean = false) = second.at(podium.copy(row = podium.row + row, rows = rows), first, label, isFaded)

    val screen = answer(seat)?.takeIf { phase != Phase.DONE }?.over(0, tall - plate, "Answer", isFaded = isMoot(seat)) ?: money(seat).over(0, tall - plate, "Money")

    return listOfNotNull(screen, light(seat)?.over(0, 2, "Time"), name(seat).over(tall - plate, plate))
}

private fun JeopardyState.replyOf(seat: Seat) = replies.find { it.seat == seat }

/** Whether what [seat] answered counts for nothing anymore. */
private fun JeopardyState.isMoot(seat: Seat) = replyOf(seat).let { it != null && it !in counted }

private fun JeopardyState.answer(seat: Seat): Pair<PileId, Panel>? {
    val panel = replyOf(seat)?.run { Panel(PanelMake.SCREEN, said.ifEmpty { "No answer" }, lead = (if (worth > 0) "+" else "") + worth.dollars) }
        ?: Panel(PanelMake.SCREEN, sealed[seat].orEmpty()).takeIf { seat == read }

    return panel?.let { Jeopardy.said(seat) to it }
}

private fun JeopardyState.light(seat: Seat) = (PileId("time${seat.index}") to Panel(PanelMake.LIGHT)).takeIf { seat in asked && Jeopardy.timer(this) != null }

private fun JeopardyState.money(seat: Seat) = PileId("score${seat.index}") to Panel(PanelMake.SCREEN, scores[seat.index].dollars)

private fun name(seat: Seat) = PileId("name${seat.index}") to Panel(PanelMake.PLAIN, seat.named)
