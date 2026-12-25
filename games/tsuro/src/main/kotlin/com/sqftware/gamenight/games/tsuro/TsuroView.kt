package com.sqftware.gamenight.games.tsuro

import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Foot
import com.sqftware.gamenight.table.Pawns
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.glide
import com.sqftware.gamenight.table.lastWord
import kotlin.math.hypot
import kotlin.time.Duration

// Of the board, in its cells
private const val SQUARE = 36
private const val MARGIN = 14
private const val UNDER = 2 * MARGIN + SIZE * SQUARE + 4

private const val STONE = 16

/** Where the first of those waits that are yet to be set. */
private const val STANDING = 58

/** How far below the end of a path the foot of a stone on it is, for it to stand on that. */
private const val FOOT = 3.0

/** How far a stone goes past the edge, and aside for another that it runs into. */
private const val PAST = 10
private const val ASIDE = 5

private val STONES = Pawns(PrintedBoard.TSURO, TokenSheet.TSUROSTONES, STONE, spots = emptyList())

private val COLORS = listOf("White", "Blue", "Yellow", "Black", "Green", "Red", "Gray", "Orange")
private val STONE_TOKENS = COLORS.mapIndexed { index, color -> Token(TokenSheet.TSUROSTONES.picture(index), "$color stone") }

private val BACK = Token(TokenSheet.TSUROTILES.picture(Tile.COUNT), "Tile")
internal val DRAGON = Token(TokenSheet.TSUROTILES.picture(Tile.COUNT + 1), "Dragon tile")

internal fun stoneOf(seat: Seat) = STONE_TOKENS[seat.index]

internal val Tile.token get() = Token(TokenSheet.TSUROTILES.picture(number), "Tile", turn = degrees, back = BACK)

private val Square.top get() = MARGIN + (SIZE - 1 - row) * SQUARE
private val Square.left get() = MARGIN + column * SQUARE

internal val Square.place get() = bare(left, top, SQUARE, SQUARE)

internal val Spot.id get() = PileId("${square.name} $end")

/** Where it is on the board. */
private val Spot.point: Foot get() {
    val along = SQUARE / 3.0 * (1 + end % 2)
    val (x, y) = when (end.side) {
        Side.TOP -> along to 0.0
        Side.RIGHT -> SQUARE.toDouble() to along
        Side.BOTTOM -> SQUARE - along to SQUARE.toDouble()
        Side.LEFT -> 0.0 to SQUARE - along
    }

    return square.left + x to square.top + y
}

/** So far on from it into its square, as a path sets out straight across the side it is on. */
private fun Spot.inward(far: Double): Foot = point.let { (x, y) -> x - end.side.across * far to y + end.side.up * far }

/** The path from this spot to [other] on the same tile, bent as those on its picture are, at each of these [parts] of the way. */
private fun Spot.path(other: Spot, parts: List<Double> = listOf(0.25, 0.5, 0.75)): List<Foot> {
    val (from, to) = point to other.point
    val far = hypot(to.first - from.first, to.second - from.second) * 0.45
    val (setsOut, comesIn) = inward(far) to other.inward(far)

    fun mixed(part: Double, of: (Foot) -> Double) = (1 - part).let { rest ->
        rest * rest * rest * of(from) + 3 * rest * rest * part * of(setsOut) + 3 * rest * part * part * of(comesIn) + part * part * part * of(to)
    }

    return parts.map { part -> mixed(part) { it.first } to mixed(part) { it.second } }
}

/** All that its stone comes by, from where it stood to where it ends up: past the edge, or halfway to another that it runs into, on the side it came from. */
private val Walk.way: List<Foot> get() {
    val all = listOf(spots.first().point) + spots.zipWithNext().flatMap { (from, to) -> from.path(to.beyond) + to.point }

    return when (ending) {
        Ending.OPEN -> all
        Ending.EDGE -> all + spots.last().inward(PAST.toDouble())
        Ending.MET -> all.take(all.size / 2 + 1).let { way -> way.dropLast(1) + way.last().let { (x, y) -> x + (if (isFromLeft(all)) -ASIDE else ASIDE) to y } }
    }
}

private fun isFromLeft(way: List<Foot>) = compareValuesBy(way.first(), way.last(), { it.first }, { it.second }) < 0

private fun Foot.standing() = STONES.place(first to second + FOOT)

/** How long it is seen to. */
internal val Walk.takes: Duration get() = way.map { it.standing() }.let { way -> glide(way.first(), way.drop(1).dropLast(1), way.last()) }

/** Each stone in the place that it stands in, which is another once it goes, for it to be seen to go there. */
private fun TsuroState.standing(): List<PileView> {
    val walks = (phase as? Phase.Walking)?.walks.orEmpty().mapValues { (_, walk) -> walk.way }
    val spots = stones + (phase as? Phase.Walking)?.walks.orEmpty().mapValues { (_, walk) -> walk.spots.last() }

    return spots.map { (seat, spot) ->
        val way = walks[seat] ?: listOf(spot.point)

        spot.standing(way.last(), stoneOf(seat)).copy(via = way.drop(1).dropLast(1).map { it.standing() })
    }
}

/** Every mark, with the stone that is set on it, and then those that are yet to be, on the table under the board. */
private fun TsuroState.setting(): List<PileView> {
    val set = stones.entries.associate { (seat, mark) -> mark to stoneOf(seat) }

    return MARKS.map { it.standing(stone = set[it]) } + (seats - stones.keys).map { seat ->
        // Between the pile and the dragon, for the board to stay where it is as they go
        PileView(Tsuro.stone(seat), "Stone", PileLayout.STACK, listOf(stoneOf(seat)), bare(STANDING + STONE * seat.index, UNDER + (SQUARE - STONE) / 2, STONE, STONE), kind = PieceKind.TOKEN)
    }
}

private fun Spot.standing(foot: Foot = point, stone: Token? = null) =
    PileView(id, if (stone == null) "Mark" else "Stone", PileLayout.STACK, listOfNotNull(stone), foot.standing().run { if (stone == null) copy(shade = Shade.GRID) else this }, kind = PieceKind.TOKEN)

internal fun TsuroState.seenBy(viewer: Seat): TableView {
    val isMine = viewer == turn
    // The dragon lies in place of the tile that its holder could not draw, last, for the others to stay where they are
    val inHands = seats.associateWith { seat -> hands[seat.index].map { if (seat == viewer) Tile(it).token else BACK } + listOfNotNull(DRAGON.takeIf { seat == dragon }) }
        .filter { (seat, held) -> seat == viewer || held.isNotEmpty() }
        .map { (seat, held) -> PileView(Tsuro.hand(seat), "Hand", PileLayout.SPREAD, held, kind = PieceKind.SQUARE_TILE) }
    val tiles = laid.map { (square, tile) -> square.lying(tile) }

    val open = when (phase) {
        Phase.Laying -> if (isMine) listOf(stones.getValue(turn).square.lying(null)) else emptyList()
        is Phase.Swapping -> listOf(PileView(Tsuro.theirs, "Their tiles", PileLayout.SPREAD, phase.theirs.map { if (isMine) Tile(it).token else BACK }, bare(MARGIN + SQUARE + 6, UNDER, 4 * SQUARE - 12, SQUARE), kind = PieceKind.SQUARE_TILE))
        else -> emptyList()
    }

    return TableView(
        inHands + tiles + open + (if (phase == Phase.Setting) setting() else standing()) + beside(),
        outcome(this)?.lastWord() ?: said,
        seats.map { seat -> Fact(if (out.any { seat in it }) "Out" else COLORS[seat.index], seats = setOf(seat)) } + Fact("Draw pile", "${pile.size}"),
        ask = when (phase) {
            Phase.Setting -> "Set your stone on a mark"
            is Phase.Swapping -> "Swap tiles for theirs, or keep yours"
            else -> "Lay a tile"
        },
        board = PrintedBoard.TSURO,
    )
}

private fun outcome(state: TsuroState) = Tsuro.outcome(state)

internal fun Square.lying(tile: Tile?) = PileView(pile, "Square", PileLayout.STACK, listOfNotNull(tile?.token), place, kind = PieceKind.SQUARE_TILE)

/** The draw pile, and the dragon tile while nobody has it, on the table under the board. */
private fun TsuroState.beside(): List<PileView> {
    fun under(column: Int) = bare(column, UNDER, SQUARE, SQUARE)
    val waiting = PileView(Tsuro.dragon, "Dragon tile", PileLayout.STACK, listOf(DRAGON), under(MARGIN + (SIZE - 1) * SQUARE), kind = PieceKind.SQUARE_TILE)

    return listOfNotNull(
        PileView(Tsuro.pile, "Draw pile", PileLayout.STACK, pile.map { BACK }, under(MARGIN), kind = PieceKind.SQUARE_TILE),
        waiting.takeIf { dragon == null && hands.size >= Tsuro.DRAGONS_FROM },
    )
}
