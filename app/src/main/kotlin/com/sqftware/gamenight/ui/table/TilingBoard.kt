package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.roundToInt

// All as in the page's tiling.js

/** What each square of tiling.webp is dyed. */
private val Dyes = listOf(Dye.BLUE, Dye.YELLOW, Dye.RED, Dye.GREEN)

private val tiles = PictureSheet(R.drawable.tiling, columns = Dyes.size)

private val Pale = Color(0xFFECEEF1)
private val Floor = Color(0xFFEEF0F3)
private val Rim = Color(0xFFFDFDFE)
private val Groove = Color(0xFFC4C8D0)
private val Shade = Color(0x47000000)
private val Soft = Color(0x18000000)
private val Ink = Color(0xFF1E1B16)
private val Gone = Color(0x8C3C465A)

/** How much of a board its rim is, on each side. */
private const val RIM = 0.022f

/** How much of what is there the trays of others have at most, over a board or beside it. */
private const val OVER = 0.09f
private const val BESIDE = 0.12f

/** The least of the width that the tray under one's hand has beside a board. */
private const val LEAST = 0.2f

/** How far over a finger a piece from a tray is held, so that it shows where it would lie. */
private val AboveFinger = 40.dp

private val Between = 7.dp
private val Raised = 5.dp
private val Margin = 8.dp
private val SmallMargin = 4.dp

/** How long a piece that someone else lays takes from its tray to its place, in milliseconds. */
private const val LAYING = 500

private const val FAINT = 0.3f

private val Tiling.hasTrays get() = sets.any { it.left.isNotEmpty() }

/** The board of a tiling and its trays, or that alone where they are all empty, as in an example. */
internal fun tilingBoard(tiling: Tiling) = Whole(aspect = if (tiling.hasTrays) 3f else 1f, isAsWide = tiling.hasTrays) { pile, ui, touches, modifier -> Tiled(pile, tiling, ui, touches, modifier) }

/** One way to lay out a whole set in a tray, [size] squares large: as the shapes have it, or [isTurned] a quarter. */
private class Packing(val size: Size, val isTurned: Boolean, private val places: (Polyomino) -> Pair<Float, Float>) {
    /** How a shape lies there, and where its corner does. */
    val lie = if (isTurned) 1 else 0

    fun corner(shape: Polyomino) = places(shape).let { (x, y) -> if (isTurned) Offset(size.width - y - shape.rows.size, x) else Offset(x, y) }
}

private val Packings = listOf(false, true).flatMap { isTurned ->
    listOf(Size(28f, 7.8f) to Polyomino::wide, Size(19.5f, 11.4f) to Polyomino::tall).map { (size, places) -> Packing(if (isTurned) Size(size.height, size.width) else size, isTurned, places) }
}

/** A tray that fills [box] but for a [margin], with its shapes as large as they fit. */
internal class Tray(val box: Rect, margin: Float) {
    private val room = box.deflate(margin).size
    private val packing = Packings.maxBy { unitOf(it) }
    val unit = unitOf(packing).coerceAtLeast(0f)
    val lie = packing.lie

    private fun unitOf(packing: Packing) = minOf(room.width / packing.size.width, room.height / packing.size.height)

    fun corner(shape: Polyomino) = box.center + (packing.corner(shape) - Offset(packing.size.width, packing.size.height) / 2f) * unit

    /** The one of these [shapes] under a finger, or nearest to it. */
    fun at(finger: Offset, shapes: Collection<Polyomino>): Polyomino? = shapes.map { it to it.boxed(lie, corner(it), unit).distanceTo(finger) }.filter { it.second < unit * 1.5f }.minByOrNull { it.second }?.first
}

private fun Polyomino.boxed(lie: Int, corner: Offset, unit: Float) = squares(lie).let { squares -> Rect(corner, Size((squares.maxOf { it.column } + 1) * unit, (squares.maxOf { it.row } + 1) * unit)) }

private fun Rect.distanceTo(point: Offset) = (point - Offset(point.x.coerceIn(left, right), point.y.coerceIn(top, bottom))).getDistance()

/**
 * Where all of a [tiling] goes in a [room]: the board in the middle, the trays of the others over it, or to its left where that is wider than high, and in what
 * is left the one of the set that is [near], as large as that allows. The others lie in turn from the set at [home] there, as the names over them do, and that
 * in place of any that is looked at.
 */
internal class TilingPlan(val tiling: Tiling, val near: Int, home: Int, room: Size, density: Density) {
    private val gap = with(density) { Between.toPx() }
    private val margin = with(density) { Margin.toPx() }
    private val smallMargin = with(density) { SmallMargin.toPx() }
    private val aboveFinger = with(density) { AboveFinger.toPx() }

    val board: Rect
    val trays: List<Tray>

    init {
        val far = (1 until tiling.sets.size).map { (home + it) % tiling.sets.size }.map { if (it == near) home else it }
        val isWide = room.width > room.height
        val (across, along) = if (isWide) room.height to room.width else room.width to room.height
        val each = (across - gap * (far.size - 1)) / maxOf(far.size, 1)
        val small = if (far.isEmpty()) 0f else minOf((each - 2 * smallMargin) * if (isWide) Packings[1].size.run { width / height } else Packings[0].size.run { height / width }, along * if (isWide) BESIDE else OVER) + 2 * smallMargin + gap
        val least = if (isWide) along * LEAST else (across - 2 * margin) * Packings[0].size.run { height / width } + 2 * margin
        val side = if (tiling.hasTrays) minOf(across, along - small - least - gap) else across

        // A strip across all of it, from so far along to so far, and how much of that
        fun strip(from: Float, to: Float, left: Float = 0f, right: Float = across) = if (isWide) Rect(from, left, to, right) else Rect(left, from, right, to)

        val start = if (tiling.hasTrays) small else 0f

        board = strip(start, start + side, (across - side) / 2, (across + side) / 2)
        trays = if (!tiling.hasTrays) emptyList() else tiling.sets.indices.map { set ->
            if (set == near) Tray(strip(start + side + gap, along), margin) else far.indexOf(set).let { Tray(strip(0f, small - gap, it * (each + gap), it * (each + gap) + each), smallMargin) }
        }
    }

    private val rim = board.width * RIM
    val floor = board.deflate(rim)
    val unit = floor.width / tiling.size

    fun corner(x: Int, y: Int) = floor.topLeft + Offset(x * unit, y * unit)

    /** Where a finger holds what it brings from a tray: over it, so that it shows. */
    fun over(finger: Offset, laid: Laid): Laid = around(finger - Offset(0f, aboveFinger + laid.rows / 2f * unit), laid)

    fun around(finger: Offset, laid: Laid): Laid = ((finger - floor.topLeft) / unit).let { laid.copy(x = (it.x - laid.columns / 2f).roundToInt(), y = (it.y - laid.rows / 2f).roundToInt()).on(tiling.size) }

    fun moved(laid: Laid, by: Offset): Laid = laid.copy(x = laid.x + (by.x / unit).roundToInt(), y = laid.y + (by.y / unit).roundToInt()).on(tiling.size)

    /** Whether a finger is on it, or close by. */
    fun touches(finger: Offset, laid: Laid) = laid.shape.boxed(laid.lie, corner(laid.x, laid.y), unit).distanceTo(finger) < unit / 2
}

/**
 * The [tiling] with a tray for each set, the one that a seat here lays from next under its hand, or another that it touches to look at. A piece touched there is
 * held over the board, where a finger moves it, turns it by a touch, and puts it back by a touch where it came from. The last piece laid is outlined.
 */
@Composable
private fun Tiled(pile: PileView, tiling: Tiling, ui: TableUi, touches: Touches, modifier: Modifier) {
    val here = ui.seats.filter { it.here }.mapTo(mutableSetOf()) { it.seat }
    val next = tiling.next(here)
    var lookedAt by remember(tiling.turn) { mutableStateOf<Int?>(null) }
    // Of the seat nearest, whoever's turn it is at one phone
    val home = tiling.sets.indexOfFirst { it.seat == (ui.here ?: Seat(0)) }.coerceAtLeast(0)
    val near = lookedAt ?: next ?: home
    val holder = touches.offers.entries.firstOrNull { it.value.held != null }
    val held = holder?.value?.held?.laid
    val open = touches.offers.values.firstNotNullOfOrNull { offer -> offer.lay?.takeIf { it.room.isNotEmpty() } }

    val image = tiles.read(LocalResources.current)
    val playable = LocalTableColors.current.playable

    val lying = remember { Animatable(tiling.laid.size.toFloat()) }
    // What a seat here lays was there already
    val lastHeld = remember { arrayOfNulls<Laid>(1) }.also { if (held != null) it[0] = held }[0]

    LaunchedEffect(tiling.laid.size) {
        val all = tiling.laid.size.toFloat()

        if (all > lying.value && tiling.laid.last() != lastHeld) lying.animateTo(all, tween(LAYING)) else lying.snapTo(all)
    }

    val holds by rememberUpdatedState(held)
    val hold by rememberUpdatedState { laid: Laid? ->
        (laid ?: held)?.let { of -> touches.onChoose(tiling.sets[of.set].seat, laid?.let { Move.Lay(pile.id, it.set, laid = it) }) }
        Unit
    }
    val turnHeld by rememberUpdatedState { holder?.let { (seat, offer) -> touches.onChoose(seat, offer.holding(Laid::turned)) } }
    val planned by rememberUpdatedState { room: Size, density: Density -> TilingPlan(tiling, near, home, room, density) }
    val own by rememberUpdatedState(next)
    val look by rememberUpdatedState { set: Int -> lookedAt = set }

    val handling = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val plan = planned(Size(size.width.toFloat(), size.height.toFloat()), this)
            val on = plan.trays.indexOfFirst { it.box.contains(down.position) }
            val before = holds
            val touched = plan.trays.getOrNull(on)?.takeIf { on == plan.near && on == own }?.run { at(down.position, plan.tiling.sets[on].left)?.let { Laid(on, it, lie) } }
            val isNew = touched != null && (before?.shape != touched.shape || before.set != on)
            val moved = if (isNew) touched else before

            if (on >= 0 && on != plan.near) return@awaitEachGesture look(on)
            if (moved == null || touched == null && !plan.board.contains(down.position)) return@awaitEachGesture

            if (isNew) hold(plan.over(down.position, moved))
            down.consume()

            var isDragged = false
            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture

                isDragged = isDragged || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                if (isDragged) {
                    // Another finger may have turned it since
                    val now = holds?.takeIf { it.set == moved.set && it.shape == moved.shape } ?: moved

                    hold(if (touched == null) plan.moved(moved.lying(now.lie), change.position - down.position) else plan.over(change.position, now))
                }
                change.consume()
            } while (change.pressed)

            if (isDragged || isNew) return@awaitEachGesture
            if (touched == null && plan.touches(down.position, moved)) turnHeld() else hold(if (touched == null) plan.around(down.position, moved) else null)
        }
    }

    val heldAt = held?.run { stringResource(R.string.table_held_at, shape.name, y + 1, x + 1) }
    val names = listOf(R.string.table_to_left, R.string.table_to_right, R.string.table_up, R.string.table_down, R.string.table_put_back).map { stringResource(it) }

    Canvas(
        modifier
            .testTag(pileTag(pile.id))
            .semantics {
                contentDescription = pile.label.shown()
                if (heldAt != null) stateDescription = heldAt
                customActions = when {
                    held != null -> names.zip(listOf(held.copy(x = held.x - 1), held.copy(x = held.x + 1), held.copy(y = held.y - 1), held.copy(y = held.y + 1), null)) { name, to -> doing(name) { hold(to?.on(tiling.size)) } }
                    next != null -> tiling.sets[next].left.map { doing(it.name) { hold(Laid(next, it).run { copy(x = (tiling.size - columns) / 2, y = (tiling.size - rows) / 2) }) } }
                    else -> emptyList()
                }
            }
            .systemGestureExclusion()
            .then(if (ui.isExample) Modifier else handling),
    ) {
        val plan = planned(size, this)

        fun dye(set: Int) = Dyes.indexOf(tiling.sets[set].dye).coerceAtLeast(0)

        plan.trays.forEachIndexed { index, tray ->
            val set = tiling.sets[index]

            panel(tray.box, playable.takeIf { index == tiling.turn })
            for (shape in set.left) {
                val isOpen = !set.isOut && (open == null || open.set != index || shape in open.shapes)

                squares(image, dye(index), shape.squares(tray.lie), tray.corner(shape), tray.unit, isGone = held?.shape == shape && held.set == index, alpha = if (isOpen) 1f else FAINT)
            }
        }

        floor(plan, tiling.size)
        open?.room?.forEachIndexed { y, row ->
            row.forEachIndexed { x, square -> if (square == Laid.START) drawCircle(Gone, plan.unit / 5, plan.corner(x, y) + Offset(plan.unit, plan.unit) / 2f) }
        }

        val flying = lying.value
        tiling.laid.take(flying.toInt() + 1).forEachIndexed { index, laid ->
            val by = if (laid == lastHeld) 1f else (flying - index).coerceIn(0f, 1f)
            val tray = plan.trays.getOrNull(laid.set)
            val lies = laid.shape.squares(laid.lie)

            if (by == 1f || tray == null) {
                squares(image, dye(laid.set), lies, plan.corner(laid.x, laid.y), plan.unit, isLast = index == tiling.laid.lastIndex)
            } else {
                squares(image, dye(laid.set), lies, lerp(tray.corner(laid.shape), plan.corner(laid.x, laid.y), by), lerp(tray.unit, plan.unit, by), raised = Raised.toPx())
            }
        }

        if (held != null) squares(image, dye(held.set), held.shape.squares(held.lie), plan.corner(held.x, held.y), plan.unit, raised = Raised.toPx())
    }
}

private fun doing(name: String, action: () -> Unit) = CustomAccessibilityAction(name) {
    action()
    true
}

private fun DrawScope.panel(box: Rect, ring: Color?) {
    val round = CornerRadius(8.dp.toPx())

    drawRoundRect(Shade, box.topLeft + Offset(0f, 2.dp.toPx()), box.size, round)
    drawRoundRect(Pale, box.topLeft, box.size, round)
    if (ring != null) drawRoundRect(ring, box.topLeft, box.size, round, Stroke(2.dp.toPx()))
}

/** The board: a floor sunk within its rim, with a raised line on every side of each square, lit from the left and from above. */
private fun DrawScope.floor(plan: TilingPlan, size: Int) {
    val line = 1.dp.toPx()
    val round = CornerRadius((plan.board.width - plan.floor.width) / 2)

    drawRoundRect(Shade, plan.board.topLeft + Offset(0f, 3.dp.toPx()), plan.board.size, round)
    drawRoundRect(Rim, plan.board.topLeft, plan.board.size, round)
    drawRect(Floor, plan.floor.topLeft, plan.floor.size)
    for ((color, aside) in listOf(Groove to line * 0.9f, Color.White to 0f)) {
        for (at in 0..size) {
            val along = at * plan.unit + aside

            drawLine(color, plan.floor.topLeft + Offset(along, 0f), plan.floor.bottomLeft + Offset(along, 0f), line)
            drawLine(color, plan.floor.topLeft + Offset(0f, along), plan.floor.topRight + Offset(0f, along), line)
        }
    }
}

/** Those [squares] of a piece from its [corner], or only their place where it [isGone] from there. It is outlined if it was the last laid, and white where it is [raised]. */
private fun DrawScope.squares(image: ImageBitmap, dye: Int, squares: List<Square>, corner: Offset, unit: Float, isGone: Boolean = false, isLast: Boolean = false, raised: Float = 0f, alpha: Float = 1f) {
    fun at(square: Square) = Rect(corner + Offset(square.column * unit, square.row * unit), Size(unit, unit))

    fun shade(aside: Offset, wider: Float, color: Color) = drawPath(Path().apply { for (square in squares) addRect(at(square).translate(aside).inflate(wider)) }, color, alpha)

    fun outline(color: Color, width: Dp, dashes: PathEffect? = null) = drawPath(edges(squares, corner, unit), color, style = Stroke(width.toPx(), cap = StrokeCap.Square, pathEffect = dashes))

    if (isGone) return outline(Gone, 1.dp, PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))

    if (raised == 0f) shade(Offset(unit * 0.03f, unit * 0.08f), 0f, Shade) else for (soft in 0..5) shade(Offset(raised / 2, raised), raised * soft / 5, Soft)
    for (square in squares) put(tiles, image, at(square), column = dye, alpha = alpha)
    if (raised > 0) outline(Color.White, 2.dp) else if (isLast) outline(Ink, 1.5.dp)
}

/** All around [squares], and none of what is between two of them. */
private fun edges(squares: List<Square>, corner: Offset, unit: Float) = Path().apply {
    fun line(square: Square, from: Offset, to: Offset) = (corner + Offset(square.column * unit, square.row * unit)).let {
        moveTo(it.x + from.x * unit, it.y + from.y * unit)
        lineTo(it.x + to.x * unit, it.y + to.y * unit)
    }

    for (square in squares) {
        if (square.copy(row = square.row - 1) !in squares) line(square, Offset(0f, 0f), Offset(1f, 0f))
        if (square.copy(row = square.row + 1) !in squares) line(square, Offset(0f, 1f), Offset(1f, 1f))
        if (square.copy(column = square.column - 1) !in squares) line(square, Offset(0f, 0f), Offset(0f, 1f))
        if (square.copy(column = square.column + 1) !in squares) line(square, Offset(1f, 0f), Offset(1f, 1f))
    }
}
