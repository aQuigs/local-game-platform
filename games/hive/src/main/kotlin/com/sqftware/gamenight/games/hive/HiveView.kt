package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.seats
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.PairSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** How large a tile is, in cells of the board, and how far apart its rows are. */
private const val WIDE = 2
private const val TALL = 4
private const val ROW = 3

/** What a row of tiles yet to be placed takes, with a gap to the hive. */
private const val RESERVE = TALL + 1

/** Written as where it starts and ends. */
internal object Stretch : KSerializer<IntRange> {
    private val ends = PairSerializer(Int.serializer(), Int.serializer())
    override val descriptor = ends.descriptor

    override fun serialize(encoder: Encoder, value: IntRange) = ends.serialize(encoder, value.first to value.last)

    override fun deserialize(decoder: Decoder): IntRange = ends.deserialize(decoder).let { (first, last) -> first..last }
}

/** The part of the table in view, by how far [across] tiles in it are and how far [down], as [Hex] has them. */
@Serializable
data class Span(@Serializable(with = Stretch::class) val across: IntRange, @Serializable(with = Stretch::class) val down: IntRange) {
    val columns: Int get() = across.last - across.first + WIDE
    val rows: Int get() = (down.last - down.first) * ROW + TALL

    /** The same for as long as all of [swarm] fits in it with a place to spare around it, for the table to lie still. */
    fun showing(swarm: Swarm): Span = if (swarm.edge.all { it.across in across && it.down in down }) this else around(swarm)

    companion object {
        /** At least so far from one side to the other, which leaves room for one of every kind side by side. */
        private const val ACROSS = 14
        private const val DOWN = 4

        /** With all of [swarm] in the middle. */
        fun around(swarm: Swarm): Span {
            val places = swarm.edge.ifEmpty { setOf(Hex(0, 0)) }

            return Span(places.map { it.across }.middled(ACROSS), places.map { it.down }.middled(DOWN))
        }

        private fun List<Int>.middled(least: Int): IntRange {
            val spare = maxOf(0, least - (max() - min()))

            return min() - spare / 2..max() + (spare + 1) / 2
        }
    }
}

/** A tile as it is drawn: white ones first on the sheet, each kind in turn. */
internal fun Tile.token(white: Seat): Token {
    val (row, color) = if (owner == white) 0 to "white" else 1 to "black"

    return Token(TokenSheet.HIVETILES.picture(row * Bug.entries.size + bug.ordinal), "$color ${bug.word}")
}

internal fun HiveState.view(seat: Seat): TableView {
    val isTurned = seat != white
    val captured = seats(2).filter { swarm.around(it) == Hive.SIDES }.flatMap { swarm.queenOf(it)?.beside.orEmpty() }

    fun lies(hex: Hex): PilePlace.Cell {
        val (column, row) = hex.across - span.across.first to (hex.down - span.down.first) * ROW

        return if (isTurned) bare(span.columns - column - WIDE, RESERVE + span.rows - row - TALL, WIDE, TALL) else bare(column, RESERVE + row, WIDE, TALL)
    }

    val reserves = seats(2).map { owner ->
        val row = if (owner == seat) RESERVE + span.rows + 1 else 0
        val left = bugs.map { left(owner, it) }

        PileView(Hive.reserve(owner), "Reserve", PileLayout.SUPPLY, bugs.map { Tile(it, owner).token(white) }, bare(0, row, span.columns, TALL), kind = PieceKind.HEX_TILE, counts = left, faded = left.indices.filterTo(mutableSetOf()) { left[it] == 0 })
    }
    val places = (swarm.stacks.keys + swarm.edge.ifEmpty { swarm.spots(turn) }).associateWith(::lies).toList().sortedWith(compareBy({ (_, cell) -> cell.row }, { (_, cell) -> cell.column })).map { (hex, cell) ->
        val stack = swarm.stacks[hex].orEmpty()
        val glow = if (hex in captured) Glow.WON else Glow.MOVED.takeIf { hex == last && winners.isEmpty() }

        PileView(hex.pile, "", PileLayout.STACK, stack.map { it.token(white) }, cell, kind = PieceKind.HEX_TILE, glow = listOfNotNull(glow).associateBy { 0 })
    }
    val ask = if (seat == turn && placeable == listOf(Bug.QUEEN) && winners.isEmpty()) "Place your queen bee now" else ""

    return TableView(reserves + places, said, ask = ask)
}
