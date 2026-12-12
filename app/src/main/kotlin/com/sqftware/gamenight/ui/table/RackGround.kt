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
import com.sqftware.gamenight.table.without

/** How far from a pile something is still dropped on it, in heights of a piece. */
private const val NEAR = 0.37f

/** The order that each seat played here keeps its hand in on a rack. A hidden hand tells nothing of it. */
class Racks {
    private var kept by mutableStateOf(emptyMap<Seat, List<Piece?>>())

    operator fun get(seat: Seat): List<Piece?> = kept[seat].orEmpty()

    operator fun set(seat: Seat, hand: List<Piece?>) {
        if (hand.isEmpty() || hand.any { it != null }) kept += seat to hand
    }

    fun clear() {
        kept = emptyMap()
    }
}

/** This order of a hand, now that it is shown as [hand]. While its player [isLaying] some of it, what has left keeps its place, to be taken back. */
fun List<Piece?>.keeping(hand: List<Piece?>, isLaying: Boolean): List<Piece?> = when {
    !isLaying || hand.isNotEmpty() && none(hand::contains) -> hand
    else -> this + hand.without(this)
}

/**
 * These positions of [hand] with those of its pieces that are [kept] in an order first, each of several alike in a place of its own. One with
 * many new at once has been dealt, and is as it came, unless it [refills] as it is played.
 */
fun List<Int>.arranged(kept: List<Piece?>, hand: List<Piece?>, refills: Boolean = false): List<Int> {
    if (!refills && hand.count { it !in kept } > maxOf(1, hand.size / 3)) return this

    val left = toMutableList()

    return kept.mapNotNull { piece -> left.firstOrNull { hand[it] == piece }?.also { left -= it } } + left
}

/** A [hand] on a rack, about which its pieces can be moved, and the [others] they go to, as they are [drawn]. What is dropped on none of those is for [elsewhere]. */
class RackGround(
    private val hand: Spot,
    private val others: List<PileView>,
    private val elsewhere: PileId?,
    private val touches: Map<PileId, Touch>,
    private val drawn: Drawn,
    private val onArrange: (List<Piece?>) -> Unit,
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

        onArrange((others.take(index) + moved + others.drop(index)).map { hand.pile.pieces[it.position] })
    }
}
