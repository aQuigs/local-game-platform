package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat

/** How far from a pile something is still dropped on it, in heights of a piece. */
private const val NEAR = 0.37f

/** A place on a rack for a [piece], which is at that [position] of the hand unless it has been laid. */
data class RackPlace(val piece: Piece?, val position: Int?)

/** The order that each seat played here keeps its hand in on a rack. A hidden hand tells nothing of it. */
class Racks {
    private var kept by mutableStateOf(emptyMap<Seat, List<RackPlace>>())

    operator fun get(seat: Seat): List<RackPlace> = kept[seat].orEmpty()

    operator fun set(seat: Seat, places: List<RackPlace>) {
        if (places.isEmpty() || places.any { it.piece != null }) kept += seat to places
    }

    fun clear() {
        kept = emptyMap()
    }
}

/**
 * These places, now that the hand is [hand]: what is new comes last, and while its player [isLaying] some of it, what has left keeps its place, to be taken
 * back. Of several alike, those that were [played] have left, and those that are back come after the rest in the hand. One with many new at once has been
 * dealt, and is as it came, unless it [refills] as it is played. The page's `rack.js` has it the same.
 */
fun List<RackPlace>.holding(hand: List<Piece?>, isLaying: Boolean = false, refills: Boolean = false, played: (position: Int) -> Boolean = { false }): List<RackPlace> {
    val new = hand.count { piece -> none { it.piece == piece } }
    val kept = if (new > 0 && new == hand.size || !refills && new > maxOf(1, hand.size / 3)) emptyList() else this

    val positions = kept.indices.groupBy { kept[it].piece }.flatMap { (piece, places) ->
        val alike = hand.indices.filter { hand[it] == piece }
        val (there, away) = places.partition { kept[it].position != null }
        val staying = there.sortedBy { played(checkNotNull(kept[it].position)) }.take(alike.size).sortedBy { kept[it].position }

        (staying + away).zip(alike)
    }.toMap()
    val all = kept.mapIndexed { place, each -> each.copy(position = positions[place]) } + (hand.indices - positions.values.toSet()).map { RackPlace(hand[it], it) }

    return if (isLaying) all else all.filter { it.position != null }
}

/** A [hand] on a rack, about which its pieces can be moved, and the [others] they go to, as they are [drawn]. What is dropped on none of those is for [elsewhere]. */
class RackGround(
    private val hand: Spot,
    private val others: List<PileView>,
    private val elsewhere: PileId?,
    private val touches: Map<PileId, Touch>,
    private val drawn: Drawn,
    private val onArrange: (positions: List<Int>) -> Unit,
) : DragGround {
    private val held = hand.shown.map { PiecePlace(hand.pile.id, it) }

    /** Over a board, whose cells are smaller than a finger, if there is room for that under it. */
    override val lift: Offset by lazy {
        val board = others.filter { it.place is PilePlace.Cell }.mapNotNull { drawn.piles[it.id]?.box?.bottom }.maxOrNull() ?: Float.MAX_VALUE
        val under = (drawn.piles[hand.pile.id]?.box?.bottom ?: 0f) - board

        Offset(0f, -under.coerceIn(0f, held.firstNotNullOfOrNull { drawn[it] }?.high ?: 0f))
    }

    private val Offset.inRoot get() = this + drawn.corner

    private fun Rect.distanceTo(at: Offset) = (at - Offset(at.x.coerceIn(left, right), at.y.coerceIn(top, bottom))).getDistance()

    override fun pieceAt(at: Offset): PiecePlace? =
        (held + others.flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }).lastOrNull { drawn[it]?.box?.contains(at.inRoot) == true }

    override fun pileAt(at: Offset, from: PiecePlace, by: Offset): PileId? {
        val point = at.inRoot
        // A slip is no drag
        if (drawn[from]?.box?.contains(point) == true) return from.pile

        // Or a little over it, by a hand that was only to move along it
        val rack = drawn.piles[hand.pile.id]?.box
        val over = held.firstNotNullOfOrNull { drawn[it] }?.run { high / 2 } ?: 0f
        if (rack != null && point.x in rack.left..rack.right && point.y > rack.top - over) return hand.pile.id

        // A chain among others goes on from its last piece, and has no place of its own
        val lies = others.mapNotNull { pile -> (if (pile.isAmongOthers) drawn[PiecePlace(pile.id, pile.pieces.lastIndex)] else drawn.piles[pile.id])?.let { pile.id to it } }.toMap()
        fun far(pile: PileId) = lies.getValue(pile).box.run { distanceTo(point + lift) / height }
        // Those that lie over each other by their middles
        val near = lies.keys.filter { far(it) < NEAR }.sortedWith(compareBy(::far, { (lies.getValue(it).middle - point - lift).getDistance() }))

        // Between two, it is for the one it can join
        return near.firstOrNull { touches[it] is Touch.Whole } ?: near.firstOrNull() ?: elsewhere ?: hand.pile.id.takeIf { from !in held }
    }

    override fun inOrder(pile: PileId, positions: Set<Int>): List<Int> = if (pile == hand.pile.id) hand.shown.filter(positions::contains) else positions.sorted()

    override fun canArrange(piece: PiecePlace): Boolean = piece in held

    override fun arrange(positions: List<Int>, at: Offset) {
        val (moved, others) = held.partition { it.position in positions }
        val (nearest, lie) = others.mapNotNull { place -> drawn[place]?.let { place to it } }.minByOrNull { (_, lie) -> (lie.middle - at.inRoot).getDistance() } ?: return
        val index = others.indexOf(nearest) + if (at.inRoot.x > lie.middle.x) 1 else 0

        onArrange((others.take(index) + moved + others.drop(index)).map { it.position })
    }
}
