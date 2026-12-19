package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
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
import kotlin.math.roundToInt

private enum class Picture {
    TWO, THREE, FOUR, FIVE, SIX, EIGHT, NINE, TEN, ELEVEN, TWELVE,
    ROBBER,
    ANY_HARBOR, BRICK_HARBOR, LUMBER_HARBOR, WOOL_HARBOR, GRAIN_HARBOR, ORE_HARBOR,
    RED_ROAD, RED_SETTLEMENT, RED_CITY,
    BLUE_ROAD, BLUE_SETTLEMENT, BLUE_CITY,
    WHITE_ROAD, WHITE_SETTLEMENT, WHITE_CITY,
    ORANGE_ROAD, ORANGE_SETTLEMENT, ORANGE_CITY,
}

private fun token(picture: Picture, name: String, turn: Int = 0) = Token(TokenSheet.CATANTOKENS.picture(picture.ordinal), name, turn)

private fun numbered(number: Int) = token(Picture.entries[(2..12).filter { it != 7 }.indexOf(number)], "$number")

private val robberToken = token(Picture.ROBBER, "Robber")

private fun harbor(resource: Resource?) = token(Picture.valueOf("${resource?.name ?: "ANY"}_HARBOR"), if (resource == null) "3:1 harbor" else "2:1 ${resource.word.lowercase()} harbor")

private fun piece(dye: Dye, build: Build, turn: Int = 0) = token(Picture.valueOf("${dye.name}_${build.name}"), "${dye.title} ${build.title.lowercase()}", turn)

/** How a road lies along [side]: aslant down to the right, upright, or aslant down to the left. */
private fun turnOf(side: Side): Int {
    val (one, other) = side.ends.toList()

    return when {
        one.x == other.x -> 90
        (one.x - other.x) * (one.y - other.y) > 0 -> 30
        else -> 150
    }
}

/** So many cells a half width of a hex takes on the board, and a quarter of its height, and where the middle of the island is. */
private const val ACROSS = 14
private const val DOWN = 8
private const val MIDDLE_COLUMN = 90
private const val MIDDLE_ROW = 84

private fun cell(x: Double, y: Double, columns: Int, rows: Int = columns, shade: Shade = Shade.SPACE) =
    PilePlace.Cell((MIDDLE_COLUMN + ACROSS * x - columns / 2.0).roundToInt(), (MIDDLE_ROW + DOWN * y - rows / 2.0).roundToInt(), shade, columns, rows)

private val Hex.middle get() = across.toDouble() to 3.0 * down
private val Side.middle get() = ends.sumOf { it.x } / 2.0 to ends.sumOf { it.y } / 2.0

/** The island, the bank and the dice alike for every seat, and each seat's hand and development cards face up only to its own player until the game is over. */
internal fun CatanState.seenBy(viewer: Seat): TableView {
    val reach = choices(turn).mapNotNull { (it.move as? Move.Play)?.takeIf { play -> play.from == Piles.supply(turn) }?.to }.toSet()
    val board = tiles() + numbers() + harbors() + corners(reach) + sides(reach) + bank() + dicePiles()

    return TableView(board + seats.flatMap { seat(it, viewer) }, notice(), facts(), deck = Deck.RESOURCE, board = PrintedBoard.CATAN, ask = ask(viewer))
}

private fun CatanState.tiles() = land.map { hex ->
    val terrain = island.terrain.getValue(hex)
    val middle = hex.middle

    PileView(Piles.tile(hex), terrain.title, PileLayout.STACK, listOf(Token(TokenSheet.CATANTILES.picture(terrain.ordinal), terrain.title)), cell(middle.first, middle.second, 2 * ACROSS, 4 * DOWN, Shade.BARE), kind = PieceKind.SECTION)
}

/** The number on each hex and the robber, and the desert only while the robber is there or may go there. */
private fun CatanState.numbers() = land.filter { it in island.numbers || it == robber || phase == Phase.Robbing }.map { hex ->
    val middle = hex.middle
    val pieces = listOfNotNull(island.numbers[hex]?.let(::numbered), robberToken.takeIf { hex == robber })

    PileView(Piles.number(hex), island.numbers[hex]?.toString() ?: Terrain.DESERT.title, PileLayout.SPREAD, pieces, cell(middle.first, middle.second, 12), kind = PieceKind.TOKEN)
}

/** A harbor token on each harbor of the frame, but on the beginner map, which trades what is printed there. */
private fun CatanState.harbors() = if (island.isPrinted) emptyList() else island.harbors.map { (side, resource) ->
    val hex = land.first { side in it.sides }.middle
    val coast = side.middle

    PileView(Piles.harbor(side), "Harbor", PileLayout.STACK, listOf(harbor(resource)), cell(hex.first + 1.7 * (coast.first - hex.first), hex.second + 1.7 * (coast.second - hex.second), 14), kind = PieceKind.TOKEN)
}

/** Only where something stands or the mover may build now, so that every seat sees the same. */
private fun CatanState.corners(reach: Set<PileId>): List<PileView> {
    val aimed = (phase as? Phase.Placing)?.aimed

    return allCorners.filter { it in buildings || Piles.corner(it) in reach }.map { corner ->
        val building = buildings[corner]?.let { piece(color(it.seat), if (it.isCity) Build.CITY else Build.SETTLEMENT) }
        val ghost = piece(color(turn), Build.SETTLEMENT).takeIf { corner == aimed }

        PileView(Piles.corner(corner), "Corner", PileLayout.STACK, listOfNotNull(building ?: ghost), cell(corner.x.toDouble(), corner.y.toDouble(), 12), kind = PieceKind.TOKEN, faded = if (ghost != null) setOf(0) else emptySet())
    }
}

private fun CatanState.sides(reach: Set<PileId>) = allSides.filter { it in roads || Piles.side(it) in reach }.map { side ->
    val middle = side.middle
    val road = roads[side]?.let { piece(color(it), Build.ROAD, turnOf(side)) }

    PileView(
        Piles.side(side), "Side", PileLayout.STACK, listOfNotNull(road), cell(middle.first, middle.second, 16), kind = PieceKind.TOKEN,
        turned = if (road == null) mapOf(Build.ROAD.ordinal to piece(color(turn), Build.ROAD, turnOf(side))) else emptyMap(),
    )
}

/** The bank's five stacks, the development cards yet to be bought, what the mover asks for, and the Longest Road and Largest Army while nobody has them. */
private fun CatanState.bank(): List<PileView> {
    val stacks = Resource.entries.mapIndexed { at, resource -> PileView(Piles.stack(resource), resource.word, PileLayout.STACK, List(bank(resource)) { PrintedCard(resource.print) }, bare(4 + 22 * at, 172, 20, 28)) }
    val special = listOf(Piles.longest to Print.LONGEST_ROAD.takeIf { longest == null }, Piles.largest to Print.LARGEST_ARMY.takeIf { largest == null })

    return stacks + listOf(
        PileView(Piles.deck, "Development cards", PileLayout.STACK, List(deck.size) { null }, bare(114, 172, 20, 28), deck = Deck.DEVELOPMENT),
        PileView(Piles.ask, "Asked for", PileLayout.SPREAD, trade.asked.map { PrintedCard(it.print) }, bare(136, 172, 40, 28)),
    ) + special.mapIndexed { at, (id, card) -> PileView(id, card?.word.orEmpty(), PileLayout.STACK, listOfNotNull(card?.let(::PrintedCard)), bare(40 + 22 * at, 202, 20, 28), deck = Deck.DEVELOPMENT) }
}

/** On the board's table, but for the roll for who starts, which each seat rolls in front of it. Dice yet to be rolled are blank, and count no rolls. */
private fun CatanState.dicePiles(): List<PileView> = if (phase is Phase.Opening) emptyList() else listOf(
    PileView(Piles.dice, "Dice", PileLayout.SPREAD, showing(dice), bare(4, 206, 24, 12), kind = PieceKind.DIE, rolls = dice.map { rolls }),
)

private fun showing(faces: List<Int>) = listOf(Dye.YELLOW, Dye.RED).mapIndexed { at, dye -> OddDie(DieShape.LARGE, dye, faces.getOrNull(at)?.toString().orEmpty()) }

private fun CatanState.seat(seat: Seat, viewer: Seat): List<PileView> {
    val isSeen = seat == viewer || winner != null
    val opening = (phase as? Phase.Opening)?.let { phase ->
        PileView(Piles.dice(seat), "Roll", PileLayout.ROW, showing(phase.faces[seat.index]), kind = PieceKind.DIE, rolls = phase.faces[seat.index].map { phase.times[seat.index] })
    }
    val played = List(knights[seat.index]) { Print.KNIGHT } + listOfNotNull(
        (phase as? Phase.Progress)?.card?.takeIf { seat == turn },
        Print.LONGEST_ROAD.takeIf { longest == seat },
        Print.LARGEST_ARMY.takeIf { largest == seat },
    )
    val fresh = if (seat == viewer && seat == turn) (heldBy(seat).size - bought until heldBy(seat).size).toSet() else emptySet()

    return listOfNotNull(opening) + listOf(
        PileView(Piles.hand(seat), "Hand", PileLayout.SPREAD, hand(seat).map { if (isSeen) PrintedCard(it.print) else null }),
        PileView(Piles.held(seat), "Development cards", PileLayout.ROW, heldBy(seat).map { if (isSeen) PrintedCard(it) else null }, deck = Deck.DEVELOPMENT, faded = fresh),
        PileView(Piles.played(seat), "Played", PileLayout.ROW, played.map(::PrintedCard), deck = Deck.DEVELOPMENT),
        PileView(Piles.supply(seat), "Pieces", PileLayout.SUPPLY, listOf(Build.ROAD, Build.SETTLEMENT, Build.CITY).map { piece(color(seat), it) }, kind = PieceKind.TOKEN),
        PileView(Piles.setOut(seat), "Set out", PileLayout.ROW, setOutBy(seat).map { PrintedCard(it.print) }, PilePlace.InMiddle),
    )
}

private fun CatanState.notice(): Notice? = winner?.let { Notice("wins with ${points(it)} points", it) } ?: notice

/** Points that everyone can see, and once the game is over all of them, what each has left to build, and who would take the trade offered. */
private fun CatanState.facts(): List<Fact> = seats.flatMap { seat ->
    val left = "${left(seat, Build.ROAD)} roads, ${left(seat, Build.SETTLEMENT)} settlements, ${left(seat, Build.CITY)} cities"

    listOfNotNull(
        Fact("Points", "${if (winner != null) points(seat) else publicPoints(seat)}", setOf(seat)),
        Fact("Left", left, setOf(seat)),
        Fact("Accepts", seats = setOf(seat)).takeIf { seat in trade.accepted },
    )
}

private fun CatanState.ask(viewer: Seat): String {
    if (winner != null) return ""
    if (phase is Phase.Opening) return if (viewer in phase.rolling) "Roll for who starts" else ""
    if (phase is Phase.Discarding) return phase.owed[viewer]?.let { "Give back $it ${if (it == 1) "card" else "cards"}" }.orEmpty()
    if (viewer != turn) return if (phase == Phase.Playing && mayAccept(viewer)) "Accept the trade, or say no in the chat" else ""

    return when (phase) {
        is Phase.Placing -> when {
            phase.settlement != null -> "Place a road beside it"
            phase.aimed != null -> "Touch it again to place it there"
            else -> "Place a settlement"
        }
        Phase.Playing -> if (hasRolled) "" else "Roll the dice"
        Phase.Robbing -> "Move the robber"
        is Phase.Stealing -> "Choose whom to take a card from"
        is Phase.RoadBuilding -> if (phase.left == 1) "Build a free road" else "Build ${phase.left} free roads"
        is Phase.YearOfPlenty -> if (phase.left == 1) "Take a card from the bank" else "Take ${phase.left} cards from the bank"
        Phase.Monopoly -> "Name a resource to take from everyone"
        else -> ""
    }
}
