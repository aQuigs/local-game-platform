package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.games.monopoly.MonopolyState.Companion.HOTEL
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace.Cell
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named

// Stands in for the real board and its pieces, which are yet to be drawn

/** All see the same but for what only [seat] is asked. */
internal fun MonopolyState.seenBy(seat: Seat): TableView {
    val laidOut = when {
        desk is Desk.Managing -> toManage(desk)
        desk is Desk.Trading && desk.with != null -> toTrade(desk, desk.with)
        else -> board()
    }
    val deeds = contenders.seats.map { PileView(PileId("deeds", it), "Deeds", PileLayout.ROW, ownedBy(it).map(::Deed), kind = PieceKind.DEED) }

    return TableView(laidOut + deeds, outcome?.lastWord() ?: notice, facts(), notebook = notebook(), ask = if (seat == actor) ask() else "")
}

private fun MonopolyState.board(): List<PileView> {
    val (jailed, others) = stillIn.partition { player(it).jailed != null }
    val spaces = Board.spaces.mapIndexed { spot, space ->
        pile(PileId("space $spot"), space.title, PieceKind.TOKEN, others.filter { player(it).spot == spot }.map(::token), cell(spot))
    }

    return spaces +
        pile(PileId("jail"), "Jail", PieceKind.TOKEN, jailed.map(::token), Cell(1, 9, Shade.PRINTED)) +
        pile(Piles.dice, "Dice", PieceKind.DIE, dice.map(::Die), Cell(2, 7, Shade.MARQUEE, columns = 7, rows = 2)).copy(rolls = dice.map { rolls }) +
        inMiddle()
}

private fun MonopolyState.inMiddle(): PileView {
    val middle = Cell(2, 2, Shade.MARQUEE, columns = 7, rows = 5)
    val onOffer = auction?.property ?: (phase as? Phase.Buying)?.property
    val drawn = (phase as? Phase.Drawn)?.let { Phrase(it.card.words, it.pile.title) }

    return if (drawn == null) pile(PileId("offer"), "", PieceKind.DEED, listOfNotNull(onOffer).map(::Deed), middle) else pile(PileId("card"), "", PieceKind.PHRASE, listOf(drawn), middle)
}

/** GO is the corner at the lower right, and the rest go around clockwise. */
private fun cell(spot: Int): Cell {
    val along = spot % 10

    val (column, row) = when (spot / 10) {
        0 -> 10 - along to 10
        1 -> 0 to 10 - along
        2 -> along to 0
        else -> 10 to along
    }

    return Cell(column, row, Shade.PRINTED)
}

private fun token(seat: Seat) = Token(seat.index, seat.named)

private fun MonopolyState.toManage(desk: Desk.Managing): List<PileView> {
    val owned = ownedBy(mover)
    val cards = owned.mapIndexed { index, property -> pile(Piles.of(property), "", PieceKind.DEED, listOf(Deed(property)).filter { property != desk.picked }, choice(index)) }

    return cards + pile(Piles.picked, "", PieceKind.DEED, listOfNotNull(desk.picked).map(::Deed), Cell(0, (owned.size + ACROSS - 1) / ACROSS, Shade.CHOICE, columns = ACROSS))
}

private fun MonopolyState.toTrade(trade: Desk.Trading, with: Seat): List<PileView> {
    class Choosable(val pile: PileId, val kind: PieceKind, val piece: Piece, val isIn: Boolean)

    val sides = listOf(mover to notes, with to notes.map { -it }).flatMap { (seat, amounts) ->
        tradable(seat).map { Choosable(Piles.of(it), PieceKind.DEED, Deed(it), it in trade.properties) } +
            pardonsOf(seat).map { Choosable(Piles.of(it), PieceKind.PHRASE, Phrase(MonopolyCard.Pardon.words, it.title), it in trade.pardons) } +
            amounts.map { Choosable(Piles.cash(it), PieceKind.PHRASE, Phrase(kotlin.math.abs(it).dollars, "${seat.named} adds"), isIn = true) }
    }

    return sides.mapIndexed { index, each -> pile(each.pile, "", each.kind, listOf(each.piece), choice(index)).copy(faded = if (each.isIn) emptySet() else setOf(0)) }
}

private const val ACROSS = 7

private fun choice(index: Int) = Cell(index % ACROSS, index / ACROSS, Shade.CHOICE)

private fun pile(id: PileId, label: String, kind: PieceKind, pieces: List<Piece>, place: Cell) =
    PileView(id, label, if (place.shade == Shade.CHOICE) PileLayout.STACK else PileLayout.SPREAD, pieces, place, kind = kind)

private fun MonopolyState.facts(): List<Fact> {
    val purses = contenders.seats.map { Fact(if (it in stillIn) cash(it).dollars else "out", seats = setOf(it)) }
    val bid = auction?.let { Fact("High bid", it.by?.let { seat -> "${it.high.dollars} by ${seat.named}" } ?: "none") }
    val terms = (desk as? Desk.Trading)?.let { trade -> trade.with?.let { Fact(terms(trade, mover, it)) } }

    return purses + listOfNotNull(bid, terms, Fact("Free Parking", pot.dollars).takeIf { rules[Monopoly.parkingPot] })
}

/** What each side of a trade gives for what. */
private fun MonopolyState.terms(trade: Desk.Trading, from: Seat, with: Seat): String = listOf(from to trade.cash, with to -trade.cash).joinToString("; ") { (seat, cash) ->
    val goods = trade.properties.filter { it in ownedBy(seat) }.map { it.title } + (trade.pardons intersect pardonsOf(seat)).map { "a jail card" } + listOf(cash).filter { it > 0 }.map { it.dollars }

    "${seat.named} gives ${goods.joinToString().ifEmpty { "nothing" }}"
}

private fun MonopolyState.ask(): String {
    val trade = desk as? Desk.Trading
    val debt = debts.firstOrNull()

    return when {
        trade?.isOffered == true -> "Trade with ${mover.named}?"
        trade != null && trade.with == null -> "Trade with whom?"
        debt != null && trade == null -> "You owe ${debt.to?.named ?: "the bank"} ${debt.amount.dollars}"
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
