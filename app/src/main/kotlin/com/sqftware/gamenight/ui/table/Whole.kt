package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Snapshot

/** How a pile is drawn as one thing: how tall, in its widths, in how much of the height there is, and what it looks like, to the [TableUi] and the touches of those at it. */
internal class Whole(val aspect: Float, val share: Float = 1f, val draw: @Composable (PileView, TableUi, Touches, Modifier) -> Unit)

internal val PileView.isWhole: Boolean get() = layout != PileLayout.ASIDE && kind in setOf(PieceKind.PEG, PieceKind.PAPER, PieceKind.PAD, PieceKind.LETTER_DIE, PieceKind.POND, PieceKind.TUBE, PieceKind.TRAY)

/** Whether what is in a pile of these moves many times a second, so that it is drawn by itself from the newest snapshot, in all the height there is. */
internal val PieceKind.isLive: Boolean get() = this == PieceKind.POND || this == PieceKind.TUBE

/** How long what is in one takes to get to where it is now, which is as long as until it is somewhere else. */
internal const val GLIDE_MILLIS = 66

/** This pile as the [newest] snapshot has it. */
internal fun PileView.latest(newest: State<Snapshot?>?): PileView = newest?.value?.view?.piles?.firstOrNull { it.id == id } ?: this

/** How [all] the piles that are drawn whole share a place so wide and at most so high: side by side where it is much wider than high, or else one over another. */
internal class Wholes(all: List<PileView>, private val width: Dp, high: Dp) {
    // The first of them has the others with it
    private val pads = pads(all.count { it.kind == PieceKind.PAD }, isWide = width > high * 1.2f)
    private val piles = all.distinctBy { if (it.kind == PieceKind.PAD) it.kind else it.id }

    private val PileView.whole: Whole get() = when (kind) {
        PieceKind.PEG -> PegBoard
        PieceKind.LETTER_DIE -> LetterTray
        PieceKind.POND -> PondBoard
        PieceKind.TUBE -> TubeBoard
        PieceKind.PAD -> pads
        PieceKind.TRAY -> TrayBehind
        else -> if (pieces.any { it is Gallows }) GallowsSheet else WordSheet
    }

    private val areAbreast = piles.size > 1 && width > high * 1.4f
    private val room = (high - Gap * piles.size).coerceAtLeast(0.dp)
    private val heights = if (areAbreast) listOf(min(width * 0.6f * piles.first().whole.aspect, room)) else piles.map { pile -> pile.whole.run { min(width * aspect, room * share) } }

    /** With a gap after each. */
    val height: Dp = heights.fold(0.dp) { sum, each -> sum + each + Gap }

    @Composable
    fun Draw(ui: TableUi, touches: Touches, modifier: Modifier = Modifier) {
        @Composable
        fun Each(pile: PileView, modifier: Modifier) = pile.whole.draw(pile, ui, touches, modifier)

        if (areAbreast) {
            Row(modifier.width(width).height(heights.first()), Arrangement.spacedBy(Gap)) {
                Each(piles.first(), Modifier.fillMaxHeight().aspectRatio(1 / piles.first().whole.aspect))
                for (pile in piles.drop(1)) Each(pile, Modifier.fillMaxHeight().weight(1f))
            }
        } else {
            Column(modifier, Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                for ((pile, high) in piles.zip(heights)) Each(pile, Modifier.height(high).aspectRatio(1 / pile.whole.aspect))
            }
        }
    }
}
