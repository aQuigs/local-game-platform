package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.bare
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/** So many cells of a board that half the breadth of a hex takes, from a side to the one across from it, and a quarter of its length from corner to corner. */
private const val HALF = 14
private const val QUARTER = 8

internal const val CARD_WIDE = 20
private const val CARD_TALL = 28

/** How wide the place of a token is, of a road, settlement or city, and of a ship, which their pictures fill as printed, a number token two thirds of it. */
internal const val TOKEN = 14
private const val PIECE = 12
private const val SHIP = 14

private val Hex.middle get() = Vector(across.toDouble(), 3.0 * down)
private val Side.middle get() = Vector(ends.sumOf { it.x } / 2.0, ends.sumOf { it.y } / 2.0)

/**
 * The frame of a map as it is [printed], around an island that is turned so many [quarters] clockwise from how the rules have it, with its middle hex at
 * [middle]. On the bare table around it and in the two rows under it lie the bank's cards, with what the mover asks for, and the viewing seat's own, with
 * what it gives.
 */
internal abstract class Frame(val printed: PrintedBoard, private val middle: Vector, private val quarters: Int, private val tiles: TokenSheet) {
    protected val bank = printed.rows - 2 * (CARD_TALL + 2)
    private val own = printed.rows - CARD_TALL - 2

    val specials = listOf(2, printed.columns - CARD_WIDE - 2).map { bare(it, 2, CARD_WIDE, CARD_TALL) }
    val dice = bare(printed.columns - 26, bank - 17, 24, 12)
    val asked = bare(136, bank, printed.columns - 138, CARD_TALL)
    val held = bare(2, own, 60, CARD_TALL)
    val played = bare(64, own, 60, CARD_TALL)
    val given = bare(126, own, printed.columns - 128, CARD_TALL)
    abstract val pieces: PilePlace.Cell
    abstract val stone: PilePlace.Cell

    /** The place of a card there. */
    fun inBank(column: Int) = bare(column, bank, CARD_WIDE, CARD_TALL)

    /** A token over each harbor, for what it trades. */
    abstract fun harbors(island: Island): List<PileView>

    fun tile(hex: Hex, terrain: Terrain): PileView {
        val (columns, rows) = listOf(2 * HALF, 4 * QUARTER).run { if (quarters % 2 == 0) this else reversed() }

        return PileView(Piles.tile(hex), terrain.title, PileLayout.STACK, listOf(Token(tiles.picture(terrain.ordinal), terrain.title)), cell(at(hex.middle), columns, rows, Shade.BARE), kind = PieceKind.SECTION)
    }

    fun number(hex: Hex) = cell(at(hex.middle), TOKEN)

    /** A cell below its corner, for the walls of a building to be over that and not its roof, as from above. */
    fun building(corner: Corner) = cell(at(corner) + Vector(0.0, 1.0), PIECE)

    /** Sticking out from under a building. */
    fun chits(corner: Corner) = cell(at(corner) + Vector(3.0, 5.0), PIECE)

    fun road(side: Side) = cell(at(side.middle), PIECE)

    /** Beyond the side that its hull lies along, for its sail. */
    fun ship(side: Side) = cell(at(side.middle) + Vector(0.0, -SAIL).spun(shipTurn(side) * PI / 180), SHIP)

    /** How far a road on [side] is turned clockwise from level. */
    fun roadTurn(side: Side): Int = side.ends.map(::at).let { (one, other) -> turn(other - one) }.mod(180)

    /** Likewise a ship, with its sail up. */
    fun shipTurn(side: Side): Int = roadTurn(side).let { if (it > 90) it - 180 else it }

    private fun at(corner: Corner) = at(Vector(corner.x.toDouble(), corner.y.toDouble()))

    /** What is so many half breadths of a hex right of the middle one and quarter lengths below it, by the rules. */
    protected fun at(place: Vector) = middle + Vector(HALF * place.x, QUARTER * place.y).turned(quarters)

    protected fun turn(way: Vector) = (atan2(way.y, way.x) * 180 / PI).roundToInt()

    protected fun cell(middle: Vector, columns: Int, rows: Int = columns, shade: Shade = Shade.SPACE) =
        PilePlace.Cell((middle.x - columns / 2.0).roundToInt(), (middle.y - rows / 2.0).roundToInt(), shade, columns, rows)

    protected fun harbor(side: Side, tokens: List<Token>, place: PilePlace.Cell) = PileView(Piles.harbor(side), "Harbor", PileLayout.STACK, tokens, place, kind = PieceKind.TOKEN)

    companion object {
        /** How far from its hull the middle of a ship's picture is. */
        private const val SAIL = 3.7

        fun of(scenario: Scenario, players: Int): Frame = if (scenario.isAtSea) SEAS.getValue(scenario.chart(players).widest) else ISLANDS.getValue(Box.of(players))
    }
}

/**
 * A ship printed on the frame: its middle, in half breadths and quarter lengths of a hex from the middle of the side its harbor is on, how far it is
 * turned clockwise from upright, and whether it is drawn the other way round.
 */
private class Ship(val x: Double, val y: Double, val turn: Int, val isOver: Boolean = false)

/** A frame with the harbors printed on it, and a ship for each in turn, around an island whose hexes have a corner at the top. */
private class IslandFrame(printed: PrintedBoard, middle: Vector, private val ships: List<Ship>) : Frame(printed, middle, quarters = 0, TokenSheet.CATANTILES) {
    override val pieces = bare(2, bank - 43, CARD_WIDE, 40)
    override val stone = PilePlace.Cell(printed.columns - 26, bank - 43, Shade.SPACE, 24, 24)

    /** Each lies over the ship printed there, a cell wider or taller where that puts its middle nearer, to hide that one. */
    override fun harbors(island: Island) = island.harbors.entries.zip(ships) { (side, resource), ship ->
        fun wide(at: Double) = listOf(TOKEN, TOKEN + 1).minBy { cells -> abs((at - cells / 2.0).roundToInt() + cells / 2.0 - at) }
        val middle = at(side.middle + Vector(ship.x, ship.y))

        harbor(side, listOf(trading(resource, ship.turn, ship.isOver)), cell(middle, wide(middle.x), wide(middle.y)))
    }
}

/** The frame of a map at sea so many hexes [tall], as its book prints it: with a side of each hex at the top, for a phone to have the most room for them, and harbors that are tokens of their own. */
private class SeaFrame(printed: PrintedBoard, tall: Int) : Frame(printed, Vector(printed.columns / 2.0, SHORE + HALF * (2 * ((tall - 1) / 2) + 1.0)), quarters = 1, TokenSheet.SEAFARERTILES) {
    override val pieces = bare(2, bank - 18, 60, 16)
    override val stone = PilePlace.Cell(printed.columns - 48, bank - 22, Shade.SPACE, 20, 20)

    /** Each lies on the sea with its piers to the coast, and the ship on it upright. */
    override fun harbors(island: Island) = island.harbors.map { (side, resource) ->
        val land = side.hexes.first(island.land::contains)
        val out = at(side.middle) - at(land.middle)

        harbor(side, listOf(Token(TokenSheet.SEAFARERTOKENS.picture(HARBOR), "Harbor", turn(out) + 90), trading(resource)), cell(at(side.middle) + out * (PIERS / out.length), HARBOR_WIDE))
    }

    private companion object {
        /** The rows above the highest hexes. */
        const val SHORE = 10

        /** Where on its sheet the token is, how wide its place is, and how far its middle is from the coast. */
        const val HARBOR = 7
        const val HARBOR_WIDE = 17
        const val PIERS = 7.0
    }
}

private val SHIPS = listOf(
    Ship(-0.32, -1.04, 176, isOver = true), Ship(0.45, -1.35, 180), Ship(0.49, -1.0, -120), Ship(0.69, -0.04, -64, isOver = true), Ship(0.47, 1.32, -60),
    Ship(0.29, 1.21, 0), Ship(-0.34, 1.07, 60), Ship(-0.95, -0.07, 56, isOver = true), Ship(-0.66, -0.32, 116, isOver = true),
)

private val ISLANDS = mapOf(
    Box.BASE to IslandFrame(PrintedBoard.CATAN, Vector(94.0, 81.0), SHIPS),
    // The larger frame has the same ones but for a piece more on two of its sides
    Box.EXTENDED to IslandFrame(PrintedBoard.CATAN_LARGE, Vector(94.0, 105.0), SHIPS.take(5) + Ship(0.84, -0.02, -60) + SHIPS.subList(5, 8) + Ship(-0.8, 0.07, 60) + SHIPS.last()),
)

private val SEAS = listOf(PrintedBoard.SEA_7, PrintedBoard.SEA_8, PrintedBoard.SEA_9, PrintedBoard.SEA_10, PrintedBoard.SEA_11).withIndex().associate { (at, printed) -> 7 + at to SeaFrame(printed, tall = 7 + at) }
