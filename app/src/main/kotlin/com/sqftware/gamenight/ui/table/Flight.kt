package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.glide
import com.sqftware.gamenight.table.inHand
import com.sqftware.gamenight.ui.pieces.Bill
import com.sqftware.gamenight.ui.pieces.CARD_ASPECT
import com.sqftware.gamenight.ui.pieces.ChipStack
import com.sqftware.gamenight.ui.pieces.Penny
import com.sqftware.gamenight.ui.pieces.look
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Short, since it is heard from its start: a piece that was dragged is already there. */
private const val FLIGHT_MILLIS = 200

/** Chips are thrown farther than most cards go. */
private const val CHIPS_MILLIS = 400

/** Bills and pennies take longer, to be told apart on their way, and each leaves so much of that after the one before. */
private const val CASH_MILLIS = 800
private const val NEXT_ONE = 0.08f
private val BillWidth = 60.dp
private val PennyWidth = 28.dp

/** How much later each in a line is turned over than the one before. */
private const val NEXT_MILLIS = 90

/** How long ink takes to be drawn where it lies. */
private const val INK_MILLIS = 300

/** How long a move takes that also takes a piece off a board. */
private const val TAKING_MILLIS = FLIGHT_MILLIS * 2

/** How far into that a piece is taken, once the one that takes it has landed. */
private const val TAKEN_FROM = 0.5f

/** How long a piece takes to drop into an upright board, how far into that it lands, and how far up it then bounces, for the way it came. */
private const val DROP_MILLIS = 480
const val LANDED = 0.7f
private const val BOUNCE = 0.1f

/** How long pieces take that are thrown up, how far into that the first of them lands, how much larger they look at their highest, and how many degrees the last one spins. */
private const val THROWN_MILLIS = 1100
private const val FIRST_LANDS = 0.6f
private const val THROWN_UP = 1.8f
private const val SPIN = 900f

/** How much larger a piece looks in the hand that moves it over a board. */
private const val RAISED = 0.3f

fun paymentTag(to: PileId) = "payment:$to"

fun flightTag(to: PiecePlace) = "flight:${pieceTag(to.pile, to.position)}"

/** Where a card lies on screen: its [middle], how [high] it is from bottom to top, how far it is turned clockwise, in degrees, and how [wide] it is from side to side. */
data class Lie(val middle: Offset, val high: Float, val turn: Float = 0f, val wide: Float = 0f) {
    /** Where it is, unless it is turned. */
    val box: Rect get() = centered(middle, Size(wide, high))

    /** Whether it lies under [at], however it is turned. */
    operator fun contains(at: Offset): Boolean {
        val off = at - middle
        val angle = (off.clockwise - turn) * PI.toFloat() / 180
        val (x, y) = off.getDistance() * sin(angle) to off.getDistance() * cos(angle)

        return abs(x) <= wide / 2 && abs(y) <= high / 2
    }

    /** As long as it is in a cell of a board [from] which it goes, in the shape it will have in another. */
    fun reshaped(from: PilePlace?, to: PilePlace?): Lie {
        if (from !is PilePlace.Cell || to !is PilePlace.Cell) return this
        val (across, down) = wide * to.columns / from.columns to high * to.rows / from.rows
        val scale = maxOf(wide, high) / maxOf(across, down)

        return copy(high = down * scale, wide = across * scale)
    }

    /** Part of the way [to] another, turning no farther than it has to. */
    fun toward(to: Lie, part: Float) = Lie(lerp(middle, to.middle, part), lerp(high, to.high, part), turn + part * ((to.turn - turn + 180).mod(360f) - 180), lerp(wide, to.wide, part))
}

/** The table as it was last drawn, if it has been: what it showed, and how a card would lie in the middle of each pile and each drawn one by one does. */
class Drawn(var view: TableView? = null) {
    val piles = mutableMapOf<PileId, Lie>()
    val cards = mutableMapOf<PiecePlace, Lie>()

    /** Where the whole table is on screen. */
    var table: Lie by mutableStateOf(Lie(Offset.Zero, high = 0f))

    val corner: Offset get() = table.box.topLeft

    /** The middle of its board, or with none of all of it. */
    val middle: Offset get() = (piles[purse(seat = null)] ?: table).middle

    /** What the last move was made with, until it is seen. */
    var played: Set<PiecePlace> = emptySet()

    /** How the hands in [view] lay that are handled. */
    var handled: Map<Seat, Handling> = emptyMap()

    /** The places of the cards that have left those, by how they lie [now], as everyone sees which one goes. */
    fun gone(now: Map<Seat, Handling>): Set<PiecePlace> = handled.flatMapTo(mutableSetOf()) { (seat, lay) ->
        val pile = view?.handledBy(seat)?.id
        val stay = now[seat]?.order

        if (pile == null || stay == null) emptyList() else lay.numbers.indices.filter { lay.numbers[it] !in stay }.map { PiecePlace(pile, it) }
    }

    /** Has a finger go on dragging the same cards of those, by how they lie [now]. */
    fun follow(now: Map<Seat, Handling>) {
        for ((seat, lay) in handled) {
            val numbers = now[seat]?.numbers.orEmpty()

            if (numbers != lay.numbers) drag.follow(view?.handledBy(seat)?.id ?: continue) { position -> numbers.indexOf(lay.numbers.getOrNull(position)).takeIf { it >= 0 } }
        }
    }

    /** Why the last try here came to nothing, while that is said. */
    internal var why: Why? by mutableStateOf(null)

    /** What follows a finger that came down where nothing else on the table takes it, as one that swings at its board from above, if anything does. */
    internal var onStray: (suspend AwaitPointerEventScope.(PointerInputChange) -> Unit)? = null

    /** The piece last shaken for a touch that could do nothing, and how far through that it is. */
    var shaking: PiecePlace? by mutableStateOf(null)
    val shaken = Animatable(1f)

    /** How its board is seen. */
    internal var look = Look.Whole

    /** What of its board stands over the pieces there, and where on screen, for those on their way to go under it too. */
    internal var overhead: Pair<GraphicsLayer, Offset>? = null

    /** What was last on its way, with the way to rest of all that was rolled. */
    var flight: Flight? = null

    /** The pieces that are dragged about all of it, and those about its board alone. */
    val drag = Drag()
    internal var onBoard: Drag? = null

    /** The hand here that a finger scrolls as it goes along it, if there is one. */
    internal var scrolling: PileId? = null

    /** Whether pieces of [pile] are on their way to where they are dropped. */
    fun isDragging(pile: PileId): Boolean = listOf(drag, onBoard).any { it?.pile == pile && !it.isDropped }

    /** What is on its way to be paid, whatever else has changed since it left. */
    val thrown = mutableStateListOf<Passing>()

    /** Each prop that is still going, but for those just [rolled] again. The rest may change by then, as when a tower's player calls a retreat or somebody else spins a machine of their own. */
    fun going(now: TableView, rolled: Set<PiecePlace>): Map<Pair<PiecePlace, Piece>, Tumble> =
        flight?.tumbles.orEmpty().filter { (going, tumble) -> going.second is Prop && going.first !in rolled && now[going.first] == going.second && tumble.left.value > 0 }

    /** A card that is not drawn one by one is in the middle of its pile. One with no room left for it is nowhere, and one that was dropped is there. */
    operator fun get(place: PiecePlace): Lie? = (cards[place] ?: piles[place.pile])?.takeIf { it.high > 0 }?.let { if (drag.isDropped) dragged(place) ?: it else it }

    /** Where a piece that is dragged has got to, beside any others. */
    fun dragged(place: PiecePlace): Lie? {
        val lie = cards[place].takeIf { drag.holds(place) } ?: return null
        val apart = drag.apart ?: return lie.copy(middle = lie.middle + drag.by)
        val held = cards[place.copy(position = drag.held)] ?: lie
        val along = (drag.positions.indexOf(place.position) - drag.positions.indexOf(drag.held)) * apart

        return lie.copy(middle = held.middle + drag.by + Offset(lie.wide * along, 0f))
    }
}

/** How much of this span of a flight is behind it at so much [progress] of the whole. */
internal fun ClosedFloatingPointRange<Float>.part(progress: Float): Float = ((progress - start) / (endInclusive - start)).coerceIn(0f, 1f)

/**
 * A [piece] on its way [from] where it was on screen, if it was, as it is seen at either end. It is so only in the [span] of the flight, and looks [raised] by so much on the way, which it [spin]s so many degrees on.
 * One that glides goes [via] other places, each so many of its cell's widths and heights from where it goes.
 */
class Leg(val piece: Piece?, val from: Lie?, val to: PiecePlace, private val span: ClosedFloatingPointRange<Float> = 0f..1f, private val raised: Float = 0f, val spin: Float = 0f, val via: List<Offset> = emptyList()) {
    /** How much of its way is behind it at so much [progress] of the flight. */
    fun part(progress: Float): Float = span.part(progress)

    /** How many times its size it looks. */
    fun size(progress: Float): Float = 1 + raised * sin(PI.toFloat() * part(progress))
}

/** What goes over the table for a while, whatever else changes on it. */
interface Passing {
    suspend fun run()

    /** Whether it goes in the place of [other], which is still there. */
    fun replaces(other: Passing): Boolean = false

    @Composable
    fun Draw(drawn: Drawn)
}

/** A [payment] on its way [from] where it was on screen. */
class Throw(val payment: Payment, val from: Lie) : Passing {
    private val progress = Animatable(0f)

    override suspend fun run() {
        progress.animateTo(1f, tween(if (payment.money == Money.CHIPS) CHIPS_MILLIS else CASH_MILLIS, easing = LinearEasing))
    }

    @Composable
    override fun Draw(drawn: Drawn) = Thrown(this, drawn)

    /** Where what goes in this [span] of it is, on its way [to] a place that may itself have moved. */
    fun at(to: Lie?, span: ClosedFloatingPointRange<Float> = 0f..1f): Offset = from.toward(to ?: from, FastOutSlowInEasing.transform(span.part(progress.value))).middle
}

/**
 * The cards on their way since the piles last changed, the dice [rolled], the pieces [dropped] into an upright board, and those turned over. What is said is news if it is not what was [told] as they set off. It is only a drawing: each card
 * lies already where it is going, and can be touched there, but is not seen there until it lands. What is [inked] is drawn where it lies meanwhile.
 */
class Flight(val drawn: Drawn, val legs: List<Leg>, val rolled: Set<PiecePlace> = emptySet(), val dropped: Set<PiecePlace> = emptySet(), val turnings: Map<PiecePlace, Turning> = emptyMap(), val millis: Int = FLIGHT_MILLIS, private val told: Notice? = null, val inked: Set<PiecePlace> = emptySet(), val isAnimated: Boolean = true) {
    private val arriving = legs.associateBy { it.to }
    val tumbles = mutableMapOf<Pair<PiecePlace, Piece>, Tumble>()

    /** The goals that have come to be lit since, which what is said does not wait for. */
    val lit = mutableMapOf<PiecePlace, Turning>()
    val progress = Animatable(0f)
    val isUnderWay: Boolean by derivedStateOf { legs.isNotEmpty() && progress.value < 1f }

    /** Whether what a move has come to can be told, since all of it has been seen. */
    /** How much of what is at [place] is yet to be drawn. */
    fun unInked(place: PiecePlace): Float = if (place in inked) 1 - progress.value else 0f

    val isSeen: Boolean by derivedStateOf { (legs.isEmpty() && dropped.isEmpty() && inked.isEmpty() || progress.value >= 1f) && turnings.values.all { it.isDone } }

    /** How much of the way that [place] is dropped from is still ahead of it. */
    fun aloft(place: PiecePlace): Float = when {
        place !in dropped -> 0f
        progress.value < LANDED -> 1 - (progress.value / LANDED).pow(2)
        else -> BOUNCE * sin(PI.toFloat() * (progress.value - LANDED) / (1 - LANDED))
    }

    fun isArriving(place: PiecePlace): Boolean = isUnderWay && place in arriving

    /** Whether what is at [place] is seen there as it now is, for its pile to say what that comes to. */
    fun isSettled(place: PiecePlace): Boolean = !isArriving(place) && turnings[place]?.isDone != false

    fun isNews(notice: Notice?): Boolean = notice != told

    /** One that was nowhere on screen fades in. */
    fun alphaAt(place: PiecePlace): Float = if (arriving[place]?.from == null) progress.value else 0f
}

/** That of a picture of a table, where nothing moves and so nobody asks where anything lies. */
private val Pictured = Flight(Drawn(), emptyList())

val LocalFlight = compositionLocalOf { Pictured }

/** Whether this is only drawn, in a picture of a table. */
internal val isPictured: Boolean @Composable get() = LocalFlight.current === Pictured

@Composable
fun rememberFlight(view: TableView, animated: Boolean, own: Seat? = null, handled: Map<Seat, Handling> = emptyMap()): Flight {
    val drawn = remember { Drawn() }
    val throwing = rememberCoroutineScope()
    val latest = remember(view) { drawn.view?.let { comparable(it, view) } }
    val since = latest?.takeIf { animated }
    // Of the piles alone: what is said or marked meanwhile does not cut it short
    val flight = remember(view.piles.map { it.unmarked }) { since?.let { (was, now) -> flight(drawn, was, now, drawn.played + drawn.gone(handled)) } ?: still(drawn, latest) }
    val thrown = remember(since) { since?.let { (was, now) -> thrown(drawn, was, now, own) }.orEmpty() }
    flight.lit += remember(since) { since?.let { (was, now) -> lightings(was, now) }.orEmpty() }

    SideEffect {
        if (drawn.flight !== flight) {
            drawn.played = emptySet()
            if (drawn.drag.isDropped) drawn.drag.putBack()
        }
        drawn.follow(handled)
        drawn.view = view
        drawn.handled = handled
        drawn.flight = flight
    }
    LaunchedEffect(thrown) {
        for (each in thrown) {
            throwing.launch {
                drawn.thrown.removeAll(each::replaces)
                drawn.thrown += each
                each.run()
                drawn.thrown -= each
            }
        }
    }
    LaunchedEffect(flight) { flight.progress.animateTo(1f, tween(flight.millis, easing = LinearEasing)) }

    return flight
}

/** How each goal is seen to be [lit]: one that is won turns over, and one that is lost shakes. */
private fun lightings(before: TableView, now: TableView): Map<PiecePlace, Turning> =
    lit(before, now).mapValues { (place, glow) -> Turning(checkNotNull(now[place]), after = 0, isStuck = glow == Glow.THREATENED, comesLit = glow == Glow.WON) }

/** What has been paid since [before], from where it was on screen. */
private fun thrown(drawn: Drawn, before: TableView, now: TableView, own: Seat?): List<Passing> =
    payments(before, now).mapNotNull { payment -> drawn.piles[payment.from]?.let { Throw(payment, it) } } + payouts(before, now, own) + addings(before, now).map(::Added)

/** That without animations, where all has come to rest but for props: where one comes to is not to be seen sooner than it would be. */
private fun still(drawn: Drawn, latest: Pair<TableView, TableView>?): Flight {
    val props = latest?.let { (was, now) -> rolled(was, now).filterTo(mutableSetOf()) { now[it] is Prop } }.orEmpty()
    val going = latest?.let { (_, now) -> drawn.going(now, props) }.orEmpty()

    return Flight(drawn, emptyList(), props + going.keys.map { (place, _) -> place }, isAnimated = false).apply { tumbles += going }
}

private fun flight(drawn: Drawn, before: TableView, now: TableView, left: Set<PiecePlace>): Flight {
    val inked = newInk(before, now)
    val travels = relaid(before, now).associateWith { it } + reordered(before, now) + travels(before, now, left) - inked
    val faces = facesOnTheWay(before, now, travels)
    val dropped = travels.keys.filterTo(mutableSetOf()) { now.isUpright(it.pile) }
    val (thrownUp, moved) = (travels - dropped).entries.partition { (to, _) -> now.isThrownTo(to.pile) }
    val (taken, others) = moved.partition { (to, from) -> isTaken(before, from, now, to) }
    val onBoard = travels.keys.any { now.isOnBoard(it.pile) }
    // Where nothing took them, as when all are put away, they need not wait
    val isTaking = taken.isNotEmpty() && onBoard
    val glides = travels.mapNotNull { (to, from) -> gliding(before.pile(from.pile), now.pile(to.pile))?.let { to to it } }.toMap()
    val longest = glides.values.maxOfOrNull { it.millis }

    // One that glides, as down a chute, goes along the board, and any other as quickly as ever meanwhile
    fun legs(some: List<Map.Entry<PiecePlace, PiecePlace>>, span: ClosedFloatingPointRange<Float>) = some.map { (to, from) ->
        val quickly = if (longest == null || to in glides) span else 0f..(FLIGHT_MILLIS.toFloat() / longest).coerceAtMost(1f)

        // Drawn as it now is, so one turned end to end sets out the other way up, to look as it did
        val turned = drawn[from]?.let { if (now[to].isTurnedFrom(before[from])) it.copy(turn = it.turn + 180) else it }
        // The picture of one that fills its place is already that for where it goes, and the shape it had would squash it
        val lay = now.pile(to.pile)?.takeIf { it.kind.look.isFilling }?.let { turned?.reshaped(before.pile(from.pile)?.place, it.place) } ?: turned

        val isRaised = now.isOnBoard(to.pile) && to !in glides

        Leg(faces[to]?.let { if (isRaised) it.inHand else it }, lay, to, quickly, raised = if (isRaised) RAISED else 0f, via = glides[to]?.via.orEmpty())
    }

    // Each lands a little after the one before, spinning the other way
    val flung = thrownUp.mapIndexed { at, (to, from) ->
        val lands = lerp(FIRST_LANDS, 1f, (at + 1f) / thrownUp.size)

        Leg(faces[to], drawn[from], to, 0f..lands, raised = THROWN_UP, spin = SPIN * lands * if (at % 2 == 0) 1 else -1)
    }

    // Those taken first, to be drawn under what takes them
    val legs = legs(taken, if (isTaking) TAKEN_FROM..1f else 0f..1f) + legs(others, if (isTaking) 0f..TAKEN_FROM else 0f..1f) + flung

    // A die is turned by what is added to it, once that is there, or shakes if that can turn it no further
    val added = addings(before, now).flatMap { adding -> now.pile(adding.to)?.pieces.orEmpty().mapIndexedNotNull { at, piece -> piece?.let { PiecePlace(adding.to, at) to it } } }.toMap()
    val turned = turnedOver(before, now)
    val turnings = turned.mapValues { (place, was) -> Turning(was, after = if (place in added) ADDED_MILLIS else (now.cellsFromMove(place.pile) - 1).coerceAtLeast(0) * NEXT_MILLIS) } +
        (added - turned.keys).mapValues { (_, piece) -> Turning(piece, ADDED_MILLIS, isStuck = true) }
    val millis = when {
        thrownUp.isNotEmpty() -> THROWN_MILLIS
        dropped.isNotEmpty() -> DROP_MILLIS
        longest != null -> longest
        isTaking -> TAKING_MILLIS
        inked.isNotEmpty() -> INK_MILLIS
        else -> FLIGHT_MILLIS
    }

    val rolled = rolled(before, now)
    val going = drawn.going(now, rolled)

    return Flight(drawn, legs, rolled + going.keys.map { (place, _) -> place }, dropped, turnings, millis, before.notice, inked).apply { tumbles += going }
}

/** How a piece glides to a cell of a board: [via] others, each as so many of that one's widths and heights from it, for so many [millis]. */
private class Glide(val via: List<Offset>, val millis: Int)

/** How a piece glides [from] a cell of a board [to] another by way of those it came by, if it does. */
private fun gliding(from: PileView?, to: PileView?): Glide? {
    val start = from?.place as? PilePlace.Cell ?: return null
    val end = to?.place as? PilePlace.Cell ?: return null
    val via = to?.via.orEmpty().ifEmpty { return null }
    val (across, down) = end.middle

    return Glide(via.map { it.middle.let { (x, y) -> Offset((x - across).toFloat() / end.columns, (y - down).toFloat() / end.rows) } }, glide(start, via, end).inWholeMilliseconds.toInt())
}

/** Where a piece is so far along its way [from] one place [to] another by others [via], each so many of the width and height of the [cell] it goes to from there: on a curve through them all. */
private fun glided(from: Lie, to: Lie, cell: Lie, via: List<Offset>, part: Float): Lie {
    val points = listOf(from.middle) + via.map { to.middle + Offset(it.x * cell.wide, it.y * cell.high) } + to.middle
    val way = PathMeasure().apply { setPath(through(points), forceClosed = false) }

    return from.toward(to, part).copy(middle = way.getPosition(way.length * part))
}

/** A curve through each of [points] in turn, which bends at none of them. */
private fun through(points: List<Offset>) = Path().apply {
    fun at(index: Int) = points[index.coerceIn(points.indices)]

    moveTo(points[0].x, points[0].y)
    for (index in 0 until points.lastIndex) {
        val leaving = at(index) + (at(index + 1) - at(index - 1)) / 6f
        val coming = at(index + 1) - (at(index + 2) - at(index)) / 6f

        cubicTo(leaving.x, leaving.y, coming.x, coming.y, at(index + 1).x, at(index + 1).y)
    }
}

/** Draws the cards on their way, over the whole table. */
@Composable
fun Flying(flight: Flight, view: TableView) {
    val drawn = flight.drawn
    val unsure = LocalUnsure.current
    val squaredUp = view.piles.filter { it.layout == PileLayout.STACK || it.layout == PileLayout.ASIDE }.map { it.id }

    // From the left in any language, as where a card was on screen is measured
    Box(Modifier.fillMaxSize().onGloballyPositioned { drawn.table = it.lie() }, AbsoluteAlignment.TopLeft) {
        if (flight.isUnderWay) {
            // Cards that go from one place to one other go as one
            for (leg in flight.legs.associateBy { it.from to if (it.to.pile in squaredUp) it.to.pile else it.to }.values) {
                val from = leg.from ?: continue
                val pile = view.piles.first { it.id == leg.to.pile }
                val look = pile.kind.look

                pile.Face(
                    leg.piece,
                    with(LocalDensity.current) { (from.high / look.aspect).toDp() },
                    Modifier
                        // Those on a board go under what stands over it, and else over whatever they take
                        .zIndex(if (pile.place is PilePlace.Cell && drawn.overhead != null) -1f else 0f)
                        // One that fills its place is as wide for its height as that is
                        .then(if (look.isFilling) with(LocalDensity.current) { Modifier.size(from.wide.toDp(), from.high.toDp()) } else Modifier)
                        .graphicsLayer {
                            val to = drawn[leg.to]
                            val part = FastOutSlowInEasing.transform(leg.part(flight.progress.value))
                            // One that takes up where it was and more grows from its middle
                            val grows = to != null && to.high > from.high * 2 && (to.middle - from.middle).getDistance() < to.high
                            val start = if (grows) from.copy(middle = to.middle) else from
                            val cell = drawn.piles[leg.to.pile]
                            val at = if (to != null && cell != null && leg.via.isNotEmpty()) glided(start, to, cell, leg.via, part) else start.toward(to ?: start, part)

                            centerOn(at.middle - drawn.corner)
                            // Not one that a hand has already put down here
                            val isPutDown = to != null && (to.middle - start.middle).getDistance() < from.high
                            scaleY = at.high / from.high * if (isPutDown) 1f else leg.size(flight.progress.value)
                            scaleX = if (look.isFilling) scaleY * (at.wide / at.high) / (from.wide / from.high) else scaleY
                            rotationZ = at.turn + leg.spin * (part - 1)
                            // One that leaves the screen fades out
                            alpha = if (to == null) 1 - part else if (leg.to in unsure.places) unsure.seen() else 1f
                        }
                        .testTag(flightTag(leg.to)),
                    speaks = false,
                    dimmed = false,
                    step = 0,
                )
            }
            Box(Modifier.zIndex(-1f).fillMaxSize().drawBehind { drawn.overhead?.let { (layer, at) -> (at - drawn.corner).run { translate(x, y) { drawLayer(layer) } } } })
        }
        for (thrown in drawn.thrown) {
            key(thrown) { thrown.Draw(drawn) }
        }
        Dragged(drawn, view)
    }
}

/** Has what it holds drawn over the pieces of a board, those on their way among them. */
@Composable
internal fun Modifier.overhead(): Modifier {
    val flight = LocalFlight.current
    val layer = rememberGraphicsLayer()

    DisposableEffect(layer, flight.drawn) { onDispose { flight.drawn.run { overhead = overhead?.takeIf { (held) -> held != layer } } } }

    return onGloballyPositioned { flight.drawn.overhead = layer to it.lie().box.topLeft }.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        if (!flight.isUnderWay) drawLayer(layer)
    }
}

@Composable
private fun Thrown(thrown: Throw, drawn: Drawn) {
    val (_, to, worths, money) = thrown.payment

    fun Modifier.onItsWay(span: ClosedFloatingPointRange<Float> = 0f..1f) = graphicsLayer { centerOn(thrown.at(drawn.piles[to], span) - drawn.corner) }.testTag(paymentTag(to))

    if (money == Money.CHIPS) return ChipStack(worths, with(LocalDensity.current) { (thrown.from.high / CARD_ASPECT * CHIP).toDp() }, Modifier.onItsWay())

    worths.forEachIndexed { index, worth ->
        val start = NEXT_ONE * index
        val onItsWay = Modifier.onItsWay(start..start + 1 - NEXT_ONE * worths.lastIndex)

        if (money == Money.BILLS) Bill(worth, BillWidth, onItsWay) else Penny(PennyWidth, onItsWay)
    }
}

internal fun GraphicsLayerScope.centerOn(middle: Offset) {
    translationX = middle.x - size.width / 2
    translationY = middle.y - size.height / 2
}

/** What is dragged, over all that it is dragged past. Over a cell of a board that it can go to, it is in that. */
@Composable
private fun Dragged(drawn: Drawn, view: TableView) {
    val pile = view.piles.firstOrNull { it.id == drawn.drag.pile } ?: return
    val over = view.piles.firstOrNull { it.id == drawn.drag.over && it.place is PilePlace.Cell }
    val cell = over?.let { drawn.piles[it.id] }

    for (position in drawn.drag.positions) {
        val place = PiecePlace(pile.id, position)
        val high = drawn.cards[place]?.high ?: continue

        pile.kind.look.Face(
            over?.turned?.get(position) ?: pile.pieces.getOrNull(position),
            with(LocalDensity.current) { ((cell?.high ?: high) / pile.kind.look.aspect).toDp() },
            Modifier.graphicsLayer {
                (cell ?: drawn.dragged(place))?.let {
                    centerOn(it.middle - drawn.corner)
                    rotationZ = it.turn
                }
            }.then(if (cell == null) Modifier else Modifier.ringed(Ring, touchable, corner = 0.dp, shape = over.cut)),
            speaks = false,
            dimmed = false,
            step = 0,
        )
    }
}

@Composable
fun Modifier.drawnAs(pile: PileId): Modifier = drawnIn(LocalFlight.current.drawn.piles, pile)

/** What is on its way to [place] is not seen there yet, and what the host is slow to confirm there is faint. */
@Composable
internal fun Modifier.asItArrives(place: PiecePlace): Modifier {
    val flight = LocalFlight.current
    val unsure = LocalUnsure.current

    return if (flight.isArriving(place)) graphicsLayer { alpha = flight.alphaAt(place) } else if (place in unsure.places) graphicsLayer { alpha = unsure.seen() } else this
}

/** A card is seen here as it arrives, but not while it is dragged off. */
@Composable
fun Modifier.drawnAs(card: PiecePlace): Modifier {
    val flight = LocalFlight.current

    return asItArrives(card).unlessDragged(card).drawnIn(flight.drawn.cards, card)
}

/** What lies at [place] is not seen there while it is dragged off. */
@Composable
internal fun Modifier.unlessDragged(place: PiecePlace): Modifier {
    val drag = LocalFlight.current.drawn.drag

    return drawWithContent { if (!drag.holds(place)) drawContent() }
}

@Composable
private fun <T> Modifier.drawnIn(places: MutableMap<T, Lie>, place: T): Modifier {
    if (isPictured) return this

    DisposableEffect(places, place) { onDispose { places.remove(place) } }

    return onGloballyPositioned { places[place] = it.lie() }
}

/** All of it, even where a hand that scrolls cuts it off. */
private fun LayoutCoordinates.lie(): Lie {
    val middle = localToRoot(size.center.toOffset())
    val up = localToRoot(Offset(size.width / 2f, 0f)) - middle

    return Lie(middle, up.getDistance() * 2, up.clockwise, wide = (localToRoot(Offset(0f, size.height / 2f)) - middle).getDistance() * 2)
}
