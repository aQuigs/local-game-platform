package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.games.monopoly.MonopolyState.Companion.HOTEL
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace.Cell
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import kotlin.math.abs

/** All see the same, but for what only [seat] is asked. */
internal fun MonopolyState.seenBy(seat: Seat): TableView {
    val laidOut = when {
        desk is Desk.Managing -> toManage(desk)
        desk is Desk.Trading && desk.with != null -> toTrade(desk, desk.with)
        else -> board()
    }

    return TableView(
        laidOut + contenders.seats.map { deeds(it, isOwn = it == seat) },
        outcome?.lastWord() ?: notice,
        facts(),
        board = PrintedBoard.STREETS,
        notebook = notebook(),
        ask = if (seat == actor) ask() else "",
    )
}

/** Those that are mortgaged are faded. */
private fun MonopolyState.deeds(owner: Seat, isOwn: Boolean): PileView {
    val owned = ownedBy(owner)

    return PileView(PileId("deeds", owner), "Deeds", if (isOwn) PileLayout.SPREAD else PileLayout.ROW, owned.map(::Deed), kind = PieceKind.DEED, faded = owned.indices.filterTo(mutableSetOf()) { isMortgaged(owned[it]) })
}

private fun MonopolyState.isMortgaged(property: Property) = holdings[property]?.isMortgaged == true

// Pictures of tokens, after those of other games
private val tokens = listOf("Car", "Boat", "Tree", "Bell", "Kite", "Mug", "Key", "Balloon").mapIndexed { index, name -> Token(12 + index, name) }
private val house = Token(20, "House")
private val hotel = Token(21, "Hotel")

private val jail = bare(1, 21, 2, 2)
private val tray = bare(8, 17, 8, 3)
private val middle = bare(4, 4, 16, 13)

/** GO is at the lower right, and the rest go around clockwise. */
private val corners = listOf(bare(21, 21, 3, 3), bare(0, 23, 3, 1), bare(0, 0, 3, 3), bare(21, 0, 3, 3))

private fun bare(column: Int, row: Int, columns: Int, rows: Int) = Cell(column, row, Shade.BARE, columns, rows)

/** Where tokens stand on a space, along the edge of the board, unless it is a corner. */
private fun standing(spot: Int): Cell {
    val (on, back) = spot % 10 * 2 + 1 to 21 - spot % 10 * 2

    return if (spot % 10 == 0) corners[spot / 10] else listOf(bare(back, 22, 2, 2), bare(0, back, 2, 2), bare(on, 0, 2, 2), bare(22, on, 2, 2))[spot / 10]
}

/** Where its houses are, toward the middle. */
private fun building(spot: Int): Cell {
    val (column, row) = standing(spot)

    return listOf(bare(column, 21, 2, 1), bare(2, row, 1, 2), bare(column, 2, 2, 1), bare(21, row, 1, 2))[spot / 10]
}

private fun MonopolyState.board(): List<PileView> {
    val (jailed, others) = stillIn.partition { player(it).jailed != null }
    val spaces = others.groupBy { player(it).spot }.map { (spot, seats) -> tokens(PileId("space $spot"), Board.spaces[spot].title, seats.map { tokens[it.index] }, standing(spot)) }
    val built = holdings.keys.map { property -> tokens(PileId("houses ${property.name}"), "Houses on ${property.title}", buildings(property), building(Board.spot(Space.Lot(property)))) }

    return (spaces + built + tokens(PileId("jail"), "Jail", jailed.map { tokens[it.index] }, jail)).filter { it.pieces.isNotEmpty() } +
        pile(Piles.dice, "Dice", PieceKind.DIE, dice.map(::Die), tray).copy(rolls = dice.map { rolls }) +
        inMiddle()
}

private fun MonopolyState.buildings(property: Property) = houses(property).let { if (it == HOTEL) listOf(hotel) else List(it) { house } }

/** The card drawn, or the deed for sale. */
private fun MonopolyState.inMiddle(): PileView {
    if (phase is Phase.Drawn) return pile(PileId("card"), "", PieceKind.PHRASE, listOf(Phrase(phase.card.words, phase.pile.title, phase.pile.paper)), middle)

    val onOffer = auction?.property ?: (phase as? Phase.Buying)?.property

    return pile(PileId("offer"), "", PieceKind.DEED, listOfNotNull(onOffer).map(::Deed), middle)
}

private val DrawPile.paper get() = if (this == DrawPile.CHANCE) Paper.ORANGE else Paper.YELLOW

/** How many cards that are laid out to choose from fit across the board, and how many down. */
private const val ACROSS = 7
private const val DOWN = 6

private fun rows(cards: Int, across: Int) = (cards + across - 1) / across

private fun choice(column: Int, row: Int, columns: Int = 1, rows: Int = 1) = Cell(column, row, Shade.CHOICE, columns, rows)

/** All that the mover owns, over the one that is picked and what is built there. */
private fun MonopolyState.toManage(desk: Desk.Managing): List<PileView> {
    val owned = ownedBy(mover)
    val top = rows(owned.size, ACROSS)
    val cards = owned.mapIndexed { index, property -> card(Piles.of(property), Deed(property).takeIf { property != desk.picked }, choice(index % ACROSS, index / ACROSS), isFaded = isMortgaged(property)) }
    val picked = card(Piles.picked, desk.picked?.let(::Deed), choice(0, top, ACROSS - 2, DOWN - top), isFaded = desk.picked?.let(::isMortgaged) == true)

    return cards + picked + tokens(PileId("built"), "Built", desk.picked?.let { buildings(it) }.orEmpty(), choice(ACROSS - 2, top, 2, DOWN - top))
}

private class Choosable(val pile: PileId, val piece: Piece, val isIn: Boolean)

/** All that could be traded, the mover's over the other's, with what is no part of the trade faded. */
private fun MonopolyState.toTrade(trade: Desk.Trading, with: Seat): List<PileView> {
    val sides = listOf(mover to notes, with to notes.map { -it }).map { (seat, amounts) ->
        amounts.map { Choosable(Piles.cash(it), Phrase(abs(it).dollars, "${seat.named} adds", Paper.GREEN), isIn = true) } +
            pardonsOf(seat).map { Choosable(Piles.of(it), Phrase(MonopolyCard.Pardon.words, it.title, it.paper), it in trade.pardons) } +
            tradable(seat).map { Choosable(Piles.of(it), Deed(it), it in trade.properties) }
    }
    // As few as leave them room for all of their rows, which are no longer than a row is wide
    val across = (DOWN - 2..ACROSS).first { across -> sides.sumOf { rows(it.size, across) } < across }

    return sides.zip(listOf(0, rows(sides.first().size, across))).flatMap { (side, top) ->
        side.mapIndexed { index, each -> card(each.pile, each.piece, choice(index % across, top + index / across), isFaded = !each.isIn) }
    }
}

private fun card(id: PileId, piece: Piece?, place: Cell, isFaded: Boolean) =
    pile(id, "", if (piece is Phrase) PieceKind.PHRASE else PieceKind.DEED, listOfNotNull(piece), place, PileLayout.STACK).copy(faded = if (isFaded) setOf(0) else emptySet())

private fun tokens(id: PileId, label: String, tokens: List<Token>, place: Cell) = pile(id, label, PieceKind.TOKEN, tokens, place)

private fun pile(id: PileId, label: String, kind: PieceKind, pieces: List<Piece>, place: Cell, layout: PileLayout = PileLayout.SPREAD) = PileView(id, label, layout, pieces, place, kind = kind)

/** There is always something said of the whole table, so that its line is. */
private fun MonopolyState.facts(): List<Fact> {
    val ofSeats = contenders.seats.flatMap { seat -> listOf(tokens[seat.index].name, if (seat in stillIn) cash(seat).dollars else "out").map { Fact(it, seats = setOf(seat)) } }
    val trade = desk as? Desk.Trading
    val ofAll = when {
        trade?.with != null -> terms(trade, mover, trade.with)
        auction != null -> listOf(Fact("High bid", auction.by?.let { "${auction.high.dollars} by ${it.named}" } ?: "none"))
        else -> listOf(Fact("Houses left", "$housesLeft"), Fact("Hotels left", "$hotelsLeft"))
    }

    return ofSeats + ofAll + listOf(Fact("Free Parking", pot.dollars)).filter { rules[Monopoly.parkingPot] }
}

/** What each side of a trade gives. */
private fun MonopolyState.terms(trade: Desk.Trading, from: Seat, with: Seat) = listOf(from to trade.cash, with to -trade.cash).map { (seat, cash) ->
    val deeds = trade.properties.filter { it in ownedBy(seat) }.map { if (isMortgaged(it)) "${it.title} (mortgaged)" else it.title }
    val goods = deeds + (trade.pardons intersect pardonsOf(seat)).map { "a jail card" } + listOf(cash).filter { it > 0 }.map { it.dollars }

    Fact("${seat.named} gives", goods.joinToString().ifEmpty { "nothing" })
}

private fun MonopolyState.ask(): String {
    val trade = desk as? Desk.Trading
    val debt = debts.firstOrNull()

    return when {
        trade?.isOffered == true -> "Trade with ${mover.named}?"
        trade != null -> if (trade.with == null) "Trade with whom?" else "Pick what to trade"
        debt != null -> "You owe ${debt.to?.named ?: "the bank"} ${debt.amount.dollars}"
        desk is Desk.Managing -> "Pick a deed"
        auction != null -> "Bid on ${auction.property.title}?"
        else -> ""
    }
}

private fun MonopolyState.notebook() = Sheet(Property.entries.map { property -> SheetLine(property.title, contenders.seats.map { mark(property, it) }) })

private fun MonopolyState.mark(property: Property, seat: Seat): String {
    val holding = holdings[property]?.takeIf { it.owner == seat } ?: return "–"

    return when {
        holding.isMortgaged -> "M"
        holding.houses == HOTEL -> "H"
        holding.houses > 0 -> "${holding.houses}"
        else -> "•"
    }
}
