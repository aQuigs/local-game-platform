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
import kotlin.math.abs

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

    fun copy() = Racks().also { it.kept = kept }
}

/**
 * These places, now that the hand is [hand]: what is new comes last, and while its player [isLaying] some of it, what has left keeps its place, to be taken
 * back. Of several alike, those that were [played] have left, and those that are back come after the rest in the hand. One with many new at once has been
 * dealt, and is as it came. The page's `rack.js` has it the same.
 */
fun List<RackPlace>.holding(hand: List<Piece?>, isLaying: Boolean = false, played: (position: Int) -> Boolean = { false }): List<RackPlace> {
    val new = hand.count { piece -> none { it.piece == piece } }
    val kept = if (new > 0 && new == hand.size || new > maxOf(1, hand.size / 3)) emptyList() else this

    val positions = kept.indices.groupBy { kept[it].piece }.flatMap { (piece, places) ->
        val alike = hand.indices.filter { hand[it] == piece }
        val (there, away) = places.partition { kept[it].position != null }
        val staying = there.sortedBy { played(checkNotNull(kept[it].position)) }.take(alike.size).sortedBy { kept[it].position }

        (staying + away).zip(alike)
    }.toMap()
    val all = kept.mapIndexed { place, each -> each.copy(position = positions[place]) } + (hand.indices - positions.values.toSet()).map { RackPlace(hand[it], it) }

    return if (isLaying) all else all.filter { it.position != null }
}

/** How far it is from anywhere in this. */
private fun Rect.away(point: Offset) = (point - Offset(point.x.coerceIn(left, right), point.y.coerceIn(top, bottom))).getDistance()

/** How far up a piece is dragged to be raised, in heights of it. */
private const val RAISED_BY = 0.2f

/**
 * The whole table as it is [drawn], with the [hand] and whatever else pieces are dragged [from], and those they go [to]. What is dropped on none of these is
 * for [elsewhere]. The pieces of a hand on a rack, or one that is handled, can be moved about it, and [onArrange] is told where to, and which of them were
 * raised as they were moved. Along what [isScrolled], a finger only scrolls that, and while the table [isCovered] it reaches nothing.
 */
class TableGround(
    private val hand: Spot?,
    private val from: List<PileView>,
    private val to: List<PileView>,
    private val elsewhere: PileId?,
    private val touches: Map<PileId, Touch>,
    private val drawn: Drawn,
    private val isCovered: () -> Boolean,
    private val isScrolled: (PileId) -> Boolean,
    private val onArrange: (positions: List<Int>, raised: List<Int>) -> Unit,
) : DragGround {
    private val isArranged = hand != null && (hand.isKept || hand.handling != null)
    private val held = hand?.run { shown.map { PiecePlace(pile.id, it) } }.orEmpty()

    /** Over a board, whose cells are smaller than a finger, if there is room for that under it. */
    override val lift: Offset by lazy {
        val board = to.filter { it.place is PilePlace.Cell }.mapNotNull { drawn.piles[it.id]?.box?.bottom }.maxOrNull() ?: Float.MAX_VALUE
        val under = (hand?.let { drawn.piles[it.pile.id] }?.box?.bottom ?: 0f) - board

        Offset(0f, -under.coerceIn(0f, held.firstNotNullOfOrNull { drawn[it] }?.high ?: 0f))
    }

    private val Offset.inRoot get() = this + drawn.corner

    private val places get() = held + from.flatMap { pile -> pile.pieces.indices.map { PiecePlace(pile.id, it) } }

    override fun pieceAt(at: Offset): PiecePlace? = places.lastOrNull { !isCovered() && drawn[it]?.contains(at.inRoot) == true }

    override fun nearest(at: Offset, wanted: (PiecePlace) -> Boolean): PiecePlace? = places.filter(wanted).minByOrNull { drawn[it]?.box?.away(at.inRoot) ?: Float.MAX_VALUE }

    override fun isDraggedOff(piece: PiecePlace, by: Offset): Boolean = !isScrolled(piece.pile) || abs(by.y) > abs(by.x)

    override fun apart(pile: PileId): Float = if (!isArranged && (if (pile == hand?.pile?.id) !hand.isAllFace else from.any { it.id == pile && it.kind.isCard })) PEEK else 1f

    override fun pileAt(at: Offset, from: PiecePlace, by: Offset): PileId? {
        val point = at.inRoot
        // A slip is no drag
        if (drawn[from]?.contains(point) == true) return from.pile

        if (from in held && !isArranged) {
            // Back among the rest, by where it is seen rather than the finger under it
            if (held.any { drawn[it]?.contains(point + lift) == true }) return null
        } else if (hand != null) {
            // Or a little over it, by a hand that was only to move along it
            val rack = drawn.piles[hand.pile.id]?.box
            val over = held.firstNotNullOfOrNull { drawn[it] }?.takeIf { isArranged }?.run { high / 2 } ?: 0f
            if (rack != null && point.x in rack.left..rack.right && point.y > rack.top - over) return hand.pile.id
        }

        // A chain among others goes on from its last piece, and has no place of its own
        val lies = to.mapNotNull { pile -> (if (pile.isAmongOthers) drawn[PiecePlace(pile.id, pile.pieces.lastIndex)] else drawn.piles[pile.id])?.let { pile.id to it } }.toMap()
        fun far(pile: PileId) = lies.getValue(pile).box.run { away(point + lift) / height }
        // Those that lie over each other by their middles
        val near = lies.keys.filter { far(it) < NEAR }.sortedWith(compareBy(::far, { (lies.getValue(it).middle - point - lift).getDistance() }))

        // Between two, it is for the one it can join
        return near.firstOrNull(touches::takesPick) ?: near.firstOrNull() ?: elsewhere ?: hand?.pile?.id?.takeIf { if (from in held) hand.handling != null else hand.isKept }
    }

    override fun inOrder(pile: PileId, positions: Set<Int>): List<Int> = if (pile == hand?.pile?.id) hand.shown.filter(positions::contains) else positions.sorted()

    override fun canArrange(piece: PiecePlace): Boolean = isArranged && piece in held

    /** To the place that the one that was dragged is nearest to. */
    override fun arrange(positions: List<Int>, held: Int, by: Offset) {
        val (moved, others) = this.held.partition { it.position in positions }
        val dragged = this.held.firstOrNull { it.position == held } ?: return
        val was = drawn[dragged] ?: return
        val nearest = this.held.indices.minBy { place -> drawn[this.held[place]]?.let { abs(it.middle.x - was.middle.x - by.x) } ?: Float.MAX_VALUE }
        val index = (nearest - moved.indexOf(dragged)).coerceAtLeast(0)

        onArrange((others.take(index) + moved + others.drop(index)).map { it.position }, positions.takeIf { by.y - lift.y < -was.high * RAISED_BY }.orEmpty())
    }
}
