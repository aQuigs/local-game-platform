package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import kotlin.math.abs
import kotlin.math.roundToInt

// Where each kind starts on the token sheet, after the numbers
private const val ROBBER = 10
private const val HARBORS = 11
private const val BUILDINGS = 23
private const val MARKERS = 41

private fun token(picture: Int, name: String, turn: Int = 0) = Token(TokenSheet.CATANTOKENS.picture(picture), name, turn)

private fun numbered(number: Int) = token((2..12).filter { it != 7 }.indexOf(number), "$number")

private val robberToken = token(ROBBER, "Robber")

/**
 * A ship printed on the frame: its middle, in half widths and quarter heights of a hex from the middle of the island as a [Corner] is, how far it
 * is turned clockwise from upright, and whether it is drawn the other way round.
 */
private class Ship(val x: Double, val y: Double, val turn: Int, val isOver: Boolean = false)

private fun harbor(resource: Resource?, ship: Ship) =
    token(HARBORS + 2 * (resource?.let { it.ordinal + 1 } ?: 0) + (if (ship.isOver) 1 else 0), if (resource == null) "3:1 harbor" else "2:1 ${resource.word.lowercase()} harbor", ship.turn)

internal fun piece(color: Color, build: Build, turn: Int = 0) = token(BUILDINGS + 3 * color.ordinal + build.ordinal, "${color.title} ${build.title.lowercase()}", turn)

/** What marks whose turn it is and who plays after them in it, where 5 or 6 players are paired. */
internal fun CatanState.stone(seat: Seat) = listOf(roller, paired).indexOf(seat).takeIf { paired != null && it >= 0 }?.let { token(MARKERS + it, "Player ${it + 1}") }

/** How a road lies along [side]: aslant down to the right, upright, or aslant down to the left. */
private fun turnOf(side: Side): Int {
    val (one, other) = side.ends.toList()

    return when {
        one.x == other.x -> 90
        (one.x - other.x) * (one.y - other.y) > 0 -> 30
        else -> 150
    }
}

/** So many cells a half width of a hex takes on the board, and a quarter of its height. */
private const val ACROSS = 14
private const val DOWN = 8

internal const val CARD_WIDE = 20
private const val CARD_TALL = 28

/** How wide the place of a token is, and of a road, settlement or city, which their pictures fill as printed, a number token two thirds of it. */
internal const val TOKEN = 14
private const val PIECE = 12

/** How far below its corner a settlement or city stands, in quarter heights: a cell, for its walls to be over the corner and not its roof, as from above. */
private const val STANDS = 1.0 / DOWN

/**
 * A box's frame as it is [printed], with the middle hex of the island at a [column] and a [row], a ship for each harbor in turn, and the bare table around
 * it: at its corners the Longest Road and the Largest Army while nobody has them, the viewing seat's pieces, one over another, and the dice under its marker, and under it two
 * rows as tall as a card, the bank's with what the mover asks for, and then the viewing seat's own cards with what it gives.
 */
private class Frame(val printed: PrintedBoard, private val column: Int, private val row: Int, val ships: List<Ship>) {
    val bank = printed.rows - 2 * (CARD_TALL + 2)
    private val own = printed.rows - CARD_TALL - 2

    val specials = listOf(2, printed.columns - CARD_WIDE - 2).map { bare(it, 2, CARD_WIDE, CARD_TALL) }
    val pieces = bare(2, bank - 43, CARD_WIDE, 40)
    val dice = bare(printed.columns - 26, bank - 17, 24, 12)
    val marker = PilePlace.Cell(printed.columns - 26, bank - 43, Shade.SPACE, 24, 24)
    val asked = bare(136, bank, printed.columns - 138, CARD_TALL)
    val held = bare(2, own, 60, CARD_TALL)
    val played = bare(64, own, 60, CARD_TALL)
    val given = bare(126, own, printed.columns - 128, CARD_TALL)

    fun cell(middle: Pair<Double, Double>, columns: Int, rows: Int = columns, shade: Shade = Shade.SPACE) =
        PilePlace.Cell((column + ACROSS * middle.first - columns / 2.0).roundToInt(), (row + DOWN * middle.second - rows / 2.0).roundToInt(), shade, columns, rows)

    /** A token's place around the middle of [ship], a cell wider or taller where that puts its middle nearer, for it to hide the one printed there. */
    fun cell(ship: Ship): PilePlace.Cell {
        fun side(at: Double) = listOf(TOKEN, TOKEN + 1).minBy { cells -> abs((at - cells / 2.0).roundToInt() + cells / 2.0 - at) }

        return cell(ship.x to ship.y, side(column + ACROSS * ship.x), side(row + DOWN * ship.y))
    }
}

private val FRAMES = mapOf(
    Box.BASE to Frame(
        PrintedBoard.CATAN, 94, 81,
        listOf(
            Ship(-2.82, -8.54, 176, isOver = true), Ship(0.95, -8.85, 180), Ship(3.99, -5.5, -120), Ship(5.69, -0.04, -64, isOver = true), Ship(3.97, 5.82, -60),
            Ship(0.79, 8.71, 0), Ship(-2.84, 8.57, 60), Ship(-4.95, 2.93, 56, isOver = true), Ship(-4.66, -3.32, 116, isOver = true),
        ),
    ),
    Box.EXTENDED to Frame(
        PrintedBoard.CATAN_LARGE, 94, 105,
        listOf(
            Ship(-1.82, -11.54, 176, isOver = true), Ship(1.95, -11.85, 180), Ship(4.99, -8.5, -120), Ship(7.69, -0.04, -64, isOver = true), Ship(5.97, 5.82, -60), Ship(4.84, 8.98, -60),
            Ship(1.79, 11.71, 0), Ship(-1.84, 11.57, 60), Ship(-3.95, 5.93, 56, isOver = true), Ship(-4.8, 3.07, 60), Ship(-4.66, -3.32, 116, isOver = true),
        ),
    ),
)

private val CatanState.frame get() = FRAMES.getValue(box)

private val Hex.middle get() = across.toDouble() to 3.0 * down
private val Side.middle get() = ends.sumOf { it.x } / 2.0 to ends.sumOf { it.y } / 2.0

/** The island, the bank and the dice alike for every seat, and each seat's hand and development cards face up only to its own player until the game is over. */
internal fun CatanState.seenBy(viewer: Seat): TableView {
    val reach = spots().mapTo(mutableSetOf()) { it.to }
    // The bank first, since a pile is looked up from the front
    val board = bank() + dicePiles() + tiles() + numbers() + harbors() + corners(reach) + sides(reach)

    return TableView(board + seats.flatMap { seat(it, viewer) }, notice(), facts(), deck = Deck.RESOURCE, board = frame.printed, ask = ask(viewer))
}

private fun CatanState.tiles() = island.terrain.map { (hex, terrain) ->
    PileView(Piles.tile(hex), terrain.title, PileLayout.STACK, listOf(Token(TokenSheet.CATANTILES.picture(terrain.ordinal), terrain.title)), frame.cell(hex.middle, 2 * ACROSS, 4 * DOWN, Shade.BARE), kind = PieceKind.SECTION)
}

/** The number on each hex with the robber standing on it, and the desert only while the robber is there or may go there. */
private fun CatanState.numbers() = island.land.filter { it in island.numbers || it == robber || phase == Phase.Robbing }.map { hex ->
    val pieces = listOfNotNull(island.numbers[hex]?.let(::numbered), robberToken.takeIf { hex == robber })

    PileView(Piles.number(hex), island.numbers[hex]?.toString() ?: Terrain.DESERT.title, PileLayout.STACK, pieces, frame.cell(hex.middle, TOKEN), kind = PieceKind.TOKEN)
}

/** A ship over each harbor printed on the frame, trading what it does. */
private fun CatanState.harbors() = island.harbors.entries.zip(frame.ships) { (side, resource), ship ->
    PileView(Piles.harbor(side), "Harbor", PileLayout.STACK, listOf(harbor(resource, ship)), frame.cell(ship), kind = PieceKind.TOKEN)
}

/** Only where something stands or the mover may build now. */
private fun CatanState.corners(reach: Set<PileId>): List<PileView> {
    val aimed = (phase as? Phase.Placing)?.aimed

    return island.corners.filter { it in buildings || Piles.corner(it) in reach }.map { corner ->
        val isAimed = corner == aimed
        val building = if (isAimed) Building(turn) else buildings[corner]
        val pieces = listOfNotNull(building?.let { piece(color(it.seat), if (it.isCity) Build.CITY else Build.SETTLEMENT) })

        PileView(Piles.corner(corner), "Corner", PileLayout.STACK, pieces, frame.cell(corner.x.toDouble() to corner.y + STANDS, PIECE), kind = PieceKind.TOKEN, faded = if (isAimed) setOf(0) else emptySet())
    }
}

private fun CatanState.sides(reach: Set<PileId>) = island.sides.filter { it in roads || Piles.side(it) in reach }.map { side ->
    val road = roads[side]?.let { piece(color(it), Build.ROAD, turnOf(side)) }

    PileView(
        Piles.side(side), "Side", PileLayout.STACK, listOfNotNull(road), frame.cell(side.middle, PIECE), kind = PieceKind.TOKEN,
        // The first of the mover's supply, or the only one it must place now
        turned = if (road == null) mapOf(0 to piece(color(turn), Build.ROAD, turnOf(side))) else emptyMap(),
    )
}

/** The bank's five stacks, the development cards yet to be bought, what the mover asks for, and the Longest Road and Largest Army while nobody has them. */
private fun CatanState.bank(): List<PileView> {
    val stacks = Resource.entries.mapIndexed { at, resource -> PileView(Piles.stack(resource), resource.word, PileLayout.STACK, List(bank(resource)) { resource.card }, bare(4 + 22 * at, frame.bank, CARD_WIDE, CARD_TALL)) }
    val special = listOf(Piles.longest to Print.LONGEST_ROAD.takeIf { longest == null }, Piles.largest to Print.LARGEST_ARMY.takeIf { largest == null })

    return stacks + listOf(
        PileView(Piles.deck, "Development cards", PileLayout.STACK, List(deck.size) { null }, bare(114, frame.bank, CARD_WIDE, CARD_TALL), deck = Deck.DEVELOPMENT),
        PileView(Piles.ask, "Asked for", PileLayout.SPREAD, trade.asked.map { it.card }, frame.asked),
    ) + special.zip(frame.specials) { (id, card), place -> PileView(id, card?.word.orEmpty(), PileLayout.STACK, listOfNotNull(card?.let(::PrintedCard)), place, deck = Deck.DEVELOPMENT) }
}

/** On the board's table, but for the roll for who starts, which each seat rolls in front of it. Dice yet to be rolled are blank, and count no rolls. */
private fun CatanState.dicePiles(): List<PileView> = if (phase is Phase.Opening) emptyList() else listOf(
    PileView(Piles.dice, "Dice", PileLayout.SPREAD, showing(dice), frame.dice, kind = PieceKind.DIE, rolls = dice.map { rolls }),
)

private fun showing(faces: List<Int>) = listOf(Dye.YELLOW, Dye.RED).mapIndexed { at, dye -> OddDie(DieShape.LARGE, dye, faces.getOrNull(at)?.toString().orEmpty()) }

private fun CatanState.seat(seat: Seat, viewer: Seat): List<PileView> {
    val isSeen = seat == viewer || winner != null
    // In front of the viewer is the board's bare table, so its roll for who starts lies where the dice do, and its cards there as large as the bank's,
    // which leaves its hand all the width
    val isOwn = seat == viewer
    val layout = if (isOwn) PileLayout.SPREAD else PileLayout.ROW
    fun own(place: PilePlace.Cell, elsewhere: PilePlace = PilePlace.AtSeat) = if (isOwn) place else elsewhere

    val opening = (phase as? Phase.Opening)?.let { phase ->
        PileView(Piles.dice(seat), "Roll", layout, showing(phase.faces[seat.index]), own(frame.dice), kind = PieceKind.DIE, rolls = phase.faces[seat.index].map { phase.times[seat.index] })
    }
    val played = List(knights[seat.index]) { Print.KNIGHT } + listOfNotNull(
        (phase as? Phase.Progress)?.card?.takeIf { seat == turn },
        Print.LONGEST_ROAD.takeIf { longest == seat },
        Print.LARGEST_ARMY.takeIf { largest == seat },
    )
    // From when the first turn starts, before which nobody is paired
    val marker = stone(seat)?.takeIf { phase !is Phase.Opening && phase !is Phase.Placing }?.let { PileView(Piles.marker(seat), "", PileLayout.STACK, listOf(it), own(frame.marker), kind = PieceKind.TOKEN) }
    val fresh = if (isOwn && seat == turn) (heldBy(seat).size - bought until heldBy(seat).size).toSet() else emptySet()

    // Unnamed, as nothing marks where these lie until there is something there
    return listOfNotNull(opening, marker, pieces(seat).takeIf { isOwn }) + listOf(
        PileView(Piles.hand(seat), "", PileLayout.SPREAD, hand(seat).map { if (isSeen) it.card else null }),
        PileView(Piles.held(seat), "", layout, heldBy(seat).map { if (isSeen) PrintedCard(it) else null }, own(frame.held), deck = Deck.DEVELOPMENT, faded = fresh),
        PileView(Piles.played(seat), "", layout, played.map(::PrintedCard), own(frame.played), deck = Deck.DEVELOPMENT),
        PileView(Piles.setOut(seat), "", layout, setOutBy(seat).map { it.card }, own(frame.given, PilePlace.InMiddle)),
    )
}

/** What a seat builds with, in its supply in this order. */
private val SUPPLIED = listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY)

/**
 * A seat's own pieces on the table beside the frame, as large as on the board, each with how many are left, for every build to start from a large target,
 * or in their place the one it must place now, picked already.
 */
private fun CatanState.pieces(seat: Seat): PileView {
    val left = SUPPLIED.map { left(seat, it) }

    return placing(seat)?.let { build -> PileView(Piles.placing(seat), "Piece", PileLayout.STACK, listOf(piece(color(seat), build)), frame.pieces, kind = PieceKind.TOKEN) }
        ?: PileView(
            Piles.supply(seat), "Pieces", PileLayout.SUPPLY, SUPPLIED.map { piece(color(seat), it) }, frame.pieces,
            kind = PieceKind.TOKEN, faded = left.indices.filterTo(mutableSetOf()) { left[it] == 0 }, counts = left,
        )
}

private fun CatanState.notice(): Notice? = winner?.let { Notice("wins with ${points(it)} points", it) } ?: notice

/** Points that everyone can see, and once the game is over all of them, and who would take the trade offered. */
private fun CatanState.facts(): List<Fact> = seats.flatMap { seat ->
    listOfNotNull(
        Fact("Points", "${if (winner != null) points(seat) else publicPoints(seat)}", setOf(seat)),
        Fact("Accepts", seats = setOf(seat)).takeIf { seat in trade.accepted },
    )
}

private fun CatanState.ask(viewer: Seat): String {
    if (winner != null) return ""
    if (phase is Phase.Opening) return if (viewer in phase.rolling) "Roll for who starts" else ""
    if (phase is Phase.Discarding) return phase.owed[viewer]?.let { "Give back $it ${if (it == 1) "card" else "cards"}" }.orEmpty()
    if (viewer == trade.putTo) return if (mayAccept(viewer)) "Take this trade?" else "You don't have what they ask for"
    if (viewer != turn) return ""

    return when (phase) {
        is Phase.Placing -> when {
            phase.settlement != null -> "Place a road beside it"
            phase.aimed != null -> "Touch it again to place it there"
            else -> "Place a settlement"
        }
        Phase.Playing -> when {
            !hasRolled -> "Roll the dice"
            onlyBuilds -> "Build, or end your part"
            !tradesWithAll -> "Trade with the bank and build"
            isOffered && trade.accepted.isEmpty() -> "Touch a player to ask them to trade"
            isOffered -> "Choose whom to trade with"
            else -> ""
        }
        Phase.Robbing -> "Move the robber"
        is Phase.Stealing -> "Choose whom to take a card from"
        is Phase.RoadBuilding -> if (phase.left == 1) "Build a free road" else "Build ${phase.left} free roads"
        is Phase.YearOfPlenty -> if (phase.left == 1) "Take a card from the bank" else "Take ${phase.left} cards from the bank"
        Phase.Monopoly -> "Name a resource to take from everyone"
        else -> ""
    }
}
