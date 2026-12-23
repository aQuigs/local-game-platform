package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Tiling
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.put
import com.sqftware.gamenight.ui.theme.LocalTableColors

// All as in the page's tiling.js

/** What each square of tiling.webp is dyed. */
private val Dyes = listOf(Dye.BLUE, Dye.YELLOW, Dye.RED, Dye.GREEN)

private val tiles = PictureSheet(R.drawable.tiling, columns = Dyes.size)

private val Pale = Color(0xFFECEEF1)
private val Floor = Color(0xFFEEF0F3)
private val Rim = Color(0xFFFDFDFE)
private val Groove = Color(0xFFC4C8D0)
private val Ink = Color(0xFF1E1B16)
private val Gone = Color(0x8C3C465A)

/** How much of a board its rim is, on each side. */
private const val RIM = 0.022f

/** How much of what is there the trays of others have at most, over a board or beside it. */
private const val OVER = 0.09f
private const val BESIDE = 0.12f

/** The least of the width that the tray under one's hand has beside a board. */
private const val LEAST = 0.2f

private val Between = 7.dp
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

/**
 * Where all of a [tiling] goes in a [room]: the board in the middle, the trays of the others over it, or to its left where that is wider than high, and in what
 * is left the one of the set that is [near], as large as that allows. The others lie in turn from the set at [home] there, as the names over them do, and that
 * in place of any that is looked at.
 */
internal class TilingPlan(private val tiling: Tiling, val near: Int, home: Int, room: Size, density: Density) : LayingPlan {
    private val gap = with(density) { Between.toPx() }
    private val margin = with(density) { Margin.toPx() }
    private val smallMargin = with(density) { SmallMargin.toPx() }

    override val grid: LayingGrid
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

        grid = LayingGrid(strip(start, start + side, (across - side) / 2, (across + side) / 2), side * RIM, tiling.size, density)
        trays = if (!tiling.hasTrays) emptyList() else tiling.sets.indices.map { set ->
            if (set == near) Tray(strip(start + side + gap, along), margin) else far.indexOf(set).let { Tray(strip(0f, small - gap, it * (each + gap), it * (each + gap) + each), smallMargin) }
        }
    }

    override fun at(finger: Offset): Laid? = trays.getOrNull(near)?.takeIf { it.box.contains(finger) }?.run { at(finger, tiling.sets[near].left)?.let { Laid(near, it, lie) } }

    /** Whose tray is there, if any. */
    fun trayAt(finger: Offset): Int? = trays.indexOfFirst { it.box.contains(finger) }.takeIf { it >= 0 }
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
    val held = touches.offers.values.firstNotNullOfOrNull { it.held }?.laid
    val open = touches.offers.values.firstNotNullOfOrNull { offer -> offer.lay.values.firstOrNull { it.room.isNotEmpty() } }

    val image = tiles.read(LocalResources.current)
    val playable = LocalTableColors.current.playable

    val lying = remember { Animatable(tiling.laid.size.toFloat()) }
    val lastHeld = rememberLast(held)

    LaunchedEffect(tiling.laid.size) {
        val all = tiling.laid.size.toFloat()

        if (all > lying.value && tiling.laid.last() != lastHeld) lying.animateTo(all, tween(LAYING)) else lying.snapTo(all)
    }

    val planned = { room: Size, density: Density -> TilingPlan(tiling, near, home, room, density) }

    val there = if (next == null) emptyMap() else tiling.sets[next].left.associate { it.name to Laid(next, it) }

    Canvas(
        modifier
            .testTag(pileTag(pile.id))
            .semantics { contentDescription = pile.label.shown() }
            .laying(pile, tiling, ui, touches, held, there, of = { tiling.sets[it.set].seat }, planned) { finger ->
                trayAt(finger)?.takeIf { it != near }?.also { lookedAt = it } != null
            },
    ) {
        val plan = planned(size, this)
        val grid = plan.grid

        fun dye(set: Int) = Dyes.indexOf(tiling.sets[set].dye).coerceAtLeast(0)

        plan.trays.forEachIndexed { index, tray ->
            val set = tiling.sets[index]

            panel(tray.box, playable.takeIf { index == tiling.turn })
            for (shape in set.left) {
                val isOpen = !set.isOut && (open == null || open.set != index || shape in open.shapes)

                squares(image, dye(index), shape.squares(tray.lie), tray.corner(shape), tray.unit, isGone = held?.shape == shape && held.set == index, alpha = if (isOpen) 1f else FAINT)
            }
        }

        floor(grid, tiling.size)
        open?.room?.forEachIndexed { y, row ->
            row.forEachIndexed { x, square -> if (square == Laid.START) drawCircle(Gone, grid.unit / 5, grid.corner(x, y) + Offset(grid.unit, grid.unit) / 2f) }
        }

        val flying = lying.value
        tiling.laid.take(flying.toInt() + 1).forEachIndexed { index, laid ->
            val by = if (laid == lastHeld) 1f else (flying - index).coerceIn(0f, 1f)
            val tray = plan.trays.getOrNull(laid.set)
            val lies = laid.shape.squares(laid.lie)

            if (by == 1f || tray == null) {
                squares(image, dye(laid.set), lies, grid.corner(laid), grid.unit, isLast = index == tiling.laid.lastIndex)
            } else {
                squares(image, dye(laid.set), lies, lerp(tray.corner(laid.shape), grid.corner(laid), by), lerp(tray.unit, grid.unit, by), isRaised = true)
            }
        }

        if (held != null) squares(image, dye(held.set), held.shape.squares(held.lie), grid.corner(held), grid.unit, isRaised = true)
    }
}

private fun DrawScope.panel(box: Rect, ring: Color?) {
    slab(box, Pale, round = 8.dp, down = 2.dp)
    if (ring != null) drawRoundRect(ring, box.topLeft, box.size, CornerRadius(8.dp.toPx()), Stroke(2.dp.toPx()))
}

/** The board: a floor sunk within its rim, with a raised line on every side of each square, lit from the left and from above. */
private fun DrawScope.floor(grid: LayingGrid, size: Int) {
    val line = 1.dp.toPx()

    slab(grid.board, Rim, round = ((grid.board.width - grid.floor.width) / 2).toDp())
    drawRect(Floor, grid.floor.topLeft, grid.floor.size)
    for ((color, aside) in listOf(Groove to line * 0.9f, Color.White to 0f)) {
        for (at in 0..size) {
            val along = at * grid.unit + aside

            drawLine(color, grid.floor.topLeft + Offset(along, 0f), grid.floor.bottomLeft + Offset(along, 0f), line)
            drawLine(color, grid.floor.topLeft + Offset(0f, along), grid.floor.topRight + Offset(0f, along), line)
        }
    }
}

/** Those [squares] of a piece from its [corner], or only their place where it [isGone] from there. It is outlined if it was the last laid, and white where it [isRaised]. */
private fun DrawScope.squares(image: ImageBitmap, dye: Int, squares: List<Square>, corner: Offset, unit: Float, isGone: Boolean = false, isLast: Boolean = false, isRaised: Boolean = false, alpha: Float = 1f) {
    if (isGone) return outlined(squares, corner, unit, Gone, 1.dp, dashes())

    shaded(squares, corner, unit, isRaised, alpha)
    for (square in squares) put(tiles, image, Rect(corner + Offset(square.column * unit, square.row * unit), Size(unit, unit)), column = dye, alpha = alpha)
    if (isRaised) outlined(squares, corner, unit, Color.White, 2.dp) else if (isLast) outlined(squares, corner, unit, Ink, 1.5.dp)
}
