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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

/** So many cells of a board that half the breadth of a hex takes, from a side to the one across from it, and a quarter of its length from corner to corner. */
private const val HALF = 14
private const val QUARTER = 8

/** How wide the place of a token is, of a road, settlement or city, and of a ship, which their pictures fill as printed, a number token two thirds of it. */
internal const val TOKEN = 14
private const val PIECE = 12
private const val SHIP = 14
private const val WALL = 16
private const val METROPOLIS = 16

private val Hex.middle get() = Vector(across.toDouble(), 3.0 * down)
private val Side.middle get() = Vector(ends.sumOf { it.x } / 2.0, ends.sumOf { it.y } / 2.0)

/**
 * The frame of a map as it is [printed], around an island that is turned so many [quarters] clockwise from how the rules have it, with its middle hex at
 * [middle] and a picture of each on the sheet of [tiles], in a place so large. The rest lies around it, each in its place.
 */
internal abstract class Frame(val printed: PrintedBoard, places: Places, private val middle: Vector, private val quarters: Int, private val tiles: TokenSheet, private val tile: Pair<Int, Int>) : Places by places {
    /** A token over each harbor, for what it trades, or for one on [side] that is yet to be placed, where it would lie. */
    abstract fun harbor(island: Island, side: Side, resource: Resource?): PileView

    /** With the picture of its [terrain] where it has none of its [own]. */
    fun tile(hex: Hex, terrain: Terrain, own: Token?) =
        PileView(Piles.tile(hex), terrain.title, PileLayout.STACK, listOf(own ?: Token(tiles.picture(terrain.ordinal), terrain.title)), cell(at(hex.middle), tile.first, tile.second, Shade.BARE), kind = PieceKind.SECTION)

    /** In the middle of its hex, or where there are two, to the left or the right of it, or [below] what else may be there. */
    fun number(hex: Hex, beside: Int = 0, below: Boolean = false) = cell(at(hex.middle) + Vector(beside * APART, if (below) APART else 0.0), TOKEN)

    /** For three barbarians side by side, over a number that lies below. */
    fun horde(hex: Hex) = cell(at(hex.middle) + Vector(0.0, -APART), HORDE_WIDE, HORDE_TALL)

    /** For what stands on a path, or so [many] side by side, over a road there, and clear of as many on the next path. */
    fun path(side: Side, many: Int = 1) = cell(at(side.middle) + Vector(0.0, 3.0), if (many > 1) ABREAST else TOKEN, TOKEN)

    /** For what may come to a path, where it would stand, and under it once it does. */
    fun next(side: Side) = path(side).run { copy(row = row - 1) }

    /** For so many [wagons] at a corner or on a plaza, a little [toward] the middle of a hex if that keeps them clear of what else is there. */
    fun stop(corner: Corner, wagons: Int, toward: Hex?) = cell(toward?.let { toward(corner, it, ASIDE) } ?: at(corner), if (wagons > 1) STOPS else STOP, STOP)

    /** A cell below its corner, for the walls of a building to be over that and not its roof, as from above. A knight has the same. */
    fun building(corner: Corner) = cell(at(corner) + Vector(0.0, 1.0), PIECE)

    /** Sticking out from behind a building, which lies over it for being lower on the board. */
    fun chits(corner: Corner) = cell(at(corner) + Vector(3.0, -3.0), PIECE)

    /** For a harbor to be put on the coast, around any road there. */
    fun quay(side: Side) = cell(at(side.middle), TOKEN)

    /** For a point on the coast, or a card. */
    fun gift(side: Side, isCard: Boolean = false) = if (isCard) cell(at(side.middle), GIFT_WIDE, GIFT_TALL) else cell(at(side.middle), PIECE)

    /** On the corner itself, with its cloth beside it on the land, high enough for a ship on the coast under it to leave that in sight. */
    fun village(corner: Corner) = cell(at(corner), TOKEN)

    fun cloth(corner: Corner, land: Set<Hex>) = cell(toward(corner, corner.hexes.first(land::contains), CLOTH) + Vector(0.0, -CLOTH_UP), PIECE)

    /** How far the fishing ground at a corner of the coast is turned clockwise from one that lies above its own. */
    fun turn(island: Island, notch: Corner): Int = turn(at(notch.hexes.single { it !in island.land }.middle) - at(notch)) + 90

    /** For one turned so far, with its tip at that corner, and for the number on it. */
    fun ground(notch: Corner, turn: Int) = cell(at(notch) + Vector(0.0, -9.5).turnedBy(turn), GROUND)

    fun groundNumber(notch: Corner, turn: Int) = cell(at(notch) + Vector(6.3, -8.3).turnedBy(turn), DISC)

    private fun Vector.turnedBy(degrees: Int) = spun(degrees * PI / 180)

    /** What marks a corner of the map. */
    fun mark(corner: Corner) = cell(at(corner), PIECE)

    /** For a road, or for a ship beyond the side that its hull lies along, for its sail, which on the outermost of the sea has to stay on the board. */
    fun route(side: Side, build: Build) = if (build == Build.ROAD) cell(at(side.middle), PIECE) else cell(at(side.middle) + Vector(0.0, -SAIL).turnedBy(turn(side, build)), SHIP)
        .run { copy(column = column.coerceIn(0, printed.columns - columns), row = row.coerceIn(0, printed.rows - rows)) }

    /** For a ship along a [side], or so [many] side by side. */
    fun berth(side: Side, many: Int) = cell(at(side.middle), if (many > 1) STOPS else SHIP, SHIP)

    /** For those that have landed on a hex, over its number. */
    fun crews(hex: Hex) = cell(at(hex.middle) + Vector(0.0, -APART), STOPS, STOP)

    /** For what a village gives, beside those that have stayed there, over the sign at its foot. */
    fun spices(hex: Hex) = cell(at(hex.middle) + Vector(-6.0, -4.0), TOKEN)

    fun friends(hex: Hex) = cell(at(hex.middle) + Vector(5.0, -3.0), FRIENDS, STOP)

    /** On the side itself, along which its sail lies. */
    fun warship(side: Side) = cell(at(side.middle), SHIP)

    /** Under a city, a little wider than that. */
    fun wall(corner: Corner) = cell(at(corner) + Vector(0.0, 1.0), WALL)

    /** Around a city, higher than that. */
    fun metropolis(corner: Corner) = cell(at(corner) + Vector(0.0, -2.0), METROPOLIS)

    /** Beside the number of a land. */
    fun merchant(hex: Hex) = cell(at(hex.middle) + Vector(8.0, -3.0), PIECE)

    /** How far a road on [side] is turned clockwise from level, and a ship with its sail up. */
    fun turn(side: Side, build: Build): Int = side.ends.map(::at).let { (one, other) -> turn(other - one) }.mod(180).let { if (build == Build.SHIP && it > 90) it - 180 else it }

    private fun at(corner: Corner) = at(Vector(corner.x.toDouble(), corner.y.toDouble()))

    /** So [far] from a corner to the middle of a hex. */
    private fun toward(corner: Corner, hex: Hex, far: Double) = at(corner).let { it + (at(hex.middle) - it).to(far) }

    /** What is so many half breadths of a hex right of the middle one and quarter lengths below it, by the rules. */
    protected fun at(place: Vector) = middle + Vector(HALF * place.x, QUARTER * place.y).turned(quarters)

    protected fun turn(way: Vector) = (atan2(way.y, way.x) * 180 / PI).roundToInt()

    protected fun cell(middle: Vector, columns: Int, rows: Int = columns, shade: Shade = Shade.SPACE) =
        PilePlace.Cell((middle.x - columns / 2.0).roundToInt(), (middle.y - rows / 2.0).roundToInt(), shade, columns, rows)

    protected fun harbor(side: Side, tokens: List<Token>, place: PilePlace.Cell) = PileView(Piles.harbor(side), "Harbor", PileLayout.STACK, tokens, place, kind = PieceKind.TOKEN)

    companion object {
        /** How far from its hull the middle of a ship's picture is. */
        private const val SAIL = 3.7

        /** How far from its village the middle of its cloth is, and how far up from there. */
        private const val CLOTH = 10.0
        private const val CLOTH_UP = 4.0

        /** How far each of two numbers is from the middle of their hex. */
        private const val APART = 5.0

        private const val HORDE_WIDE = 26
        private const val HORDE_TALL = 13

        private const val STOP = 10
        private const val STOPS = 22
        private const val FRIENDS = 18
        private const val ABREAST = 16
        private const val ASIDE = 7.0

        private const val GROUND = 30
        private const val DISC = 9

        private const val GIFT_WIDE = 15
        private const val GIFT_TALL = 21

        /** For [island] with what its scenario has of its [own] beside it. */
        fun of(island: Island, own: Own): Frame = when (own) {
            is Wonders -> UNDER_CARDS
            is Realm -> KNIGHTLY
            is Fishery, is Rivers, is Invasion, is Wagons -> TALL
            is Explorers -> if (island.across > 7) OCEANS else SEAS
            else -> FRAMES
        }.getValue(island.widest)
    }
}

/**
 * A ship printed on the frame: its middle, in half breadths and quarter lengths of a hex from the middle of the side its harbor is on, how far it is
 * turned clockwise from upright, and whether it is drawn the other way round.
 */
private class Ship(val x: Double, val y: Double, val turn: Int, val isOver: Boolean = false)

/** A frame with the harbors printed on it, and a ship for each in turn, around an island whose hexes have a corner at the top. */
private class IslandFrame(printed: PrintedBoard, middle: Vector, private val ships: List<Ship>, places: Places) :
    Frame(printed, places, middle, quarters = 0, TokenSheet.CATANTILES, tile = 2 * HALF to 4 * QUARTER) {
    /** Each lies over the ship printed there, a cell wider or taller where that puts its middle nearer, to hide that one. */
    override fun harbor(island: Island, side: Side, resource: Resource?): PileView {
        val ship = ships[island.harbors.keys.indexOf(side)]
        fun wide(at: Double) = listOf(TOKEN, TOKEN + 1).minBy { cells -> abs((at - cells / 2.0).roundToInt() + cells / 2.0 - at) }
        val middle = at(side.middle + Vector(ship.x, ship.y))

        return harbor(side, listOf(trading(resource, ship.turn, ship.isOver)), cell(middle, wide(middle.x), wide(middle.y)))
    }
}

/**
 * The frame of a map at sea so many hexes [tall], as its book prints it, with so many rows of table [over] it: with a side of each hex at the top, for a
 * phone to have the most room for them, and harbors that are tokens of their own. Each hex is a little larger than its room, for no sea to show between two lands.
 */
private class SeaFrame(printed: PrintedBoard, tall: Int, over: Int = 0, places: Places = if (tall > UNDER) Beside(printed, over) else Under(printed, pieces = 60 to 16, stone = 48 to 22)) : Frame(
    printed, places,
    Vector(printed.columns / 2.0, over + SHORE + HALF * (2 * ((tall - 1) / 2) + 1.0)), quarters = 1, TokenSheet.SEAFARERTILES, tile = 4 * QUARTER + 2 to 2 * HALF + 2,
) {
    /** Each lies on the sea with its piers to the coast, and the ship on it upright. */
    override fun harbor(island: Island, side: Side, resource: Resource?): PileView {
        val land = side.hexes.first(island.land::contains)
        val out = at(side.middle) - at(land.middle)

        return harbor(side, listOf(Token(TokenSheet.SEAFARERTOKENS.picture(HARBOR), "Harbor", turn(out) + 90), trading(resource)), cell(at(side.middle) + out.to(PIERS), HARBOR_WIDE))
    }

    private companion object {
        /** The tallest that is no smaller on a phone for what lies under it. */
        const val UNDER = 8

        /** The rows above the highest hexes. */
        const val SHORE = 10

        /** Where on its sheet the token is, how wide its place is, and how far its middle is from the coast. */
        const val HARBOR = 7
        const val HARBOR_WIDE = 17
        const val PIERS = 6.6
    }
}

/** To explore, on maps so many hexes tall and 7 across, or 9. */
private val SEAS by lazy { (9..12).associateWith { tall -> PrintedBoard.valueOf("SEA_$tall").let { SeaFrame(it, tall, places = Offshore(it)) } } }
private val OCEANS by lazy { (11..13).associateWith { tall -> PrintedBoard.valueOf("OCEAN_$tall").let { SeaFrame(it, tall, places = Offshore(it)) } } }

private val SHIPS = listOf(
    Ship(-0.32, -1.04, 176, isOver = true), Ship(0.45, -1.35, 180), Ship(0.49, -1.0, -120), Ship(0.69, -0.04, -64, isOver = true), Ship(0.47, 1.32, -60),
    Ship(0.29, 1.21, 0), Ship(-0.34, 1.07, 60), Ship(-0.95, -0.07, 56, isOver = true), Ship(-0.66, -0.32, 116, isOver = true),
)

/** The larger frame has the same ones but for a piece more on two of its sides. */
private val MORE_SHIPS = SHIPS.take(5) + Ship(0.84, -0.02, -60) + SHIPS.subList(5, 8) + Ship(-0.8, 0.07, 60) + SHIPS.last()

/** The one around an island seven hexes wide has them elsewhere. */
private val TRADE_SHIPS = listOf(
    Ship(-0.24, -1.19, 182), Ship(0.31, -1.07, -129, isOver = true), Ship(0.90, -0.01, -121), Ship(0.74, 0.18, -60), Ship(0.17, 1.10, -4, isOver = true), Ship(0.35, 1.18, -1),
    Ship(-0.33, 1.04, 60), Ship(-0.93, -0.09, 56, isOver = true), Ship(-0.65, -0.01, 113, isOver = true), Ship(-0.41, -1.34, 121), Ship(-0.73, -0.06, 105, isOver = true),
)

private val MIDDLE = Vector(94.0, 81.0)
private val LARGE_MIDDLE = Vector(94.0, 105.0)

/** The first game's, with what lies around each, by how many hexes the widest row of its island has. */
private fun ashore(small: PrintedBoard, large: PrintedBoard, places: (PrintedBoard) -> Places): Map<Int, Frame> =
    mapOf(5 to IslandFrame(small, MIDDLE, SHIPS, places(small)), 6 to IslandFrame(large, LARGE_MIDDLE, MORE_SHIPS, places(large)))

private val FRAMES = ashore(PrintedBoard.CATAN, PrintedBoard.CATAN_LARGE) { Under(it) } + (7..11).associateWith { tall -> SeaFrame(PrintedBoard.valueOf("SEA_$tall"), tall) }

private val TALL = ashore(PrintedBoard.CATAN_TALL, PrintedBoard.CATAN_LARGE_TALL) { Under(it, between = true) } +
    (7 to PrintedBoard.CATAN_LARGEST_TALL.let { IslandFrame(it, Vector(122.0, 105.0), TRADE_SHIPS, Under(it, between = true)) })

private val KNIGHTLY = ashore(PrintedBoard.KNIGHTS, PrintedBoard.KNIGHTS_LARGE, ::UnderKnights)

/** How many rows the cards of wonders have over the maps that have any. */
internal val CARD_ROWS = mapOf(9 to 72, 11 to 58)

private val UNDER_CARDS = CARD_ROWS.mapValues { (tall, over) -> SeaFrame(PrintedBoard.valueOf("SEA_${tall}_CARDS"), tall, over) }
