package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.cards.Card
import com.sqftware.gamenight.cards.Direction
import com.sqftware.gamenight.cards.PieceKind
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.cards.CARD_ASPECT
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sqrt

/** Between any two things side by side, or one above the other. */
internal val Gap = 6.dp

/** How much of a card shows from under another, at the least, in card widths: its rank. */
internal const val PEEK = 0.36f

/** As much of a squared-up pile, which is touched as one thing: enough for a finger. */
private const val STACK_PEEK = 0.7f

/** Piles around another are squeezed before their cards are narrower than this, but no shorter than so many cards. */
private val Readable = 40.dp
private const val SHORTEST = 3

/** A space that a line is not broken at. */
internal const val UNBROKEN = '\u00A0'

/** A hand whose cards are not seen is drawn as at most this many backs. */
private const val FAN = 3

/**
 * How far off its pile's middle each card of a heap lies, in card widths, and so on over again. As many show as there are,
 * which is enough to see four of a kind coming. They lie along a slant, so that the rank of each shows whichever is on top.
 */
private val LEANS = listOf(0.1f, -0.3f, 0.3f, -0.1f)

/** The room a heap takes, in card widths. */
internal val HeapSize = Size(1.9f, 2f)

/** More dice than this at one of several seats across the table lie in two rows, which are so far apart, in widths of a die. */
private const val DICE_ABREAST = 3
internal const val DICE_APART = 0.12f

/** More seats than this across the table take two rows. */
private const val ABREAST = 4

/** A pile where it lies, under any that lies [over] it and amid those [around] it. A pile [fanned] is a hand whose cards this device may not see. Dice lie in so many [rows]. */
data class Spot(
    val pile: PileView,
    val over: PileView? = null,
    val around: List<Spoke> = emptyList(),
    val fanned: Boolean = false,
    private val order: HandOrder = HandOrder.RANK,
    private val rows: Int = 1,
) {
    val isDice: Boolean get() = pile.kind == PieceKind.DIE
    val held: Boolean get() = pile.isHand
    val stacked: Boolean get() = pile.layout == PileLayout.STACK
    val heaped: Boolean get() = pile.layout == PileLayout.HEAP

    /** The positions of the cards that are drawn, in order. A hand is in [order], whatever order its cards came in. */
    val shown: List<Int> = when {
        stacked -> pile.cards.indices.toList().takeLast(1)
        heaped -> pile.cards.indices.toList().takeLast(LEANS.size)
        fanned -> pile.cards.indices.take(FAN)
        held -> pile.cards.indices.sortedWith(compareBy(order.comparator) { pile.cards[it] as? Card })
        else -> pile.cards.indices.toList()
    }

    /** How many cards lie side by side in it, or did before they left gaps, of which the first is so wide: a hand lies as one. */
    val places: Int = when {
        held || heaped -> 1
        isDice -> ((shown.size + rows - 1) / rows).coerceAtLeast(1)
        else -> maxOf(shown.size + pile.gaps.size, over?.run { cards.size + gaps.size } ?: 0, 1)
    }
    val firstInCards: Float = if (held) 1 + OVERLAP.start * (FAN - 1) else 1f

    /** An empty pile at a seat is a place to see. In the middle of the table there is just nothing there. */
    val vacant: Boolean get() = pile.cards.isEmpty() && pile.place == PilePlace.InMiddle

    /** Amid others there is no room for a name. */
    val named: Boolean get() = pile.isNamed && around.isEmpty()

    /** How much of it shows from under the pile [over] it, in card widths. */
    val peek: Float get() = if (stacked) STACK_PEEK else PEEK

    val widthInCards: Float get() = maxOf(firstInCards, bounds.width)
    val heightInCards: Float get() = if (over == null) bounds.height else CARD_ASPECT + peek

    /** How high its own row is, in card widths. A die is as high as it is wide. */
    val high: Float get() = if (isDice) rows + DICE_APART * (rows - 1) else CARD_ASPECT

    /** Where the die at [index] of those shown lies: so many steps across and rows down. A last row that is short lies in the middle. */
    fun dieAt(index: Int): Offset {
        val row = index / places
        val short = ((row + 1) * places - shown.size).coerceAtLeast(0)

        return Offset(index % places + short / 2f, row.toFloat())
    }

    /** The room it takes with those around it, in card widths from its own middle. */
    val bounds: Rect = around.map { it.bounds }.fold(centered(Offset.Zero, if (heaped) HeapSize else Size(1f, high))) { all, each ->
        Rect(minOf(all.left, each.left), minOf(all.top, each.top), maxOf(all.right, each.right), maxOf(all.bottom, each.bottom))
    }
}

/**
 * A pile around another: a column of cards, each on the lower part of the one before, which is turned as a whole. It is
 * measured in card widths, from the middle of the other. It is no longer than [most] cards make it.
 */
data class Spoke(val pile: PileView, val direction: Direction, private val most: Int = Int.MAX_VALUE) {
    private val away = Offset(direction.x.toFloat(), direction.y.toFloat()).let { it / it.getDistance() }

    /** In degrees clockwise: the cards' tops are toward the other pile, so that the column grows away from it. */
    val turn: Float = away.clockwise - 180

    val length: Float = CARD_ASPECT + PEEK * (pile.cards.size.coerceIn(1, most) - 1)

    /** How far down the column a card starts. Where it is squeezed, the first and last cards still show as much as ever. */
    fun start(position: Int): Float = if (position == 0) 0f else PEEK + (length - CARD_ASPECT - PEEK) * (position - 1) / (pile.cards.size - 2).coerceAtLeast(1)

    // One off a corner starts where it is clear of those on both sides of it, however long they are
    private val nearest = when {
        direction.x == 0 -> CARD_ASPECT / 2 + APART
        direction.y == 0 -> 0.5f + APART
        else -> 0.5f + sqrt(2f) * (0.5f + APART)
    }

    val middle: Offset = away * (nearest + length / 2)

    val bounds: Rect = centered(middle, Size(abs(away.y) + abs(away.x) * length, abs(away.x) + abs(away.y) * length))
}

/** Between a pile and those around it, in card widths. */
private const val APART = 0.12f

/** Which way it points, in degrees clockwise from straight up. */
internal val Offset.clockwise: Float get() = atan2(x, -y) * 180 / PI.toFloat()

private fun centered(middle: Offset, size: Size) = Rect(middle - size.center, size)

/** Piles side by side. Those [joined] lie as one row, each as far from the last as the cards within it are, which may lie [clear] of each other. */
class Line(val spots: List<Spot>, private val joined: Boolean, clear: Boolean) {
    // A die that lay on another would hide its face
    private val dice = spots.any { it.isDice }
    private val clear = clear || dice
    private val laid = spots.filterNot { it.vacant }
    private val places = laid.sumOf { it.places }
    private val steps = maxOf(places - if (joined) 1 else laid.size, 0)
    private val apart = if (joined) 0 else laid.size - 1
    private val fixed = if (joined) 1f else laid.sum { it.widthInCards }

    /** The widest cards that fit [room], either as far apart as they may lie or overlapping as far as they may. */
    fun widest(room: Dp, overlapping: Boolean): Dp = when {
        overlapping && !dice -> (room - Gap * apart) / (fixed + PEEK * steps)
        clear -> (room - Gap * (apart + steps)) / (fixed + steps)
        else -> (room - Gap * apart) / (fixed + OVERLAP.endInclusive * steps)
    }

    /** How far from card to card within a row, where there is [room]. */
    fun step(room: Dp, card: Dp): Dp = if (steps == 0) card + Gap else min(if (clear) card + Gap else card * OVERLAP.endInclusive, (room - Gap * apart - card * fixed) / steps)

    /** How much of a squared-up pile shows from under the next. */
    fun showing(step: Dp, card: Dp): Dp = if (joined) min(step, card) else card

    fun between(step: Dp, card: Dp): Dp = if (joined) step - card else Gap

    /** How high [spot] is. Beside a heap it is as high, to lie level with it. */
    fun heightInCards(spot: Spot): Float = if (spots.any { it.heaped }) spots.maxOf { it.heightInCards } else spot.heightInCards
}

/** Piles that lie together: a seat's, or with no [seat] everyone's. One [turned] is read from across the table. */
data class Group(val seat: SeatUi?, val spots: List<Spot>, val joined: Boolean = false, val turned: Boolean = false) {
    fun squeezed(most: Int) = copy(spots = spots.map { spot -> spot.copy(around = spot.around.map { it.copy(most = most) }) })

    fun inLines(count: Int, clear: Boolean): List<Line> = spots.chunked(maxOf(ceil(spots.size / count.toFloat()).toInt(), 1)).map { Line(it, joined, clear) }
}

/** Which piles lie where, as seen from the first seat played on this device: that seat is near, and the others far, in turn. */
class TablePlan(view: TableView, seats: List<SeatUi>, order: HandOrder = HandOrder.RANK) {
    private val piles = view.piles.filter { it.layout != PileLayout.ASIDE }
    private val covers = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { it.pile to pile } }.toMap()
    private val spokes = piles.mapNotNull { pile -> (pile.place as? PilePlace.Around)?.let { it.pile to Spoke(pile, it.direction) } }.groupBy({ it.first }, { it.second })

    val near: SeatUi = seats.firstOrNull { it.here } ?: seats.first()
    private val far = seats.dropWhile { it != near }.drop(1) + seats.takeWhile { it != near }

    /** In turn from the one that is near. */
    val seats: List<SeatUi> = listOf(near) + far

    val hand: Spot? = piles.firstOrNull { it.id.seat == near.seat && it.isHand }?.let { Spot(it, order = order) }

    // Cards in the middle are what everyone plays to, so they are larger than those that only lie at a seat
    private val abreast = if (far.size > ABREAST) (far.size + 1) / 2 else far.size
    val farTable = farRow(far.take(abreast))

    /** A second row of them, if there are too many for one. */
    val farSecond: Strip? = far.drop(abreast).takeIf { it.isNotEmpty() }?.let(::farRow)
    val farMiddle = Strip(far.map { group(it, PilePlace.InMiddle) })
    val shared = Strip(listOf(Group(seat = null, spots(seat = null) { it.place !is PilePlace.Over && it.place !is PilePlace.Around })))
    val nearMiddle = Strip(listOf(group(near, PilePlace.InMiddle)))
    val nearTable = Strip(listOf(group(near, PilePlace.AtSeat)), scale = if (hand?.shown.isNullOrEmpty()) 1f else 1 / NEARER)
    val strips: List<Strip> = listOfNotNull(farTable, farSecond, farMiddle, shared, nearMiddle, nearTable).filterNot { it.isBare }
    val aside: List<PileView> = view.piles.filter { it.layout == PileLayout.ASIDE }

    /** The widest that cards in the middle can be if [strips] are to fit [height], all told. */
    fun middleCard(width: Dp, height: Dp, name: Dp, strips: List<Strip> = this.strips): Dp =
        generateSequence(TableCard) { it - 1.dp }.first { card -> card <= 1.dp || strips.fold(0.dp) { sum, strip -> sum + strip.height(width, name, card) } <= height }

    private fun farRow(seats: List<SeatUi>) = Strip(seats.map { group(it, PilePlace.AtSeat) }, scale = 1 / NEARER)

    private fun group(seat: SeatUi, place: PilePlace): Group {
        val spots = spots(seat.seat) { it.place == place && it != hand?.pile }.map { spot ->
            val crowded = spot.isDice && seat != near && far.size > 1 && spot.pile.cards.size > DICE_ABREAST

            spot.copy(fanned = !seat.here && spot.held && spot.pile.cards.all { it == null }, rows = if (crowded) 2 else 1)
        }

        return Group(seat, spots, joined = place == PilePlace.InMiddle, turned = seat.here && seat != near)
    }

    private fun spots(seat: Seat?, lies: (PileView) -> Boolean) = piles.filter { it.id.seat == seat && lies(it) }.map { Spot(it, covers[it.id], spokes[it.id].orEmpty()) }
}

/** Whether the seat played here is drawn beside the table, as on a phone on its side, where under it would leave the table no height. */
fun isBeside(width: Dp, height: Dp): Boolean = width > height && height < 480.dp

/** What the table keeps that is [seat]'s, or with no seat the whole table's, each as words that no line is broken within. */
fun TableView.factsOf(seat: Seat?): List<String> =
    facts.filter { if (seat == null) it.seats.isEmpty() else seat in it.seats }.map { "${it.label} ${it.value}".trim().replace(' ', UNBROKEN) }

/** Whether the table shows what it is called. */
val PileView.isNamed: Boolean get() = (layout == PileLayout.STACK || layout == PileLayout.HEAP) && label.isNotEmpty()

/** How far the card at [position] lies to the right of its place, in card widths, and so how far up, and how far turned clockwise. */
fun PileView.lean(position: Int): Float = if (layout == PileLayout.HEAP) LEANS[position % LEANS.size] else 0f

private val PileView.isHand get() = layout == PileLayout.SPREAD && id.seat != null

/** On so many [lines], with no pile around another longer than [most] cards make it. */
data class Fit(val lines: Int, val card: Dp, val most: Int = Int.MAX_VALUE)

/** [groups] side by side across the table, in cards of one size: at the widest, [scale] times that of a card in the middle. */
class Strip(val groups: List<Group>, private val scale: Float = 1f) {
    private val laid = groups.filter { it.spots.isNotEmpty() }
    val isBare: Boolean get() = laid.isEmpty()

    // Beside other piles, one whose cards lay clear of each other would look like several. Those joined look like one as it is
    private val clear = laid.sumOf { if (it.joined) 1 else it.spots.size } <= 1

    // In order of preference: far from each other, and on few lines
    private fun ways(most: Int) = listOf(false, true).flatMap { overlapping -> (1..(laid.maxOfOrNull { it.spots.size } ?: 0)).map { Way(it, overlapping, most) } }

    private val longest = laid.flatMap { it.spots }.flatMap { it.around }.maxOfOrNull { it.pile.cards.size } ?: 0
    private val unsqueezed = ways(Int.MAX_VALUE)
    private val ways = unsqueezed + (longest - 1 downTo SHORTEST).flatMap(::ways)

    /** The room each group has. */
    fun room(width: Dp): Dp = (width - Gap * 2 * (groups.size - 1)) / groups.size

    fun lines(group: Group, count: Int, most: Int = Int.MAX_VALUE): List<Line> = group.squeezed(most).inLines(count, clear)

    /** What leaves its cards widest if names are [name] high. They overlap before they shrink. */
    fun fit(width: Dp, height: Dp, name: Dp, middle: Dp): Fit =
        readable({ it.card }) { ways -> ways.map { Fit(it.lines, minOf(it.across(room(width)), it.down(height, name), middle * scale).coerceAtLeast(1.dp), it.most) }.maxBy { it.card } }

    /** The least height that leaves its cards as wide as they can be. */
    fun height(width: Dp, name: Dp, middle: Dp): Dp =
        readable({ it.first }) { ways -> ways.map { way -> min(way.across(room(width)), middle * scale).let { it to way.height(it, name) } }.sortedBy { it.second }.maxBy { it.first } }.second

    /** The [best] of the ways that squeeze nothing, or of them all where that leaves a [card] too narrow. */
    private fun <T> readable(card: (T) -> Dp, best: (List<Way>) -> T): T = best(unsqueezed).takeIf { card(it) >= Readable } ?: best(ways)

    private inner class Way(val lines: Int, private val overlapping: Boolean, val most: Int) {
        private val groups = laid.map { lines(it, lines, most) }

        fun across(room: Dp): Dp = groups.minOf { lines -> lines.minOf { it.widest(room, overlapping) } }

        fun down(height: Dp, name: Dp): Dp = groups.minOf { (height - it.words(name)) / it.heightInCards }

        fun height(card: Dp, name: Dp): Dp = groups.maxOf { it.words(name) + card * it.heightInCards }
    }

    private fun List<Line>.words(name: Dp) = Gap * (size - 1) + name * count { line -> line.spots.any { it.named } }

    private val List<Line>.heightInCards get() = sum { line -> line.spots.maxOf { it.heightInCards } }
}

private fun <T> List<T>.sum(of: (T) -> Float): Float = fold(0f) { sum, each -> sum + of(each) }
