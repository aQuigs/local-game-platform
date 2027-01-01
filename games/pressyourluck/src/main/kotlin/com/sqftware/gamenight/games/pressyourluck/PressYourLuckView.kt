package com.sqftware.gamenight.games.pressyourluck

import com.sqftware.gamenight.games.pressyourluck.PressYourLuck.spins
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.LitSum
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PanelMake
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.at
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.rowsFor
import com.sqftware.gamenight.table.standing

/** How wide the set is, the widest that a desk gets, and how many stand abreast before they stand in more rows. */
private val SET = PrintedBoard.STUDIO.columns
private const val DESK = 28
private const val ABREAST = 6

/** How many rows the board has, over the desks. */
internal const val BOARD = 64

/** What is beside each answer takes the rest of the set. */
private const val ANSWER = 62

/** How many rows a desk has for a name, for money, for spins and for Whammies: where it is one of two rows, as many as leave room for the other. */
private val LARGE = listOf(5, 8, 9, 6)
private val SMALL = listOf(4, 4, 3, 3)

/** Whether there are too many for all of that to be read. */
private val LuckState.isCrowd get() = rowsFor(seats.size) > 2

/** The same to every seat, but for what it is asked and what it picked, until everyone has. */
internal fun LuckState.view(seat: Seat): TableView = TableView(
    (if (phase < Phase.READY) quiz(seat) else bigBoard(seat)) + seats.flatMap(if (isCrowd) ::tinyDesk else ::desk),
    notice,
    listOfNotNull(Fact("Round", "${round + 1} of ${Slide.boards.size}"), Fact("Question", "${at % perRound + 1} of $perRound").takeIf { phase < Phase.READY }) + seats.flatMap(::told),
    board = PrintedBoard.STUDIO,
    ask = when (phase) {
        Phase.BUZZING -> "Buzz in if you know it"
        Phase.ANSWERING -> "Type your answer"
        Phase.PICKING -> "Pick the right answer"
        Phase.TOLD -> if (isDisputed) "Was “$said” right?" else ""
        Phase.READY -> if (this[seat].passed > 0) "You have to spin" else "Spin or pass?"
        Phase.PASSING -> "Pick a player"
        Phase.RUNNING -> "Stop the board!"
        Phase.LANDED -> if (ways.isEmpty()) "" else "Pick a square"
        Phase.DONE -> ""
    },
    hasKeyboard = phase == Phase.ANSWERING && seat == buzzer,
    ticks = SlideBoard.JUMP.takeIf { phase == Phase.RUNNING },
    signs = PressYourLuck.SIGNS,
)

/** The question over its answers, which are there once someone has buzzed in and said theirs. */
private fun LuckState.quiz(seat: Seat): List<PileView> {
    val name = Token(TokenSheet.PRESSYOURLUCK.picture(0), "Press Your Luck")

    return listOfNotNull(
        PileView(PileId("name"), "", PileLayout.STACK, listOf(name), bare((SET - 27) / 2, 0, 27, 19), kind = PieceKind.MODEL),
        Panel(PanelMake.DARK_SCREEN, question.asked).at(bare(0, 20, SET, 15), PressYourLuck.asked, "Question"),
        Panel(PanelMake.LIGHT).at(bare(0, 35, SET, 2), PileId("light"), "Time").takeIf { PressYourLuck.showsTimer(this) },
    ) + answers.indices.flatMap { index -> answer(index, seat) }
}

/** One of the answers, and beside it who said it first, or once all are in, everyone who did. Until then only [seat] itself is shown which it picked. */
private fun LuckState.answer(index: Int, seat: Seat): List<PileView> {
    val top = 37 + index * 9
    val isRight = phase == Phase.TOLD && isRight(index)
    val isOwn = phase == Phase.PICKING && picks[seat] == index
    val whose = listOfNotNull(buzzer?.takeIf { answers[index] == said }) + if (phase == Phase.TOLD) picks.filterValues { it == index }.keys else emptyList()

    fun Panel.beside(id: PileId) = at(bare(ANSWER, top, SET - ANSWER, 8), id)

    return listOfNotNull(
        Panel(if (isRight) PanelMake.GREEN_SCREEN else PanelMake.DARK_SCREEN, answers[index]).at(bare(0, top, ANSWER, 8), PressYourLuck.answer(index), "Answer", isFaded = phase == Phase.TOLD && !isRight),
        Panel(PanelMake.PLAIN, if (isOwn) "Your pick" else whose.named, lead = if (isOwn) whose.named else "").beside(PileId("said$index")).takeIf { isOwn || whose.isNotEmpty() },
    )
}

/** The board, whose middle has the name of the show with room for words over and under "Your", but goes dark for what the light got someone, or took. */
private fun LuckState.bigBoard(seat: Seat): List<PileView> {
    val who = turn?.let(::listOf) ?: PressYourLuck.ending(this).places.first().toList()
    val said = when {
        phase <= Phase.PASSING -> this[who.single()].spins.spins
        phase == Phase.RUNNING -> "No Whammies!".takeIf { seat != turn }
        ways.isNotEmpty() -> "Which square?"
        phase == Phase.DONE -> this[who.first()].money.dollars
        else -> slide?.name
    }
    val won = slide?.takeIf { it.worth > 0 }

    val dark = Panel(PanelMake.DARK_SCREEN).at(bare(19, 16, 46, 33), PileId("dark"))

    fun words(text: String, name: String, top: Int) = Panel(PanelMake.PLAIN, text).at(bare(29, top, 26, 6), PileId(name))

    return listOf(board.at(bare(0, 0, SET, BOARD), PressYourLuck.board, "The Big Board" + slide?.let { ", the light on ${it.name}" }.orEmpty())) + when {
        // As high as the bill that takes it away
        taken != null -> listOf(
            dark,
            LitSum(taken, isTaken = true).at(bare(19, 18, 46, 20), PileId("money"), "Money", rolls = contestants.sumOf { it.whammies }),
            Panel(PanelMake.RED_SCREEN, "WHAMMY!").at(bare(22, 39, 40, 9), PileId("told")),
        )
        won != null -> listOf(dark, words(who.named, "player", top = 19), Panel(PanelMake.PRICE, "+${won.worth.dollars}", lead = if (won.hasSpin) "Cash and a spin" else if (won.isCash) "" else won.name).at(bare(22, 28, 40, 16), PileId("told")))
        else -> listOfNotNull(words(who.named, "player", top = 22), said?.let { words(it, "told", top = 37) })
    }
}

/** What [seat] has, as a desk among many is too small to read it on, and what a [tinyDesk] has no room for. */
private fun LuckState.told(seat: Seat): List<Fact> = with(this[seat]) {
    val rest = if (isCrowd) listOf("Spins" to earned, "Passed" to passed, "Whammies" to whammies) else emptyList()

    listOf(Fact(money.dollars, seats = setOf(seat))) + rest.filter { (_, many) -> many > 0 }.map { (name, many) -> Fact(name, "$many", setOf(seat)) }
}

/** The desk of [seat]: what it has, its spins, and a card for each Whammy that it hit. */
private fun LuckState.desk(seat: Seat): List<PileView> {
    val isSmall = seats.size > ABREAST
    val abreast = if (isSmall) (seats.size + 1) / 2 else seats.size
    val rows = if (isSmall) SMALL else LARGE
    val (toMoney, toSpins, toWhammies) = rows.runningFold(BOARD + seat.index / abreast * rows.sum()) { top, high -> top + high }.drop(1)
    val wide = minOf(DESK, SET / abreast)
    val left = (SET - wide * abreast) / 2 + wide * (seat.index % abreast)
    val small = minOf(rows.last(), wide / PressYourLuck.MOST_WHAMMIES)
    val own = this[seat]
    val lost = taken?.takeIf { seat == turn }

    fun id(name: String) = PileId("$name${seat.index}")
    // Their colors tell them apart where there is no room for words
    fun spins(make: PanelMake, name: String, many: Int, at: Int) =
        Panel(make, "$many", lead = if (isSmall) "" else name).at(bare(left + at * wide / 2, toSpins, wide / 2, minOf(8, toWhammies - toSpins)), id(name.lowercase()), name, isFaded = many == 0)

    return listOf(
        Panel(PanelMake.PLAIN, seat.named).at(bare(left, toMoney - rows.first(), wide, rows.first()), PressYourLuck.name(seat)),
        LitSum(lost ?: own.money, isTaken = lost != null).at(bare(left, toMoney, wide, toSpins - toMoney), PressYourLuck.money(seat), "Money", rolls = own.whammies),
        spins(PanelMake.YELLOW_SCREEN, "Earned", own.earned, at = 0),
        spins(PanelMake.RED_SCREEN, "Passed", own.passed, at = 1),
    ) + (0 until own.whammies).map { each ->
        PileView(id("whammy$each"), "", PileLayout.STACK, listOf(Token(Slide.whammy.picture, "Whammy")), bare(left + (wide - own.whammies * small) / 2 + each * small, toWhammies, small, small), kind = PieceKind.MODEL)
    }
}

/** The desk of [seat] in a crowd: its name and what it has, whose lit digits would need more room, while its spins and its Whammies are told beside its name over the board. */
private fun LuckState.tinyDesk(seat: Seat): List<PileView> {
    val desk = bare(0, BOARD, SET, PrintedBoard.STUDIO.rows - BOARD).standing(seat.index, seats.size)
    val lost = taken?.takeIf { seat == turn }

    return listOf(
        Panel(PanelMake.PLAIN, seat.named).at(desk.copy(rows = 3), PressYourLuck.name(seat)),
        Panel(if (lost != null) PanelMake.RED_SCREEN else PanelMake.DARK_SCREEN, (lost ?: this[seat].money).dollars).at(desk.copy(row = desk.row + 3, rows = desk.rows - 3), PressYourLuck.money(seat), "Money"),
    )
}

private fun Prop.at(place: PilePlace.Cell, id: PileId, label: String, rolls: Int = 0) = PileView(id, label, PileLayout.STACK, listOf(this), place, kind = PieceKind.PROP, rolls = listOf(rolls))
