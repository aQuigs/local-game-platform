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

/** As much of a squared-up pile, which is touched as one thing: enough for a finger. */
private const val STACK_PEEK = 0.7f

/** A space that a line is not broken at. */
private const val UNBROKEN = '\u00A0'

/** A hand whose cards are not seen is drawn as at most this many backs. */
private const val FAN = 3

/** A heap shows this many cards: enough to see four of a kind coming. */
private const val HEAP = 4

/** More seats than this across the table take two rows. */
private const val ABREAST = 4

/** A pile where it lies, under any that lies [over] it. A pile [fanned] is a hand whose cards this device may not see. */
data class Spot(val pile: PileView, val over: PileView? = null, val fanned: Boolean = false, private val order: HandOrder = HandOrder.RANK) {
    val held: Boolean get() = pile.isHand
    val stacked: Boolean get() = pile.layout == PileLayout.STACK
    val heaped: Boolean get() = pile.isHeap

    /** The positions of the cards that are drawn, in order. A hand is in [order], whatever order its cards came in. */
    val shown: List<Int> = when {
        stacked -> pile.cards.indices.toList().takeLast(1)
        pile.layout == PileLayout.HEAP -> pile.cards.indices.toList().takeLast(HEAP)
        fanned -> pile.cards.indices.take(FAN)
        held -> pile.cards.indices.sortedWith(compareBy(order.comparator) { pile.cards[it] })
        else -> pile.cards.indices.toList()
    }

    /** How many cards lie side by side in it, of which the first is so wide: a hand lies as one, and so does a heap, however few it holds yet. */
    val places: Int = if (held || heaped) 1 else maxOf(shown.size, over?.cards?.size ?: 0, 1)
    val firstInCards: Float = 1 + PEEK * ((if (held) FAN else if (heaped) HEAP else 1) - 1)

    /** An empty pile at a seat is a place to see. In the middle of the table there is just nothing there. */
    val vacant: Boolean get() = pile.cards.isEmpty() && pile.place == PilePlace.InMiddle

    val named: Boolean get() = pile.isNamed

    /** How much of it shows from under the pile [over] it, in card widths. */
    val peek: Float get() = if (stacked) STACK_PEEK else PEEK

    val heightInCards: Float = if (over == null) CARD_ASPECT else CARD_ASPECT + peek
}

/** Piles side by side. Those [joined] lie as one row, each as far from the last as the cards within it are, which may lie [clear] of each other. */
class Line(val spots: List<Spot>, private val joined: Boolean, private val clear: Boolean) {
    private val laid = spots.filterNot { it.vacant }
    private val places = laid.sumOf { it.places }
    private val steps = maxOf(places - if (joined) 1 else laid.size, 0)
    private val apart = if (joined) 0 else laid.size - 1
    private val fixed = if (joined) 1f else laid.sum { it.firstInCards }

    /** The widest cards that fit [room], either as far apart as they may lie or overlapping as far as they may. */
    fun widest(room: Dp, overlapping: Boolean): Dp = when {
        overlapping -> (room - Gap * apart) / (fixed + PEEK * steps)
        clear -> (room - Gap * (apart + steps)) / (fixed + steps)
        else -> (room - Gap * apart) / (fixed + OVERLAP.endInclusive * steps)
    }

    /** How far from card to card within a row, where there is [room]. */
    fun step(room: Dp, card: Dp): Dp = if (steps == 0) card + Gap else min(if (clear) card + Gap else card * OVERLAP.endInclusive, (room - Gap * apart - card * fixed) / steps)

    /** How much of a squared-up pile shows from under the next. */
    fun showing(step: Dp, card: Dp): Dp = if (joined) min(step, card) else card

    fun between(step: Dp, card: Dp): Dp = if (joined) step - card else Gap
}

/** Piles that lie together: a seat's, or with no [seat] everyone's. One [turned] is read from across the table. */
data class Group(val seat: SeatUi?, val spots: List<Spot>, val joined: Boolean = false, val turned: Boolean = false) {
    fun inLines(count: Int, clear: Boolean): List<Line> = spots.chunked(maxOf(ceil(spots.size / count.toFloat()).toInt(), 1)).map { Line(it, joined, clear) }
}

/** Which piles lie where, as seen from the first seat played on this device: that seat is near, and the others far, in turn. */
class TablePlan(view: TableView, seats: List<SeatUi>, order: HandOrder = HandOrder.RANK) {
    private val piles = view.piles.filter { it.layout != PileLayout.ASIDE }
    private val covers = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { it.pile to pile } }.toMap()

    val near: SeatUi = seats.firstOrNull { it.here } ?: seats.first()
    private val far = seats.dropWhile { it != near }.drop(1) + seats.takeWhile { it != near }

    val hand: Spot? = piles.firstOrNull { it.id.seat == near.seat && it.isHand }?.let { Spot(it, order = order) }

    // Cards in the middle are what everyone plays to, so they are larger than those that only lie at a seat
    private val abreast = if (far.size > ABREAST) (far.size + 1) / 2 else far.size
    val farTable = farRow(far.take(abreast))

    /** A second row of them, if there are too many for one. */
    val farSecond: Strip? = far.drop(abreast).takeIf { it.isNotEmpty() }?.let(::farRow)
    val farMiddle = Strip(far.map { group(it, PilePlace.InMiddle) })
    val shared = Strip(listOf(Group(seat = null, spots(seat = null) { it.place !is PilePlace.Over })))
    val nearMiddle = Strip(listOf(group(near, PilePlace.InMiddle)))
    val nearTable = Strip(listOf(group(near, PilePlace.AtSeat)), scale = if (hand?.shown.isNullOrEmpty()) 1f else 1 / NEARER)
    val strips: List<Strip> = listOfNotNull(farTable, farSecond, farMiddle, shared, nearMiddle, nearTable).filterNot { it.isBare }
    val aside: List<PileView> = view.piles.filter { it.layout == PileLayout.ASIDE }

    /** The widest that cards in the middle can be if [strips] are to fit [height], all told. */
    fun middleCard(width: Dp, height: Dp, name: Dp, strips: List<Strip> = this.strips): Dp =
        generateSequence(TableCard) { it - 1.dp }.first { card -> card <= 1.dp || strips.fold(0.dp) { sum, strip -> sum + strip.height(width, name, card) } <= height }

    private fun farRow(seats: List<SeatUi>) = Strip(seats.map { group(it, PilePlace.AtSeat) }, scale = 1 / NEARER)

    private fun group(seat: SeatUi, place: PilePlace): Group {
        val spots = spots(seat.seat) { it.place == place && it != hand?.pile }.map { spot -> spot.copy(fanned = !seat.here && spot.held && spot.pile.cards.all { it == null }) }

        return Group(seat, spots, joined = place == PilePlace.InMiddle, turned = seat.here && seat != near)
    }

    private fun spots(seat: Seat?, lies: (PileView) -> Boolean) = piles.filter { it.id.seat == seat && lies(it) }.map { Spot(it, covers[it.id]) }
}

/** Whether the seat played here is drawn beside the table, as on a phone on its side, where under it would leave the table no height. */
fun isBeside(width: Dp, height: Dp): Boolean = width > height && height < 480.dp

/** What the table keeps that is [seat]'s, or with no seat the whole table's, as words that take a new line only between one fact and the next. */
fun TableView.factsOf(seat: Seat?): String =
    facts.filter { if (seat == null) it.seats.isEmpty() else seat in it.seats }.joinToString("$UNBROKEN· ") { "${it.label} ${it.value}".trim().replace(' ', UNBROKEN) }

/** Whether the table shows what it is called. */
val PileView.isNamed: Boolean get() = (layout == PileLayout.STACK || isHeap) && label.isNotEmpty()

/** Whether it has room of its own for a heap. In the middle, in front of a seat, it lies in a row with that seat's other cards. */
private val PileView.isHeap get() = layout == PileLayout.HEAP && place != PilePlace.InMiddle

/** How a card at [position] of a heap happens to lie, in degrees, the same each time it is drawn. */
fun PileView.tilt(position: Int): Float = if (layout == PileLayout.HEAP) position * 7 % 17 - 8f else 0f

private val PileView.isHand get() = layout == PileLayout.SPREAD && id.seat != null

data class Fit(val lines: Int, val card: Dp)

/** [groups] side by side across the table, in cards of one size: at the widest, [scale] times that of a card in the middle. */
class Strip(val groups: List<Group>, private val scale: Float = 1f) {
    private val laid = groups.filter { it.spots.isNotEmpty() }
    val isBare: Boolean get() = laid.isEmpty()

    // Beside other piles, one whose cards lay clear of each other would look like several. Those joined look like one as it is
    private val clear = laid.sumOf { if (it.joined) 1 else it.spots.size } <= 1

    // In order of preference: far from each other, and on few lines
    private val ways = listOf(false, true).flatMap { overlapping -> (1..(laid.maxOfOrNull { it.spots.size } ?: 0)).map { Way(it, overlapping) } }

    /** The room each group has. */
    fun room(width: Dp): Dp = (width - Gap * 2 * (groups.size - 1)) / groups.size

    fun lines(group: Group, count: Int): List<Line> = group.inLines(count, clear)

    /** What leaves its cards widest if names are [name] high. They overlap before they shrink. */
    fun fit(width: Dp, height: Dp, name: Dp, middle: Dp): Fit =
        ways.map { Fit(it.lines, minOf(it.across(room(width)), it.down(height, name), middle * scale).coerceAtLeast(1.dp)) }.maxBy { it.card }

    /** The least height that leaves its cards as wide as they can be. */
    fun height(width: Dp, name: Dp, middle: Dp): Dp =
        ways.map { way -> min(way.across(room(width)), middle * scale).let { it to way.height(it, name) } }.sortedBy { it.second }.maxBy { it.first }.second

    private inner class Way(val lines: Int, private val overlapping: Boolean) {
        private val groups = laid.map { lines(it, lines) }

        fun across(room: Dp): Dp = groups.minOf { lines -> lines.minOf { it.widest(room, overlapping) } }

        fun down(height: Dp, name: Dp): Dp = groups.minOf { (height - it.words(name)) / it.heightInCards }

        fun height(card: Dp, name: Dp): Dp = groups.maxOf { it.words(name) + card * it.heightInCards }
    }

    private fun List<Line>.words(name: Dp) = Gap * (size - 1) + name * count { line -> line.spots.any { it.named } }

    private val List<Line>.heightInCards get() = sum { line -> line.spots.maxOf { it.heightInCards } }
}

private fun <T> List<T>.sum(of: (T) -> Float): Float = fold(0f) { sum, each -> sum + of(each) }
