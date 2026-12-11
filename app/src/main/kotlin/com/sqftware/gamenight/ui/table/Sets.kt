package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.ui.pieces.look

/** How wide a piece of a set may be. */
private val Widths = listOf(44, 38, 33, 29, 25, 22, 19, 16).map { it.dp }

/** Between two sets, in widths of a piece. */
private const val APART = 0.4f

/** How much of a piece shows, at least, in a set too long for its line, where each lies on the last. */
private const val SHOWS = 0.8f

/** Rows of pieces that touch, in [lines] from the left of so much [room], each [piece] wide. */
class SetsPlan(val piece: Dp, val lines: List<List<PileView>>, private val room: DpSize) {
    private val across get() = room.width / piece
    private val fits get() = (piece * lines.flatten().first().kind.look.aspect + Gap) * lines.size - Gap <= room.height && lines.all { it.length(across) <= across }

    fun width(set: PileView): Dp = piece * set.length(across)

    companion object {
        /**
         * With pieces as wide as leave them room, or else the narrowest. Where the sets lay as [before], they change as little as can be: they are laid out
         * anew only for want of room, and with wider pieces only for much wider ones.
         */
        fun of(sets: List<PileView>, room: DpSize, before: SetsPlan? = null): SetsPlan {
            val last = before?.takeIf { it.room.width == room.width && sets.any { set -> set.pieces.isNotEmpty() } }
            val hardlyWider = Widths.getOrNull(Widths.indexOf(last?.piece) - 1)
            val plans = (Widths - setOfNotNull(hardlyWider)).flatMap { piece ->
                listOfNotNull(last?.lines?.takeIf { piece == last.piece }, emptyList()).map { SetsPlan(piece, inLines(sets, room.width / piece, it), room) }
            }

            return plans.firstOrNull { it.fits } ?: plans.last()
        }

        /** As many to a line as it has room [across] for, in widths of a piece, each in the line it was in [before], if it can be, and then the longest first, which fill lines best. */
        private fun inLines(sets: List<PileView>, across: Float, before: List<List<PileView>>): List<List<PileView>> {
            fun List<PileView>.takes(set: PileView) = (this + set).length(across) <= across
            val lines = before.mapTo(mutableListOf()) { line -> line.mapNotNull { was -> sets.firstOrNull { it.id == was.id } }.fold(mutableListOf<PileView>()) { stay, set -> stay.apply { if (takes(set)) add(set) } } }

            for (set in (sets - lines.flatten().toSet()).sortedByDescending { it.pieces.size }) (lines.firstOrNull { it.takes(set) } ?: mutableListOf<PileView>().also(lines::add)).add(set)

            return lines.dropLastWhile { it.isEmpty() }
        }

        private fun List<PileView>.length(across: Float): Float = map { it.length(across) }.sum() + APART * (size - 1)

        private fun PileView.length(across: Float): Float = maxOf(1 + SHOWS * (pieces.size - 1), minOf(across, pieces.size.toFloat()), 1f)
    }
}

/** All the sets on the table, for anyone to add to. */
@Composable
fun Sets(sets: List<PileView>, touches: Map<PileId, Touch>, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.TopStart) {
    val last = remember { arrayOfNulls<SetsPlan>(1) }
    val room = DpSize(maxWidth, maxHeight)
    val plan = remember(sets, room) { SetsPlan.of(sets, room, last[0]).also { last[0] = it } }
    val piece = plan.piece

    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        for (line in plan.lines) {
            Row(Modifier.height(piece * sets.first().kind.look.aspect), horizontalArrangement = Arrangement.spacedBy(piece * APART)) {
                for (set in line) {
                    val width = plan.width(set)
                    val room = Modifier.size(width, piece * set.kind.look.aspect)
                    val step = (width - piece) / set.pieces.lastIndex.coerceAtLeast(1)

                    PilePieces(set, set.pieces.indices.toList(), owner = null, touches[set.id], piece, room.slot(set, piece), countedIn = null, at = { Offset((step * it).toPx(), 0f) })
                }
            }
        }
    }
}
