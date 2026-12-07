package com.sqftware.gamenight.ui.table

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import kotlin.math.ceil

/** Between any two things side by side, or one above the other. */
internal val Gap = 6.dp

/** How much of a card shows from under another, at the least, in card widths: its rank. */
internal const val PEEK = 0.36f

/** A hand whose cards are not seen is drawn as at most this many backs. */
private const val FAN = 3

/** A pile where it lies, under any that lies [over] it. A pile [fanned] is a hand whose cards this device may not see. */
data class Spot(val pile: PileView, val over: PileView? = null, val fanned: Boolean = false) {
    /** The positions of the cards that are drawn: all that a stack shows is its top. */
    val shown: List<Int> = when {
        pile.layout == PileLayout.STACK -> pile.cards.indices.toList().takeLast(1)
        fanned -> pile.cards.indices.take(FAN)
        else -> pile.cards.indices.toList()
    }

    /** How many cards lie side by side in it, of which the first is so wide: a fan lies as one. */
    val places: Int = if (fanned) 1 else maxOf(shown.size, over?.cards?.size ?: 0, 1)
    val firstInCards: Float = if (fanned) 1 + PEEK * (FAN - 1) else 1f

    /** An empty pile at a seat is a place to see. In the middle of the table there is just nothing there. */
    val vacant: Boolean get() = pile.cards.isEmpty() && pile.place == PilePlace.InMiddle

    val named: Boolean get() = pile.layout == PileLayout.STACK

    val heightInCards: Float = if (over == null) CARD_ASPECT else CARD_ASPECT + PEEK
}

/** Piles side by side. Those [joined] lie as one row, each as far from the last as the cards within it are. */
class Line(val spots: List<Spot>, private val joined: Boolean) {
    private val laid = spots.filterNot { it.vacant }
    private val places = laid.sumOf { it.places }
    private val steps = maxOf(places - if (joined) 1 else laid.size, 0)
    private val apart = if (joined) 0 else laid.size - 1
    private val fixed = if (joined) 1f else laid.sum { it.firstInCards }

    /** The widest cards that fit [room], either clear of each other or overlapping as far as they may. */
    fun widest(room: Dp, overlapping: Boolean): Dp =
        if (overlapping) (room - Gap * apart) / (fixed + PEEK * steps) else (room - Gap * (apart + steps)) / (fixed + steps)

    /** How far from card to card within a row, which is clear of the next where there is [room]. */
    fun step(room: Dp, card: Dp): Dp = if (steps == 0) card + Gap else min(card + Gap, (room - Gap * apart - card * fixed) / steps)

    fun between(step: Dp, card: Dp): Dp = if (joined) step - card else Gap
}

/** Piles that lie together: a seat's, or with no [seat] everyone's. One [turned] is read from across the table. */
data class Group(val seat: SeatUi?, val spots: List<Spot>, val joined: Boolean = false, val turned: Boolean = false) {
    fun inLines(count: Int): List<Line> = spots.chunked(maxOf(ceil(spots.size / count.toFloat()).toInt(), 1)).map { Line(it, joined) }
}

/** Which piles lie where, as seen from the first seat played on this device: that seat is near, and the others far, in turn. */
class TablePlan(view: TableView, seats: List<SeatUi>) {
    private val piles = view.piles.filter { it.layout != PileLayout.ASIDE }
    private val covers = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { it.pile to pile } }.toMap()

    val near: SeatUi = seats.firstOrNull { it.here } ?: seats.first()
    private val far = seats.dropWhile { it != near }.drop(1) + seats.takeWhile { it != near }

    val hand: PileView? = piles.firstOrNull { it.id.seat == near.seat && it.layout == PileLayout.SPREAD && it.place == PilePlace.AtSeat }
    val nearTable: Group = group(near, PilePlace.AtSeat)
    val nearMiddle: Group = group(near, PilePlace.InMiddle)
    val farTable: List<Group> = far.map { group(it, PilePlace.AtSeat) }
    val farMiddle: List<Group> = far.map { group(it, PilePlace.InMiddle) }
    val shared: Group = Group(seat = null, spots(seat = null) { it.place !is PilePlace.Over })
    val aside: List<PileView> = view.piles.filter { it.layout == PileLayout.ASIDE }

    private fun group(seat: SeatUi, place: PilePlace) =
        Group(seat, spots(seat.seat) { it.place == place && it != hand }.map { it.copy(fanned = !seat.here && it.pile.isHiddenHand) }, joined = place == PilePlace.InMiddle, turned = seat.here && seat != near)

    private fun spots(seat: Seat?, lies: (PileView) -> Boolean) = piles.filter { it.id.seat == seat && lies(it) }.map { Spot(it, covers[it.id]) }

    private val PileView.isHiddenHand get() = layout == PileLayout.SPREAD && cards.all { it == null }
}

data class Fit(val lines: Int, val card: Dp)

/**
 * The lines that leave the cards of these groups widest, up to [most], if each has a room of [width] by [height] and names
 * are [name] high. Cards overlap before they shrink.
 */
fun List<Group>.fit(width: Dp, height: Dp, name: Dp, most: Dp): Fit {
    fun widest(lines: List<Line>, overlapping: Boolean): Dp {
        val across = lines.minOf { it.widest(width, overlapping) }
        val down = (height - Gap * (lines.size - 1) - name * lines.count { line -> line.spots.any { it.named } }) / lines.sum { line -> line.spots.maxOf { it.heightInCards } }

        return minOf(across, down, most).coerceAtLeast(1.dp)
    }

    val laid = filter { it.spots.isNotEmpty() }
    val counts = 1..laid.maxOf { it.spots.size }

    // The first of the widest, so that cards lie clear of each other, on few lines, wherever that makes them no smaller
    return listOf(false, true).flatMap { overlapping -> counts.map { count -> Fit(count, laid.minOf { widest(it.inLines(count), overlapping) }) } }.maxBy { it.card }
}

private fun <T> List<T>.sum(of: (T) -> Float): Float = fold(0f) { sum, each -> sum + of(each) }
