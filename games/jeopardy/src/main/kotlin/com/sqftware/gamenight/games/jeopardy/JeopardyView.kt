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
import com.sqftware.gamenight.table.seats

private val SET = PrintedBoard.STUDIO.columns

/** How wide a category is, and the widest that a podium gets. */
private const val COLUMN = 14
private const val PODIUM = 28

/** The same to every seat, but for what it is asked. What is secret until it is shown is in none of it, not even for whoever wrote it. */
internal fun JeopardyState.view(seat: Seat): TableView = TableView(
    (if (phase == Phase.PICKING) board() else screen()) + seats(before.size).flatMap(::podium),
    notice,
    listOf(if (isLast) Fact("Final Jeopardy") else Fact("Clues left", "${Jeopardy.clues.count() - gone.size}")),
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
    val prices = category.clues.indices.map { row ->
        val clue = column * Category.DEEP + row
        val value = valueOf(clue).dollars

        (if (clue in gone) Panel(PanelMake.SCREEN) else Panel(PanelMake.PRICE, value)).at(bare(left, 14 + row * 11, COLUMN, 11), Jeopardy.price(clue), "${category.title} for $value")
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
    val reply = replies.find { it.seat == seat }

    fun Panel.over(row: Int, rows: Int, id: PileId, label: String = "", isFaded: Boolean = false) = at(bare(left, row, wide, rows), id, label, isFaded)

    return listOfNotNull(
        Panel(PanelMake.SCREEN, sealed[seat].orEmpty()).over(57, 13, Jeopardy.said(seat), "Answer").takeIf { seat == read && reply == null },
        reply?.run { Panel(PanelMake.SCREEN, said.ifEmpty { "No answer" }, lead = (if (worth > 0) "+" else "") + worth.dollars).over(57, 13, Jeopardy.said(seat), "Answer", isFaded = this !in counted) },
        Panel(PanelMake.LIGHT).over(71, 3, PileId("time${seat.index}"), "Time").takeIf { seat in asked && Jeopardy.timer(this) != null },
        Panel(PanelMake.SCREEN, scores[seat.index].dollars).over(74, 9, PileId("score${seat.index}"), "Money"),
        Panel(PanelMake.PLAIN, seat.named).over(83, 9, PileId("name${seat.index}")),
    )
}
