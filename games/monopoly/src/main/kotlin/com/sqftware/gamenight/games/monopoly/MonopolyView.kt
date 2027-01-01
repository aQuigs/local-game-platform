package com.sqftware.gamenight.games.monopoly

import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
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
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.laid
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.named
import kotlin.math.abs
import kotlin.math.max

/** All see the same, whoever watches without a [seat] too, but for what only that seat is asked, and what is laid out for them. */
internal fun MonopolyState.seenBy(seat: Seat?): TableView {
    val desk = desk?.takeIf { seat == mover || seat == actor }
    val laidOut = when (desk) {
        is Desk.Managing -> toManage(desk)
        is Desk.Trading -> toTrade(desk)
        else -> board()
    }

    return TableView(
        laidOut + contenders.seats.map { deeds(it, isOwn = it == seat) },
        outcome?.lastWord() ?: notice,
        facts((this.desk as? Desk.Trading)?.takeIf { it.isOffered || seat == mover }),
        board = PrintedBoard.STREETS,
        notebook = notebook(),
        ask = if (seat == actor) ask() else "",
        cash = players.map { it.cash },
    )
}

private fun MonopolyState.deeds(owner: Seat, isOwn: Boolean) =
    PileView(Piles.deeds(owner), "Deeds", if (isOwn) PileLayout.SPREAD else PileLayout.ROW, ownedBy(owner).map(::deed), kind = PieceKind.DEED)

private fun MonopolyState.deed(property: Property) = Deed(property, isMortgaged(property))

// Pictures of tokens, after those of other games
private val tokens = listOf("Car", "Ship", "Dog", "Top hat", "Thimble", "Iron", "Boot", "Barrow").mapIndexed { index, name -> Token(12 + index, name) }
private val house = Token(20, "House")
private val hotel = Token(21, "Hotel")

private val jail = bare(1, 21, 2, 2)

/** Where those just visiting it stand, if there is anyone else there, for none to look jailed. */
private val visiting = bare(0, 23, 3, 1)

private val tray = bare(8, 17, 8, 3)
private val middle = bare(4, 4, 16, 13)

/** GO is at the lower right, and the rest go around clockwise. */
private val corners = listOf(bare(21, 21, 3, 3), bare(0, 22, 2, 2), bare(0, 0, 3, 3), bare(21, 0, 3, 3))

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
    fun tokensOf(id: PileId, label: String, seats: List<Seat>, place: Cell) = tokens(id, label, seats.map { tokens[it.index] }, place).copy(glow = if (lastMoved in seats) mapOf(0 to Glow.MOVED) else emptyMap())
    val spaces = others.groupBy { player(it).spot }.map { (spot, seats) -> tokensOf(PileId("space $spot"), Board.spaces[spot].title, seats, if (spot == Board.jail && seats.size + jailed.size > 1) visiting else standing(spot)) }
    val built = holdings.keys.map { property -> tokens(PileId("houses ${property.name}"), "Houses on ${property.title}", buildings(property), building(Board.spot(Space.Lot(property)))) }

    return (spaces + built + tokensOf(PileId("jail"), "Jail", jailed, jail)).filter { it.pieces.isNotEmpty() } +
        PileView(Piles.dice, "Dice", PileLayout.SPREAD, dice.map(::Die), tray, kind = PieceKind.DIE, rolls = dice.map { rolls }) +
        inMiddle()
}

private fun MonopolyState.buildings(property: Property) = houses(property).let { if (it == HOTEL) listOf(hotel) else List(it) { house } }

/** The card drawn, or the deed for sale. */
private fun MonopolyState.inMiddle(): PileView {
    if (phase is Phase.Drawn) return PileView(PileId("card"), "", PileLayout.SPREAD, listOf(slip(phase.pile, piles.getValue(phase.pile).first())), middle, kind = PieceKind.SLIP)

    val onOffer = auction?.property ?: (phase as? Phase.Buying)?.property

    return PileView(PileId("offer"), "", PileLayout.SPREAD, listOfNotNull(onOffer).map(::Deed), middle, kind = PieceKind.DEED)
}

private fun slip(pile: DrawPile, card: MonopolyCard) = Phrase(card.words, pile.title.uppercase(), if (pile == DrawPile.CHANCE) Paper.ORANGE else Paper.YELLOW)

private fun cash(lead: String, amount: Int) = Phrase(amount.dollars, lead, Paper.GREEN)

/** How many cards that are laid out to choose from fit across the board, and how many down. */
private const val ACROSS = 7
private const val DOWN = 6

private fun rows(cards: Int, across: Int) = (cards + across - 1) / across

private fun choice(column: Int, row: Int, columns: Int = 1, rows: Int = 1) = Cell(column, row, Shade.CHOICE, columns, rows)

/** All that the mover owns, over the one that is picked and what is built there. */
private fun MonopolyState.toManage(desk: Desk.Managing): List<PileView> {
    val owned = ownedBy(mover)
    val top = rows(owned.size, ACROSS)
    val cards = owned.map { property -> card(Piles.of(property), deed(property).takeIf { property != desk.picked }) }
    val picked = card(Piles.picked, desk.picked?.let(::deed))

    return cards.laid(ACROSS) + picked.copy(place = choice(0, top, ACROSS - 2, DOWN - top)) +
        tokens(PileId("built"), "Built", desk.picked?.let { buildings(it) }.orEmpty(), choice(ACROSS - 2, top, 2, DOWN - top))
}

/** All that could be traded, the mover's over the other's. What is part of the trade glows. */
private fun MonopolyState.toTrade(trade: Desk.Trading): List<PileView> {
    val sides = listOf(Triple(mover, trade.cash, notes), Triple(trade.with, -trade.cash, notes.map { -it })).map { (seat, paid, amounts) ->
        listOf(card(Piles.paid(seat), cash("${seat.named} pays", max(paid, 0)), isFaded = paid <= 0, isIn = paid > 0)) +
            amounts.map { card(Piles.cash(it), cash("${seat.named} adds", abs(it))) } +
            pardonsOf(seat).map { card(Piles.of(it), slip(it, MonopolyCard.Pardon), isIn = it in trade.pardons) } +
            tradable(seat).map { card(Piles.of(it), deed(it), isIn = it in trade.properties) }
    }
    val (ours, theirs) = sides
    // As few as leave them room for all of their rows, which are no longer than a row is wide
    val across = (DOWN - 2..ACROSS).first { across -> sides.sumOf { rows(it.size, across) } < across }

    return ours.laid(across) + theirs.laid(across, top = rows(ours.size, across))
}


private fun card(id: PileId, piece: Piece?, isFaded: Boolean = false, isIn: Boolean = false) = PileView(
    id, "", PileLayout.STACK, listOfNotNull(piece),
    kind = if (piece is Phrase) PieceKind.SLIP else PieceKind.DEED,
    faded = if (isFaded) setOf(0) else emptySet(),
    glow = if (isIn) mapOf(0 to Glow.MOVED) else emptyMap(),
)

private fun tokens(id: PileId, label: String, tokens: List<Token>, place: Cell) = PileView(id, label, PileLayout.SPREAD, tokens, place, kind = PieceKind.TOKEN)

/** There is always something said of the whole table, so that its line is. */
private fun MonopolyState.facts(trade: Desk.Trading?): List<Fact> {
    val ofSeats = contenders.seats.flatMap { seat -> listOf(tokens[seat.index].name, if (seat in stillIn) cash(seat).dollars else "out").map { Fact(it, seats = setOf(seat)) } }
    val ofAll = when {
        trade != null -> terms(trade).map { (seat, goods) -> Fact("${seat.named} gives", goods) }
        auction != null -> listOf(Fact("Price", auction.property.price.dollars), Fact("High bid", auction.by?.let { "${auction.high.dollars} by ${it.named}" } ?: "none"))
        else -> listOf(Fact("Houses left", "$housesLeft"), Fact("Hotels left", "$hotelsLeft"))
    }

    return ofSeats + ofAll + listOf(Fact("Free Parking", pot.dollars)).filter { rules[Monopoly.parkingPot] }
}

/** What each side of a trade gives. Where it [isBrief], several deeds are only counted. */
internal fun MonopolyState.terms(trade: Desk.Trading, isBrief: Boolean = false) = listOf(mover to trade.cash, trade.with to -trade.cash).map { (seat, cash) ->
    val given = trade.properties.filter { it in ownedBy(seat) }
    val deeds = if (isBrief && given.size > 1) listOf("${given.size} deeds") else given.map { if (isMortgaged(it)) "${it.heading} (mortgaged)" else it.heading }
    val goods = listOf(cash).filter { it > 0 }.map { it.dollars } + deeds + (trade.pardons intersect pardonsOf(seat)).map { "a jail card" }

    seat to goods.joinToString(if (isBrief) " and " else ", ").ifEmpty { "nothing" }
}

private fun MonopolyState.ask(): String {
    val debt = debts.firstOrNull()

    return when {
        desk is Desk.Trading -> if (desk.isOffered) "Trade with ${mover.named}?" else "Pick what to trade"
        desk is Desk.Pointing -> "Trade with whom?"
        debt != null -> "You owe ${payment(debt)}"
        desk is Desk.Managing -> desk.picked?.heading ?: "Pick a deed"
        auction != null -> "Bid on ${auction.property.heading}?"
        phase == Phase.Starting && player(turn).jailed != null -> "You're in jail"
        else -> ""
    }
}

private fun MonopolyState.notebook() = Sheet(
    Property.entries.map { property -> SheetLine(property.heading.replace("Railroad", "R.R."), contenders.seats.map { mark(property, it) }) } +
        SheetLine("Jail cards", contenders.seats.map { seat -> pardonsOf(seat).size.let { if (it > 0) "$it" else "–" } }),
)

private fun MonopolyState.mark(property: Property, seat: Seat): String {
    val holding = holdings[property]?.takeIf { it.owner == seat } ?: return "–"

    return when {
        holding.isMortgaged -> "M"
        holding.houses == HOTEL -> "H"
        holding.houses > 0 -> "${holding.houses}"
        else -> "●"
    }
}
