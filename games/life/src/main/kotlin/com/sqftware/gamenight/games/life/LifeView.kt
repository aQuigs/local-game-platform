package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Car
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace.Cell
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Spinner
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.lastWord

private val colors = listOf(Dye.RED, Dye.BLUE, Dye.WHITE, Dye.GREEN, Dye.YELLOW, Dye.ORANGE)

private val wheel = bare(25, 40, 26, 26)

/** Over the wheel, which is not needed while there is something to read. */
private val card = bare(20, 30, 36, 46)
private val slip = bare(10, 34, 56, 38)

/** On the lawn of the one and the parking lot of the other. */
private val estates = mapOf(Estate.COUNTRYSIDE to bare(32, 8, 12, 12), Estate.MILLIONAIRE to bare(28, 25, 11, 10))

/** All see the same, but for what is laid out for [seat] to choose from. */
internal fun LifeState.seenBy(seat: Seat): TableView {
    val offered = if (seat == turn) laidOut() else emptyList()

    return TableView(
        offered.ifEmpty { board() } + seats.flatMap { owner -> listOfNotNull(cards(owner, isOwn = owner == seat).takeIf { owner !in revealed }, tiles(owner, isOwn = owner == seat)) },
        outcome?.lastWord() ?: notice,
        facts(),
        board = PrintedBoard.ROAD,
        ask = if (seat == turn) ask() else "",
    )
}

/** What a seat lives by, until it retires and only its stocks are still in play. */
private fun LifeState.cards(owner: Seat, isOwn: Boolean): PileView {
    val prints = player(owner).run { (if (estate == null) listOfNotNull(career?.print, salary?.print, home?.print) else emptyList()) + stocks.map { it.print } }

    return PileView(Piles.papers(owner), "Cards", if (isOwn) PileLayout.SPREAD else PileLayout.ROW, prints.map(::PrintedCard), deck = Deck.CAREER)
}

/** Nobody knows what is on them until the end, when they are all that is still to be counted. */
private fun LifeState.tiles(owner: Seat, isOwn: Boolean): PileView {
    val tiles = player(owner).tiles
    val isRevealed = owner in revealed

    return PileView(
        Piles.tiles(owner), "LIFE tiles", if (!isRevealed) PileLayout.STACK else if (isOwn) PileLayout.SPREAD else PileLayout.ROW,
        tiles.map { if (isRevealed) Phrase(it.deed, it.worth.dollars, Paper.WHITE) else null },
        kind = PieceKind.SLIP, deck = Deck.PAPER,
    )
}

private fun LifeState.board(): List<PileView> {
    val driving = seats.groupBy { player(it).spot }
    val spaces = (asked() + driving.keys.filterNotNull()).map { spot ->
        val here = driving[spot].orEmpty()

        cars(Piles.space(spot), Road.spaces[spot].words, here, standing(spot, here.size))
    }
    val parked = Estate.entries.map { estate -> cars(Piles.estate(estate), estate.title, seats.filter { player(it).estate == estate }, estates.getValue(estate)) }

    return listOf(PileView(Piles.spinner, "Spinner", PileLayout.STACK, listOf(Spinner(spun)), wheel, kind = PieceKind.SPINNER, rolls = listOf(spins))) + spaces + parked + listOfNotNull(inMiddle())
}

/** The spaces that the mover has to choose from. */
private fun LifeState.asked(): Set<Int> = when (task) {
    Task.PickPath -> setOf(Road.college, Road.career)
    is Task.Turn -> Road.after(checkNotNull(mover.spot)).toSet()
    else -> emptySet()
}

private fun standing(spot: Int, cars: Int): Cell {
    val size = if (cars > 1) 14 else 8
    val space = Road.spaces[spot]

    return bare((space.column - size / 2).coerceAtLeast(0), (space.row - size / 2).coerceAtLeast(0), size, size)
}

private fun LifeState.cars(id: PileId, label: String, seats: List<Seat>, place: Cell) =
    PileView(id, label, PileLayout.SPREAD, seats.map { seat -> player(seat).let { Car(colors[seat.index], it.riders, it.spot?.let(Road::heading) ?: 0) } }, place, kind = PieceKind.CAR, glow = if (lastMoved in seats) mapOf(0 to Glow.MOVED) else emptyMap())

/** The card that was drawn, or what is printed on the space whose turn it is to be seen to, too small to read where it is. */
private fun LifeState.inMiddle(): PileView? = when (val task = task) {
    null, Task.PickPath, Task.Spun, Task.Shop, is Task.Spin, is Task.Drive, is Task.Turn, Task.Award, is Task.Reveal -> null
    is Task.ShowJob -> printed(Piles.middle, task.job.print)
    Task.InsureHome -> mover.home?.let { printed(Piles.middle, it.print) }
    is Task.Borrow -> printed(Piles.middle, task.ware.print)
    else -> mover.spot?.let { printed(Road.spaces[it]) }
}

private fun printed(space: Space): PileView {
    val text = Phrase(space.words, (space.effect as? Effect.Pay)?.to?.title.orEmpty(), space.effect.paper)

    return PileView(Piles.middle, "", PileLayout.STACK, listOf(text), slip, kind = PieceKind.SLIP)
}

private fun printed(id: PileId, print: Print) =
    PileView(id, "", PileLayout.STACK, listOf(PrintedCard(print)), card, kind = if (print.deck == Deck.PAPER) PieceKind.SLIP else PieceKind.CARD, deck = print.deck)

private val Effect.paper get() = when (this) {
    Effect.Retirement -> Paper.ORANGE
    is Effect.Stop -> Paper.RED
    is Effect.Optional -> Paper.BLUE
    Effect.PayDay -> Paper.GREEN
    else -> Paper.ORANGE
}

/** The cards there are to choose from, in place of the board. */
private fun LifeState.laidOut(): List<PileView> = picks().map { (print) -> printed(Piles.of(print), print) }.let { it.laid(if (it.size > 6) 4 else 3) }

private fun LifeState.facts(): List<Fact> = seats.flatMap { seat ->
    val player = player(seat)
    val insured = player.policies.takeIf { player.estate == null }.orEmpty().sorted().joinToString(" and ") { it.name.lowercase() }

    listOfNotNull(
        Fact(colors[seat.index].title),
        if (seat in revealed) Fact("Total", worth(seat).dollars) else Fact(player.cash.dollars),
        Fact("Loans", "${player.loans}").takeIf { player.loans > 0 },
        Fact("Insured", insured).takeIf { insured.isNotEmpty() },
    ).map { it.copy(seats = setOf(seat)) }
} + Fact("LIFE tiles left", "${tiles.size}")

private fun LifeState.ask(): String = when (val task = task as? Task.Asked) {
    null -> ""
    Task.PickPeg -> if (mover.riders.isEmpty()) "Who is driving?" else "Who are you marrying?"
    Task.PickPath -> "Go to college, or start a career?"
    is Task.Spin -> ""
    Task.Shop -> if (stocksForSale.isEmpty()) "You have ${mover.cash.dollars}" else "A stock costs ${STOCK.dollars}"
    is Task.Borrow -> "${if (task.ware is Stock) "A stock" else "Insurance"} costs ${cost(task.ware).dollars}"
    Task.SpinPension -> "Spin for your pension"
    is Task.Turn -> "Which way?"
    Task.Enroll -> "Go to night school?"
    Task.TradeSalary -> "Trade salaries with whom?"
    is Task.PickJob -> if (task.drawn.first() is Career) "Pick a career" else "Pick a salary"
    Task.InsureHome -> "Insure your home?"
    Task.PickStock -> "Pick a stock"
    Task.ReturnStock -> "Lose which stock?"
    Task.TakeTile -> "Take a LIFE tile from whom?"
    Task.PickEstate -> "Where will you retire?"
}
