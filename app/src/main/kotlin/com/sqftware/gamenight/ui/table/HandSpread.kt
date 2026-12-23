package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Cards in a hand lie this much of a card apart: at most, where there is room, and at least, before they scroll. */
internal val OVERLAP = PEEK..0.75f

/** Cards that are all face lie side by side where they can. */
internal val SIDE_BY_SIDE = PEEK..1.06f

/** Those that are moved along the hand cannot scroll under the finger that does so. */
internal val HANDLED = 0f..OVERLAP.endInclusive

/** Backs, which there is nothing to read on, lie as close as they have to. */
internal val FANNED = 0f..PEEK

/** How much of a card packed at a side shows, in card widths: its edge. */
private const val EDGE = 0.035f

/** How many edges show at a side. More would leave less room for the cards that are spread. */
private const val EDGES = 6

/** How wide the cards are in a hand of [count] across [width]: as wide as leaves them all spread, or so far [apart], within these bounds. */
fun handCard(count: Int, width: Dp, smallest: Dp, largest: Dp, apart: Float = OVERLAP.start): Dp = min(largest, max(smallest, width / (1 + apart * (count - 1))))

/**
 * Where a hand of [count] cards, each [card] wide, lies across a screen [width] wide. Too many to fit are spread in its
 * middle and packed at each side that more of them lie on, where only the outermost show an edge, so that a longer hand
 * leaves as many spread. Each lies [overlap] of a card from the next.
 */
data class HandSpread(private val count: Int, private val card: Float, private val width: Float, private val overlap: ClosedFloatingPointRange<Float> = OVERLAP) {
    private val reach = max(width - card, 0f)
    private val step = (reach / max(count - 1, 1)).coerceIn(card * overlap.start, card * overlap.endInclusive)
    private val slack = reach - step * (count - 1)
    private val edge = min(card * EDGE, reach / (EDGES * 3))

    /** Less than a pixel is only rounding. */
    val maxScroll: Float = if (slack < -1) -slack else 0f

    /** Where the left edge of the card at [index] is, once scrolled by [scroll]. */
    fun x(index: Int, scroll: Float): Float = if (maxScroll > 0) flat(index, scroll).coerceIn(packed(index)) else flat(index, scroll)

    /** Whether neither the card at [index] nor the one that lies over it is packed. */
    fun isSpread(index: Int, scroll: Float): Boolean = listOf(index, min(index + 1, count - 1)).all { abs(x(it, scroll) - flat(it, scroll)) <= 1 }

    /** The scroll that leaves the card at [index] spread: as near as it comes to the middle of where neither it nor the next is packed. */
    fun scrollTo(index: Int): Float {
        val middle = (packed(index).start + packed(index + 1).endInclusive - step) / 2

        return (flat(index, 0f) - middle).coerceIn(0f, maxScroll)
    }

    private fun flat(index: Int, scroll: Float) = max(slack, 0f) / 2 + index * step - scroll

    /** How far left and right the card at [index] goes, with those before and after it packed against the sides. */
    private fun packed(index: Int) = min(index, EDGES) * edge..reach - min(count - 1 - index, EDGES) * edge
}
