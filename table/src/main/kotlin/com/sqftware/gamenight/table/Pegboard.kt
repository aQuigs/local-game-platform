package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/** The board that each side pegs its points on, in a game to [target], from hole to hole along a track of its own. Of its two [pegs], the farther is at its score. */
@Serializable
data class Pegboard(val target: Int, val pegs: Map<Set<Seat>, List<Int>>) {
    /** With a track for each of so many [players], or for each two of four. */
    constructor(target: Int, players: Int) : this(target, (if (players == 4) partners else seats(players).map(::setOf)).associateWith { listOf(-1, 0) })

    val scores: Scores get() = pegs.mapValues { it.value.max() }

    /** With so many [points] more for the side of [seat], up to the last hole: the peg behind jumps over the one ahead. */
    fun pegging(seat: Seat, points: Int): Pegboard {
        val (side, holes) = pegs.entries.first { seat in it.key }
        val ahead = minOf(holes.max() + points, target)

        return if (points == 0) this else copy(pegs = pegs + (side to holes.map { if (it == holes.min()) ahead else it }))
    }

    /** A shorter game starts farther along, to end in the last hole too. */
    fun view(): PileView = PileView(PILE, "Board", PileLayout.ROW, pegs.values.flatMapIndexed { track, holes -> holes.map { Peg(track, it + Peg.LAST - target) } }, kind = PieceKind.PEG)

    /** The score of each side, by the color of its track. */
    fun facts(): List<Fact> = scores.entries.mapIndexed { track, (side, score) -> Fact(TRACKS[track], "$score", side) }

    companion object {
        private val PILE = PileId("board")

        private val TRACKS = listOf("Red", "Blue", "Green")

        fun peg(points: Int): Move.Say = Move.Say("Peg $points", listOf(PILE))
    }
}
