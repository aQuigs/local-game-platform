package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Direction
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Spots
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.isHand
import com.sqftware.gamenight.table.isNamed
import com.sqftware.gamenight.ui.pieces.CARD_ASPECT
import com.sqftware.gamenight.ui.pieces.PieceLook
import com.sqftware.gamenight.ui.pieces.look
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.sqrt

/** Between any two things side by side, or one above the other. */
internal val Gap = 6.dp

/** How much of a card shows from under another, at the least, in card widths: its rank. */
internal const val PEEK = 0.36f

/** How much of a card in the near hand shows above the table's foot, at the least, in card widths: its corner, with rank and suit. */
internal const val CORNER = 0.6f

/** Cards in the middle narrower than this are hard to make out, so words to say take no more lines than leave them so wide, and the near hand lies lower first. */
internal val LeastMiddle = 32.dp

/** As much of a squared-up pile, which is touched as one thing: enough for a finger. */
private const val STACK_PEEK = 0.7f

/** A pile around another grows no longer than so many cards. Those between the first and the last then close up, which leaves every card larger. */
internal const val LONGEST_SPOKE = 3

/** The room that the name of a squared-up pile takes, where its cards are narrower. */
private val NameWidth = 48.dp

/** A space that a line is not broken at. */
internal const val UNBROKEN = '\u00A0'

/** A hand whose cards are not seen is drawn as at most this many backs, which is enough to tell a long one from a short one, with room for so many of them. */
private const val FAN = 10
private const val FAN_ROOM = 3

/** How much of each of them shows, for its width, where there is something to read on some. */
private const val TAGGED = 0.7f

/**
 * How far off its pile's middle each card of a heap lies, in card widths, and so on over again. As many show as there are,
 * which is enough to see four of a kind coming. They lie along a slant, so that the rank of each shows whichever is on top.
 */
private val LEANS = listOf(0.1f, -0.3f, 0.3f, -0.1f)

/** The most that are drawn of pieces that lie loose, and how wide and how far apart they are, in card widths. */
private const val LOOSE = 12
internal const val LOOSE_WIDTH = 0.5f
private const val LOOSE_APART = 0.28f

/** The room a heap takes, in card widths. */
internal val HeapSize = Size(1.9f, 2f)

/** More pieces than this that cannot overlap, at one of several seats across the table, lie in two rows, which are so far apart, in widths of one. */
private const val MOST_IN_ROW = 3
internal const val ROWS_APART = 0.12f

/** More than this that are to choose from in the middle lie in rows of at most so many. */
private const val MOST_TO_CHOOSE = 8

/** So many piles that everyone plays to make a row, and more lie in rows of no fewer. */
private const val ROW_OF_PILES = 4

/** How long a player's card is that pieces lie on, in widths of those at its seat. */
private const val ON_CARD = 4f

/** Cards can lie in more: on the foot of those in the row above, of which so much shows, in widths of one. */
private const val HEAD = 0.95f

/** How wide what lies at a seat is beside a board, for the width of a card in the middle: it has only been taken off that, or is yet to go on it. Cards are in play, and wider if they can be. */
private const val BESIDE_BOARD = 0.4f
private const val CARDS_BESIDE_BOARD = 0.9f

/** More seats than this across the table take two rows, or more to have at most [MOST_ABREAST] in each, unless a board or what is drawn has the height. */
private const val ABREAST = 4
private const val MOST_ABREAST = 5f

/** How many of a row of seats that scrolls are in view, so that a little of the next tells that there are more, and the widest that each is. */
private const val IN_VIEW = 3.4f
private val WidestSeat = 104.dp

/** More than this take several rows even over a board. */
private const val MOST_OVER_BOARD = 9

/** More than this do over what is drawn, or over a board and a hand. */
private const val MOST_OVER_DRAWING_OR_HAND = 7

/**
 * A pile where it lies, under any that lies [over] it and amid those [around] it or in [chains] from it. A pile [fanned] is a hand whose cards
 * this device may not see, and one that is handled lies as its [handling] says. It lies in so many [rows]. One in the middle that is its [owner]'s is over that name. The card its pieces lie [PileView.on] is on its side, unless it [isUpright].
 */
data class Spot(
    val pile: PileView,
    val over: PileView? = null,
    val around: List<Spoke> = emptyList(),
    val chains: List<Chain> = emptyList(),
    val fanned: Boolean = false,
    private val order: HandOrder = HandOrder.RANK,
    private val acesLow: Boolean = false,
    private val highToLow: List<Rank> = emptyList(),
    val rows: Int = 1,
    val owner: SeatUi? = null,
    val deck: Deck = Deck.PLAYING,
    private val kept: List<RackPlace> = emptyList(),
    private val played: Set<PiecePlace> = emptySet(),
    val isUpright: Boolean = false,
    val handling: Handling? = null,
    private val isAhead: Boolean = false,
) {
    val look: PieceLook get() = pile.kind.look

    /** Where its pieces lie on the card they lie [PileView.on]. */
    val spots: Spots? = pile.on?.sheet?.spots?.let { if (isUpright) it.upright else it }
    private val isAllFaceCards get() = pile.kind == PieceKind.PICTURE_CARD || pile.kind == PieceKind.CARD && deck.isAllFace

    /** Whether no piece of it can lie on another beside it. */
    val isAllFace: Boolean get() = look.isAllFace || isAllFaceCards
    val held: Boolean get() = pile.isHand

    /** Whether a hand of it can be shuffled, for what it could spell to be seen. */
    val isShuffled: Boolean get() = look.isShuffled || pile.kind == PieceKind.CARD && deck.isShuffled

    /** Whether a hand of it is in the order its player [kept] it in, as on a rack. */
    val isKept: Boolean get() = held && (look.rack != null || isShuffled)

    /** Whether a hand needs no room. One of a few cards side by side keeps theirs, as it is never empty for long. */
    val isSpent: Boolean get() = shown.isEmpty() && !isAllFaceCards
    val stacked: Boolean get() = pile.layout == PileLayout.STACK
    val heaped: Boolean get() = pile.layout == PileLayout.HEAP
    val loose: Boolean get() = pile.layout == PileLayout.LOOSE

    /** The places of a hand, as its player has [kept] them, now that what was [played] has left, which the host may yet turn away while this [isAhead] of it. */
    val onRack: List<RackPlace> = if (!isKept) emptyList() else kept.holding(pile.pieces, isLaying = isAhead || pile.gaps.isNotEmpty(), refills = isShuffled) { PiecePlace(pile.id, it) in played }

    /** The positions of the cards that are drawn, in order. A hand is in [order], whatever order its cards came in, but one that is kept, or handled, is as its player has it. */
    val shown: List<Int> = when {
        handling != null -> handling.positions
        loose -> pile.pieces.indices.toList().takeLast(LOOSE)
        stacked -> pile.pieces.indices.toList().takeLast(1)
        heaped -> pile.pieces.indices.toList().takeLast(LEANS.size)
        fanned -> pile.pieces.indices.take(FAN)
        isKept -> onRack.mapNotNull { it.position }
        held -> pile.pieces.indices.sortedWith(compareBy(order.comparator(acesLow, highToLow)) { pile.pieces[it] })
        else -> pile.pieces.indices.toList()
    }

    /** How many cards lie side by side in it, or did before they left gaps, or have spaces printed for them, of which the first is so wide: a hand lies as one. */
    val places: Int = when {
        held || heaped || loose || spots != null -> 1
        rows > 1 -> (shown.size + rows - 1) / rows
        else -> maxOf(shown.size + pile.breadth - pile.pieces.size, over?.breadth ?: 0, 1)
    }
    val firstInCards: Float = when {
        fanned && pile.tags.isNotEmpty() -> 1 + TAGGED * (shown.size - 1)
        held -> 1 + OVERLAP.start * ((if (isAllFaceCards) shown.size.coerceIn(1, FAN_ROOM) else FAN_ROOM) - 1)
        loose -> 2f
        spots != null -> if (isUpright) ON_CARD / spots.tall else ON_CARD
        else -> 1f
    }

    /** An empty pile at a seat is a place to see. In the middle of the table there is just nothing there, as there are no chips, but where a piece left a gap to fill. */
    val vacant: Boolean get() = pile.pieces.isEmpty() && pile.chips.isEmpty() && pile.gaps.isEmpty() && pile.place == PilePlace.InMiddle

    /** Amid others there is no room for a name. */
    val named: Boolean get() = pile.isNamed && around.isEmpty()

    fun width(card: Dp, step: Dp): Dp = card * firstInCards + step * (places - 1)

    /** How much of it shows from under the pile [over] it, in card widths. */
    val peek: Float get() = if (stacked) STACK_PEEK else PEEK

    val widthInCards: Float get() = maxOf(firstInCards, bounds.width)
    val heightInCards: Float get() = if (over == null) bounds.height else look.aspect + peek

    /** How high its own rows are, in card widths. */
    val high: Float get() = spots?.let { firstInCards * it.tall } ?: (look.aspect + rowStep * (rows - 1))

    /** How far it is from row to row, in card widths. */
    val rowStep: Float get() = if (isAllFaceCards) HEAD else look.aspect + ROWS_APART

    /** As it lies at one of several seats across the table. */
    fun crowded() = copy(rows = if (!isAllFace || shown.size <= MOST_IN_ROW) 1 else if (isAllFaceCards) rowsOf(MOST_IN_ROW) else 2)

    /** How far its own piece is turned, which between chains may lie along them. */
    val turn: Float get() = if (chains.isEmpty() || (pile.pieces.lastOrNull() as? Domino).isAcross) 0f else -90f

    /** Whether its pieces lie apart for one to be chosen. */
    val isToChoose: Boolean get() = pile.layout == PileLayout.SPREAD && !held

    /** As it lies in the middle of the table, in as many rows as leave each piece to choose from large enough to tell from the rest. */
    fun laidOut() = if (isAllFace && isToChoose) copy(rows = rowsOf(MOST_TO_CHOOSE)) else this

    private fun rowsOf(most: Int) = maxOf((shown.size + most - 1) / most, 1)

    /** Where the piece at [index] of those shown lies in several rows: so many steps across and rows down. A last row that is short lies in the middle. */
    fun inRows(index: Int): Offset {
        val row = index / places
        val short = ((row + 1) * places - shown.size).coerceAtLeast(0)

        return Offset(index % places + short / 2f, row.toFloat())
    }

    /** Where the piece at [index] of those that lie loose does, in two rows about the middle of their room, in card widths. */
    fun inHandful(index: Int): Offset {
        val column = index / 2
        val columns = (shown.size + 1) / 2

        return Offset((firstInCards - LOOSE_WIDTH - LOOSE_APART * (columns - 1)) / 2 + LOOSE_APART * (column + index % 2 / 4f), if (shown.size == 1) (1 - LOOSE_WIDTH) / 2 else 0.4f * (index % 2) + 0.05f * (column % 2))
    }

    /** The room it takes with those around it, in card widths from its own middle. Across from a pile beside it there is as much room, so that it stays in the middle of the table however long that pile is. */
    val bounds: Rect = (around.flatMap { listOf(it.bounds, it.bounds.opposite) } + chains.map { it.bounds }).fold(centered(Offset.Zero, if (heaped) HeapSize else Size(1f, high)), Rect::around)
}

/**
 * A pile around another: a column of cards, each on the lower part of the one before, which is turned as a whole. It is
 * measured in card widths, from the middle of the other.
 */
data class Spoke(val pile: PileView, val direction: Direction) {
    private val away = Offset(direction.x.toFloat(), direction.y.toFloat()).let { it / it.getDistance() }

    /** In degrees clockwise: the cards' tops are toward the other pile, so that the column grows away from it. */
    val turn: Float = away.clockwise - 180

    val length: Float = CARD_ASPECT + PEEK * (pile.pieces.size.coerceIn(1, LONGEST_SPOKE) - 1)

    /** How far down the column a card starts. Where they close up, the first and last cards still show as much as ever. */
    fun start(position: Int): Float = if (position == 0) 0f else PEEK + (length - CARD_ASPECT - PEEK) * (position - 1) / (pile.pieces.size - 2).coerceAtLeast(1)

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

internal fun centered(middle: Offset, size: Size) = Rect(middle - size.center, size)

/** As far from the middle, on the other side of it. */
private val Rect.opposite get() = Rect(-right, -bottom, -left, -top)

/** The least that holds both. */
internal fun Rect.around(other: Rect) = Rect(minOf(left, other.left), minOf(top, other.top), maxOf(right, other.right), maxOf(bottom, other.bottom))

/**
 * Piles side by side. Those [joined] lie as one row, each as far from the last as the cards within it are, which may lie [clear] of each other.
 * Where it is [roomy], rows give way to the names of squared-up piles.
 */
class Line(val spots: List<Spot>, private val joined: Boolean, clear: Boolean, roomy: Boolean = false) {
    private val allFace = spots.any { it.isAllFace }
    private val clear = clear || allFace
    private val laid = spots.filterNot { it.vacant }
    private val places = laid.sumOf { it.places }
    private val steps = maxOf(places - if (joined) 1 else laid.size, 0)
    private val apart = if (joined) 0 else laid.size - 1
    private val fixed = if (joined) 1f else laid.sum { it.widthInCards }
    private val names = if (roomy && steps > 0) laid.count { it.named } else 0

    /** The widest cards that fit [room], either as far apart as they may lie or overlapping as far as they may. */
    fun widest(room: Dp, overlapping: Boolean): Dp = widest(room, overlapping, fixed).takeIf { names == 0 || it >= NameWidth } ?: min(NameWidth, widest(room - NameWidth * names, overlapping, fixed - names))

    private fun widest(room: Dp, overlapping: Boolean, fixed: Float): Dp = when {
        overlapping && !allFace -> (room - Gap * apart) / (fixed + PEEK * steps)
        clear -> (room - Gap * (apart + steps)) / (fixed + steps)
        else -> (room - Gap * apart) / (fixed + OVERLAP.endInclusive * steps)
    }

    /** How far from card to card within a row, where there is [room]. */
    fun step(room: Dp, card: Dp): Dp = if (steps == 0) card + Gap else min(if (clear) card + Gap else card * OVERLAP.endInclusive, (room - Gap * apart - card * fixed - (NameWidth - card).coerceAtLeast(0.dp) * names) / steps)

    /** How much of a squared-up pile shows from under the next. */
    fun showing(step: Dp, card: Dp): Dp = if (joined) min(step, card) else card

    fun between(step: Dp, card: Dp): Dp = if (joined) step - card else Gap

    val heightInCards: Float get() = spots.maxOf { it.heightInCards }

    /** How high [spot] is. Beside a heap it is as high, to lie level with it. */
    fun heightInCards(spot: Spot): Float = if (spots.any { it.heaped }) heightInCards else spot.heightInCards
}

/** Those of one owner together, over one name. */
internal val List<Spot>.byOwner: List<List<Spot>> get() = groupBy { it.owner ?: it }.values.toList()

/** Piles that lie together: a seat's, or with no [seat] everyone's. One [turned] is read from across the table. */
data class Group(val seat: SeatUi?, val spots: List<Spot>, val joined: Boolean = false, val turned: Boolean = false) {
    /**
     * On so many lines, with those of one owner on the same, unless there are chains among them: those lie on one of their own, so that
     * nothing moves aside as they grow. So does each of several rows of pieces that lie clear of each other, which would look like one,
     * what lies loose at a seat, under its cards, and what everyone plays to in the middle, under what only lies there, or beside it
     * where those are enough to make a row and there is no line to spare. So does a card that pieces lie on, over the rest, which has
     * a line for each kind if there are lines for that.
     */
    fun inLines(count: Int, clear: Boolean): List<Line> {
        val (chained, others) = spots.partition { it.chains.isNotEmpty() }
        val lines = when {
            chained.isNotEmpty() -> listOf(chained, others).filter { it.isNotEmpty() }
            seat != null && count > 1 && spots.size > 1 && spots.any { it.spots != null } ->
                spots.partition { it.spots != null }.let { (mats, rest) -> listOf(mats) + if (count > 2) rest.groupBy { it.pile.kind }.values else listOf(rest) }
            seat != null && spots.any { it.loose } -> spots.partition { !it.loose }.toList().filter { it.isNotEmpty() }
            seat == null && spots.any { it.pile.place == PilePlace.InMiddle } -> {
                val (amid, beside) = spots.partition { it.pile.place == PilePlace.InMiddle }
                val rows = amid.onLines(count, ROW_OF_PILES)
                val hasLineToSpare = amid.size < ROW_OF_PILES || rows.size < count

                if (hasLineToSpare) listOf(beside).filter { it.isNotEmpty() } + rows else listOf(beside + rows.first()) + rows.drop(1)
            }
            spots.all { it.isAllFace && it.pile.layout == PileLayout.ROW } -> spots.map(::listOf)
            else -> spots.byOwner.onLines(count).map { it.flatten() }
        }

        return lines.map { Line(it, joined, clear, roomy = seat == null) }
    }
}

private fun <T> List<T>.onLines(count: Int, fewest: Int = 1): List<List<T>> = chunked(maxOf(ceil(size / count.toFloat()).toInt(), fewest))

private val List<Group>.hasCards get() = any { group -> group.spots.any { it.pile.kind.isCard } }

/**
 * Which piles lie where, as seen from the first seat played on this device: that seat is near, and the others far, in turn. A device that
 * only watches sees it from the first seat, whose piles lie as a far seat's do, its hand among them. Its board is seen whole where it [seesWhole].
 */
class TablePlan(private val view: TableView, seats: List<SeatUi>, order: HandOrder = HandOrder.RANK, racks: Racks = Racks(), played: Set<PiecePlace> = emptySet(), seesWhole: Boolean = false, private val handled: Map<Seat, Handling> = emptyMap(), isAhead: Boolean = false) {
    val near: SeatUi = seats.firstOrNull { it.here } ?: seats.first()
    private val far = seats.inTurnFrom(near).drop(1)

    /** The far seats' in turn, then any that is nobody's, then the near one's. They lie apart from all the rest. */
    val lanes: List<Lane> = (far + null + near).mapNotNull { seat ->
        val (chains, others) = view.piles.filter { it.id.seat == seat?.seat }.partition { it.isLane }
        val hand = others.firstOrNull().takeIf { seat in far || seat == near && !near.here }?.let { Spot(it, fanned = isFanned(seat, it)) }

        chains.firstOrNull()?.let { Lane(it, seat, hand) }
    }
    val wholes: List<PileView> = view.piles.filter { it.isWhole }
    val sets: List<PileView> = view.piles.filter { it.layout == PileLayout.JOINED && it.id.seat == null }
    private val piles = view.piles.filter { it.layout != PileLayout.ASIDE && it !in wholes } - lanes.flatMap { listOfNotNull(it.chain, it.hand?.pile) }.toSet() - sets.toSet()
    val board: Board? = piles.cells.ifEmpty { null }?.let { Board(it, view.board, view.turned, view.closely.takeUnless { seesWhole }) }

    /** Whether it has a board drawn whole with what there is to lay on it. */
    val isLaidOn: Boolean = wholes.any { it.isLaidOn }

    /** Whether that, or a form, is made of parts small enough to need all the room there is. */
    val isFine: Boolean = isLaidOn || wholes.any { it.kind == PieceKind.FORM }

    /** Whether strips to read, one under another, are all there is. */
    private val isAllStrips = view.piles.isNotEmpty() && view.piles.all { it.kind == PieceKind.STRIP }

    /** Whether on a phone on its side it has one that is given all the height, with the seats beside it. */
    val isBoardBeside: Boolean = board != null || isFine || isAllStrips || wholes.any { it.kind.isLive }
    private val covers = piles.mapNotNull { pile -> (pile.place as? PilePlace.Over)?.let { it.pile to pile } }.toMap()
    private val around = piles.filter { it.place is PilePlace.Around }.groupBy { (it.place as PilePlace.Around).pile }

    /** In turn from the one that is near. */
    val seats: List<SeatUi> = listOf(near) + far

    val hand: Spot? = piles.firstOrNull { it.id.seat == near.seat && it.isHand && near.here }?.let { Spot(it, order = order, acesLow = view.acesLow, highToLow = view.highToLow, deck = view.deckOf(it), kept = racks[near.seat], played = played, handling = handling(it), isAhead = isAhead) }

    /** Whether there is no height to spare, for a board and a hand. */
    val isTight: Boolean = board != null && hand != null

    // A sheet of scores, the lanes or a mat of one's own say who is at the table anyway, and take all the room there is
    private val across = if ((view.sheet != null || lanes.isNotEmpty() || view.piles.any { it.isMatOf(near.seat) }) && seats.count { it.here } <= 1) emptyList() else far

    /** Whether there is no more than a line to say of each player. */
    val isBrief: Boolean = seats.all { seat -> view.facts.count { seat.seat in it.seats } <= 1 }

    /** Whether what is drawn, and any words under it, is all that the middle of the table has to leave room for, with no more than a line to say of each player. */
    val isAllDrawn: Boolean = (isFine || wholes.any { it.kind == PieceKind.PAD }) && piles.none { it.id.seat == null } && isBrief

    /** Whether the names across the table have little room. */
    val isCrowded: Boolean = across.size > ABREAST

    /** Whether they are in one row even so. */
    private val isInOneRow = isCrowded && (board?.isLaid == false || isAllDrawn) && across.size <= if (isTight || isAllDrawn) MOST_OVER_DRAWING_OR_HAND else MOST_OVER_BOARD

    /** Whether those in the first row share what the table's corners take of its width, as where only printed pictures lie under their names, small enough even so: the last would have no room for its own. */
    val sharesCorners: Boolean = isInOneRow || across.size >= ABREAST && board == null && piles.filter { pile -> across.any { it.seat == pile.id.seat } }.run { isNotEmpty() && all { it.layout == PileLayout.ROW && view.deckOf(it) in Print.sheets } }

    private val isForChips = piles.any { it.isForChips && it.chips.isNotEmpty() && it.id.seat != null }
    private val hasDeck = piles.any { it.id.seat == null && it.layout == PileLayout.STACK && it.kind.isCard }

    /**
     * Whether they are in one row that scrolls, as several would leave their cards too small to tell apart: those they hold, lay one over another, or
     * add to from a deck. Not where all have to be seen at once, as those who all play to the middle, bet on what each has or see how each handles their hand.
     */
    val scrolls: Boolean = across.size > MOST_ABREAST && board == null && wholes.isEmpty() && !isForChips && across.none { it.here } && piles.none { it.isHandled } &&
        piles.filter { pile -> across.any { it.seat == pile.id.seat } }.run { none { it.place == PilePlace.InMiddle } && any { it.isHand || it.id in covers || it.layout == PileLayout.ROW && it.kind.isCard && hasDeck } }

    // Cards in the middle are what everyone plays to, so they are larger than those that only lie at a seat
    private val rowCount = if (!isCrowded || isInOneRow || scrolls) 1 else if (isTight && board?.isLaid == false) 2 else maxOf(2, ceil(across.size / MOST_ABREAST).toInt())
    private val rows = List(rowCount) { across.subList(across.size * it / rowCount, across.size * (it + 1) / rowCount) }

    /** Whether one seat's cards are held out for another to choose from, which are in play as none at the seats are. */
    private val isHeldOut = piles.any { it.place is PilePlace.Owned }

    /** Those across the table. None of the rows is shorter than the first, which has the corner to keep clear of. */
    val farRows: List<Strip> = rows.map { atSeats(it) }
    val farTable = farRows.first()

    /** Those named among the cards, as only the first row's names are over them all, between the table's corners. */
    val rowsAmid: List<Strip> = if (scrolls) farRows else farRows.drop(1)

    /** What those play to the middle: in one row, or in theirs where they are too many for that. */
    val farMiddle: List<Strip> = (if (across.size > MOST_ABREAST) rows else listOf(far)).map { row -> Strip(row.map { group(it, PilePlace.InMiddle) }) }
    val shared = Strip(listOf(Group(seat = null, spots(seat = null) { it.place == PilePlace.AtSeat || it.place == PilePlace.InMiddle || it.place is PilePlace.Owned }.map { it.laidOut() })))
    val nearMiddle = Strip(listOf(group(near, PilePlace.InMiddle)))
    val nearTable = atSeats(listOf(near), isLarge = if (near.here) hand?.isSpent != false else isAllToSee)

    /** Whether all that lies at its seat goes beside the hand, where that is a few cards which are all picture. */
    val isBesideHand: Boolean = hand != null && hand.deck.isAllFace && !nearTable.isBare

    /** How many of those are the hand's own cards, which stay about as large as they were in it. */
    val playedBeside: Int = if (isBesideHand) nearTable.groups.flatMap { it.spots }.filter { it.deck == hand?.deck }.sumOf { it.shown.size } else 0

    val strips: List<Strip> = (farRows + farMiddle + listOfNotNull(shared, nearMiddle, nearTable.takeUnless { isBesideHand })).filterNot { it.isBare }

    /** The near seat's card that its pieces lie on, to stand beside what lies under a map, which has a use for all the height that the card would take lying there. */
    val standing: Strip? = nearTable.takeIf { board?.isMap == true }?.upright

    /** Whether seats lay what they have by a card of their own. */
    val hasMats: Boolean = farTable.hasMats

    /**
     * The height that a board leaves what lies at the seats, of which only [strips] take any, across this [width] with names so high. What lies by a card of
     * its seat's takes what the board could [spare], between what it needs on two lines and on as many as it would like.
     */
    fun besideBoard(width: Dp, name: Dp, spare: Dp = 0.dp, strips: List<Strip> = this.strips): Dp {
        if (board == null) return 0.dp
        val beside = (farRows.filter { it == farTable || it.hasSlips || it.hasMats } + nearTable).filter { it in strips }

        fun onLines(most: Int) = beside.fold(0.dp) { sum, strip -> sum + (if (strip.hasMats) strip.height(width, name, TableCard, most) else TableCard * BESIDE_BOARD * strip.heightInCards) + Gap }

        return onLines(2).let { least -> spare.coerceIn(least, max(least, onLines(Int.MAX_VALUE))) }
    }
    val aside: List<PileView> = view.piles.filter { it.layout == PileLayout.ASIDE }

    /** Whether a die or two are all there is to look at. */
    private val isOnlyDice = board == null && strips.flatMap { it.groups }.flatMap { it.spots }.singleOrNull()?.pile?.run { kind.isRolled && pieces.size <= 2 } == true

    /** The widest that cards in the middle can be if [strips] are to fit [height], all told. Dice alone can be wider than any card, if what they come to fits over them. */
    fun middleCard(width: Dp, height: Dp, name: Dp, strips: List<Strip> = this.strips): Dp {
        fun widest(most: Dp, room: Dp) = generateSequence(most) { it - 1.dp }.first { card -> card <= 1.dp || height(width, name, card, strips) <= room }

        val most = widest(TableCard, height)

        // They lie in the middle of their strip, so there is as much room under them
        return if (isOnlyDice) max(most, widest(TableCard * 1.9f, height - TallyRoom * 2)) else most
    }

    /** The height [strips] take with cards in the middle [card] wide. */
    fun height(width: Dp, name: Dp, card: Dp, strips: List<Strip> = this.strips): Dp = strips.fold(0.dp) { sum, strip -> sum + strip.height(width, name, card) }

    private fun handling(pile: PileView) = handled[pile.holder]?.takeIf { pile.isHandled && it.isOf(pile) }

    private fun isFanned(seat: SeatUi?, pile: PileView) = seat?.here == false && pile.isHand && pile.pieces.all { it == null }

    /** Where seats play for chips, what else they have is all there is to see, and is as large as the rest if that fits. */
    private val isAllToSee get() = rows.last().size < ABREAST && isForChips

    private fun atSeats(seats: List<SeatUi>, isLarge: Boolean = isAllToSee): Strip {
        val groups = seats.map { group(it, PilePlace.AtSeat) }

        return Strip(groups, if (board != null) if (groups.hasCards && !isHeldOut) CARDS_BESIDE_BOARD else BESIDE_BOARD else if (isLarge) 1f else 1 / NEARER, scrolls && seats == across)
    }

    private fun group(seat: SeatUi, place: PilePlace): Group {
        val spots = spots(seat.seat) { it.place == place && it != hand?.pile }.map { spot ->
            val fanned = isFanned(seat, spot.pile)

            if (fanned || seat == near || far.size == 1) spot.copy(fanned = fanned) else spot.crowded()
        }

        return Group(seat, spots, joined = place == PilePlace.InMiddle, turned = seat.here && seat != near)
    }

    private fun spots(seat: Seat?, lies: (PileView) -> Boolean) = piles.filter { it.id.seat == seat && lies(it) }.map { pile ->
        val (chains, spokes) = around[pile.id].orEmpty().map { it to (it.place as PilePlace.Around).direction }.partition { (other, _) -> other.layout == PileLayout.CHAIN }

        val owner = (pile.place as? PilePlace.Owned)?.let { place -> seats.firstOrNull { it.seat == place.seat } }

        Spot(pile, covers[pile.id], spokes.map { (other, direction) -> Spoke(other, direction) }, chains.map { (other, direction) -> Chain(other, direction, pile.pieces.lastOrNull() as? Domino, amongFour = chains.any { (_, direction) -> direction.isUpright }) }, owner = owner, deck = view.deckOf(pile), handling = handling(pile))
    }
}

/** Whether the seat played here is drawn beside the table, as on a phone on its side, where under it would leave the table no height. */
fun isBeside(width: Dp, height: Dp): Boolean = width > height && height < 480.dp

/** What its player sees of themselves only while they peek. */
val TableView.secretFacts: List<String> get() = facts.filter { it.isSecret && it.seats.isEmpty() }.map { it.words }

/** What the table keeps that is [seat]'s, or with no seat the whole table's, each as words that no line is broken within. */
fun TableView.factsOf(seat: Seat?): List<String> =
    facts.filter { if (seat == null) it.seats.isEmpty() && !it.isSecret else seat in it.seats }.map { it.words.replace(' ', UNBROKEN) }

/** How far the card at [position] lies to the right of its place, in card widths, and so how far up, and how far turned clockwise. */
fun PileView.lean(position: Int): Float = if (isThrown) LEANS[position % LEANS.size] else 0f

/** Whether its cards lie one on another, and not over all of a cell. */
internal val PileView.isThrown get() = layout == PileLayout.HEAP && place !is PilePlace.Cell

/** Whether it is a chain with nothing to go out from. */
private val PileView.isLane get() = layout == PileLayout.CHAIN && place !is PilePlace.Around

/** On so many [lines]. */
data class Fit(val lines: Int, val card: Dp)

/** [groups] side by side across the table, in cards of one size: at the widest, [scale] times that of a card in the middle. One that [scrolls] may be wider than the table. */
class Strip(val groups: List<Group>, private val scale: Float = 1f, private val scrolls: Boolean = false) {
    private val laid = groups.filter { it.spots.isNotEmpty() }
    val isBare: Boolean get() = laid.isEmpty()
    val hasCards: Boolean get() = laid.hasCards

    /** How far apart its lines are. A piece to choose is not to cover what lies over it as it is picked. */
    val between: Dp = if (laid.any { group -> group.spots.any { it.isToChoose } }) Gap + Lift else Gap

    // Beside other piles, one whose cards lay clear of each other would look like several. Those joined look like one as it is
    private val clear = laid.sumOf { if (it.joined) 1 else it.spots.size } <= 1

    // In order of preference: far from each other, and on few lines
    private val ways = listOf(false, true).flatMap { overlapping -> (1..(laid.maxOfOrNull { it.spots.size } ?: 0)).map { Way(it, overlapping) } }

    /** Whether what lies there is held up to be read, so that none of it can be left too small to make out. */
    val hasSlips: Boolean get() = laid.any { group -> group.spots.any { it.pile.kind == PieceKind.SLIP } }

    /** Whether seats have a card there that pieces lie on, with more by it. */
    val hasMats: Boolean get() = laid.any { group -> group.spots.size > 1 && group.spots.any { it.spots != null } }

    /** How high its tallest pile is, in card widths, or all that its fullest seat has where it [hasSlips]. */
    val heightInCards: Float get() = laid.maxOf { group -> if (hasSlips) lines(group, 1).heightInCards else group.spots.maxOf { it.heightInCards } }

    /** With the cards that its pieces lie on upright, or null where it has other than those. */
    val upright: Strip? get() = if (isBare || laid.any { group -> group.spots.any { it.spots == null } }) null else Strip(groups.map { group -> group.copy(spots = group.spots.map { it.copy(isUpright = true) }) }, scale)

    /** The width it takes at its largest. */
    val width: Dp get() = TableCard * scale * laid.flatMap { it.spots }.sum { it.widthInCards }

    /** The room each group has. */
    fun room(width: Dp): Dp = max((width - Gap * 2 * (groups.size - 1)) / groups.size, if (scrolls) min((width - Gap * 2 * (IN_VIEW - 0.4f)) / IN_VIEW, WidestSeat) else 0.dp)

    fun lines(group: Group, count: Int): List<Line> = group.inLines(count, clear)

    /** What leaves its cards widest if names are [name] high. They overlap before they shrink. */
    fun fit(width: Dp, height: Dp, name: Dp, middle: Dp): Fit =
        ways.map { Fit(it.lines, minOf(it.across(room(width)), it.down(height, name), middle * scale).coerceAtLeast(1.dp)) }.maxBy { it.card }

    /** The least height that leaves its cards as wide as they can be, on at [most] so many lines. */
    fun height(width: Dp, name: Dp, middle: Dp, most: Int = Int.MAX_VALUE): Dp =
        ways.filter { it.lines <= most }.map { way -> min(way.across(room(width)), middle * scale).let { it to way.height(it, name) } }.sortedBy { it.second }.maxBy { it.first }.second

    private inner class Way(val lines: Int, private val overlapping: Boolean) {
        private val groups = laid.map { lines(it, lines) }

        fun across(room: Dp): Dp = groups.minOf { lines -> lines.minOf { it.widest(room, overlapping) } }

        fun down(height: Dp, name: Dp): Dp = groups.minOf { (height - it.words(name)) / it.heightInCards }

        fun height(card: Dp, name: Dp): Dp = groups.maxOf { it.words(name) + card * it.heightInCards }
    }

    private fun List<Line>.words(name: Dp) = between * (size - 1) + name * count { line -> line.spots.any { it.named || it.owner != null } }

    private val List<Line>.heightInCards get() = sum { it.heightInCards }
}

private fun <T> List<T>.sum(of: (T) -> Float): Float = fold(0f) { sum, each -> sum + of(each) }
