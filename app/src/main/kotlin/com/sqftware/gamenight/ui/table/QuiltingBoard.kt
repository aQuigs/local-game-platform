package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TimeBoard
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.lying
import com.sqftware.gamenight.table.patch
import com.sqftware.gamenight.table.signed
import com.sqftware.gamenight.ui.pieces.PictureSheet
import com.sqftware.gamenight.ui.pieces.eased
import com.sqftware.gamenight.ui.pieces.outline
import com.sqftware.gamenight.ui.pieces.put
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

// All as in the page's quilting.js

/** The patches, and what the tags on their backs say, mirrored as those are drawn. */
private val patches = PictureSheet(R.drawable.patches)
private val patchTags = PictureSheet(R.drawable.patchtags)
private val quiltBoards = PictureSheet(R.drawable.quilts, columns = 2)
private val timeBoard = PictureSheet(R.drawable.timeboard)

/** The neutral token, each seat's time token, a button and the tile for filling seven by seven. */
private val parts = PictureSheet(R.drawable.quiltparts, columns = 5)
private const val PAWN = 0
private const val TOKENS = 1
private const val BUTTON = 3
private const val SPECIAL = 4

/** How many squares a sheet of patches is across. */
private const val ACROSS = 19

/** How much of a quilt board its rim is on each side. */
private const val RIM = 0.0125f

private val Edge = Color(0x8C231405)
private val Gone = Color(0x8CFFFFFF)
private val Amiss = Color(0xFFFF5A4A)
private val Tag = Color(0xFFF6EFC9)
private val Price = Color(0xFF2F6F98)
private val Time = Color(0xFF3A1F10)
private val Short = Color(0xFFB3261E)
private val Ink = Color(0xFF2A1C0C)
private val Gained = Color(0xFFFFE27A)
private val Paid = Color(0xFFFFB4A8)

/** What the buttons of a seat lie on, as its quilt is colored. */
private val Slips = listOf(Color(0xFFB9C79A), Color(0xFFECC75C))

/** How large the slip that a seat's buttons lie on is, in dp as it is usually written. */
private const val PURSE_WIDE = 58
private const val PURSE_HIGH = 36

/** How wide the slip with what a patch costs is, at most. */
private const val SLIP = 62

/** How high that is, with what is around it. */
private const val LABEL = 22

private const val FAINT = 0.38f
private const val LATER = 0.85f

/** How wide the place of the neutral token is before the patches for sale, in squares. */
private const val PAWN_WIDE = 1.3f

/** How long patches take to get to where they now lie, and what a seat has gained or paid to be read, in milliseconds. */
private const val LAYING = 500
private const val GAINING = 1600

/** How far beside a patch a touch is still for it. */
private val Reach = 12.dp

/** The board of a quilting, or an example of only some of it. */
internal fun quiltingBoard(quilting: Quilting) =
    Whole(aspect = if (quilting.isWhole) 3f else if (quilting.quilts.isEmpty()) 0.62f else 1f, isAsWide = quilting.isWhole) { pile, ui, touches, modifier -> Quilts(pile, pile.pieces.first() as Quilting, ui, touches, modifier) }

private val Quilting.isWhole get() = quilts.size > 1 && ring.isNotEmpty()

/** Those behind the ones that are offered. */
private val Quilting.later get() = if (hasLeather) ring else ring.drop(Quilting.OFFERED)

private val Patch.columns get() = shape.rows.first().length
private val Patch.rows get() = shape.rows.size

/** Where a patch lies: its [corner], and how large a square of it is there. */
internal data class PatchPlace(val corner: Offset, val unit: Float)

private fun lerp(from: PatchPlace, to: PatchPlace, by: Float) = PatchPlace(lerp(from.corner, to.corner, by), lerp(from.unit, to.unit, by))

/**
 * Where all of a [quilting] goes in the [room] there is: a strip with the time board, both seats' buttons and the far quilt, the quilt that is [near], then the patches that
 * nobody has yet, from top to bottom or, in a wide room, from left to right. An example fills the room with the part it has.
 */
internal class QuiltingPlan(private val quilting: Quilting, near: Int, room: Size, density: Density, scale: Float = 1f) : LayingPlan {
    val isWide = room.width > room.height && quilting.quilts.isNotEmpty()
    val time: Rect?
    val between: Rect?
    val far: Rect?
    override val grid: LayingGrid
    val unsewn: UnsewnPlan?
    private val reach = with(density) { Reach.toPx() }

    init {
        val px = density.density
        val gap = 7 * px
        val margin = 5 * px
        val across = if (isWide) room.height else room.width
        val along = if (isWide) room.width else room.height

        val purse = (if (isWide) PURSE_HIGH else PURSE_WIDE) * px * scale
        // Two boards and the purses between them are as long as the strip is
        val most = (across - gap * 2).let { minOf(it / 2.36f, (it - purse) / 2) }.coerceAtLeast(0f)
        val small = minOf(along * 0.255f, most)
        val band = maxOf(along * 0.2f, (74 + LABEL * scale) * px)
        val side = minOf(across, along - small - band - 2 * gap)
        val top = minOf(small + (along - small - band - side - 2 * gap) / 3, most)
        val middle = maxOf(top * 0.36f, purse)
        val edge = (across - 2 * top - middle - 2 * gap) / 2
        val start = top + gap

        // A strip across all of it, from so far along to so far, and how much of that
        fun strip(from: Float, to: Float, left: Float, right: Float) = if (isWide) Rect(from, left, to, right) else Rect(left, from, right, to)

        val isWhole = quilting.isWhole
        val alone = Rect(room.toRect().center, room.minDimension / 2 - margin)

        time = if (isWhole) strip(0f, top, edge, edge + top) else alone.takeIf { quilting.quilts.size > 1 }
        between = if (isWhole) strip(0f, top, edge + top + gap, edge + top + gap + middle) else null
        far = if (isWhole) strip(0f, top, across - edge - top, across - edge) else null
        grid = gridIn(if (isWhole) strip(start, start + side, (across - side) / 2, (across + side) / 2) else alone, density)

        val rest = if (isWhole) strip(start + side + gap, along, if (isWide) 0f else margin, if (isWide) across else across - margin) else Rect(0f, margin, room.width, room.height).takeIf { quilting.quilts.isEmpty() }
        unsewn = rest?.let { UnsewnPlan(quilting, it, isWide, px, scale) }
    }

    val hasQuilt = quilting.isWhole || quilting.quilts.size == 1

    fun gridIn(box: Rect, density: Density) = LayingGrid(box, box.width * RIM, Quilt.SIZE, density)

    /** The nearest patch, if it is near enough. */
    override fun at(finger: Offset): Laid? = unsewn?.places.orEmpty().map { (patch, place) -> patch to patch.shape.boxed(0, place.corner, place.unit).distanceTo(finger) }
        .minByOrNull { it.second }?.takeIf { it.second < reach }?.let { (patch) -> patch.lying }
}

/**
 * Where the patches of a [quilting] that nobody has yet lie in the [room] left for them: after the neutral token those for sale, with what they cost under them, then the others
 * in turn, as large as they fit.
 */
internal class UnsewnPlan(quilting: Quilting, private val room: Rect, private val isWide: Boolean, private val px: Float, scale: Float) {
    /** How large what is written under them is: three abreast have room for it. */
    val slips = if (isWide) scale else minOf(scale, room.width / ((Quilting.OFFERED + 0.7f) * SLIP * px))

    /** How large the squares of those for sale are. */
    private val unit: Float
    val pawn: Rect
    val places: Map<Patch, PatchPlace>

    init {
        val gap = 4 * px
        val label = LABEL * px * slips
        val cut = room.height * if (isWide) 0.64f else 0.62f
        val offered = quilting.offered
        // A leather patch is by itself, in the middle
        val pawnWide = if (quilting.hasLeather) 0f else PAWN_WIDE
        val each = if (isWide) cut / maxOf(offered.size, 1) else cut

        // Each is given as much as what it costs takes, which is more than a narrow one does
        fun widths(unit: Float) = offered.map { maxOf(it.columns * unit, SLIP * px * slips) }
        fun free(unit: Float) = room.width - pawnWide * unit - widths(unit).sum()

        val most = minOf((each - label - gap) / 3, 40 * px).coerceAtLeast(0f)
        unit = if (isWide) minOf(most, (room.width - 6 * px) / (5 + pawnWide)) else generateSequence(most) { it - px / 4 }.first { it < px || free(it) >= 14 * px }
        val free = free(unit)
        val first = room.left + if (isWide) 0f else free / 8

        pawn = Rect(Offset(first - unit * 0.3f, room.top + unit * 0.3f), Size(unit * 2, unit * 2.2f))
        places = buildMap {
            var next = if (quilting.hasLeather) room.left + free / 2 else first + pawnWide * unit + free / 4

            offered.zip(widths(unit)).forEachIndexed { at, (patch, width) ->
                val corner = if (isWide) {
                    Offset(room.left + pawnWide * unit + (room.width - (pawnWide + patch.columns) * unit) / 2, room.top + at * each + (each - label - patch.rows * unit) / 2)
                } else {
                    Offset(next + (width - patch.columns * unit) / 2, room.top + (3 - patch.rows) * unit / 2)
                }

                put(patch, PatchPlace(corner, unit))
                next += width + free / 4
            }
            putAll(flowing(quilting.later, Rect(room.left, room.top + cut + gap, room.right, room.bottom), unit * 0.6f, gap, px / 4))
        }
    }

    /** Where the middle of what a patch for sale costs is, and the top of that. */
    fun slipOf(patch: Patch): Offset = places.getValue(patch).let { (corner) -> Offset(corner.x + patch.columns * unit / 2, if (isWide) corner.y + patch.rows * unit + 3 * px else room.top + 3 * unit + 4 * px) }
}

/** These [patches] one after another in rows that fill [box], so much apart, with their squares as large as that allows but for [most], in steps so [fine]. */
private fun flowing(patches: List<Patch>, box: Rect, most: Float, apart: Float, fine: Float): Map<Patch, PatchPlace> =
    generateSequence(most) { it - fine }.takeWhile { it > 1 }.firstNotNullOfOrNull { unit ->
        val rows = mutableListOf(mutableListOf<Pair<Patch, Float>>())
        var along = 0f

        for (patch in patches) {
            val wide = patch.columns * unit

            if (along > 0 && along + wide > box.width) {
                rows += mutableListOf<Pair<Patch, Float>>()
                along = 0f
            }
            rows.last() += patch to along
            along += wide + apart
        }
        val talls = rows.map { row -> (row.maxOfOrNull { (patch) -> patch.rows } ?: 0) * unit }
        val all = talls.sum() + apart * (rows.size - 1)
        var down = box.top + (box.height - all) / 2

        if (all > box.height) null else rows.zip(talls).flatMap { (row, tall) ->
            val aside = row.lastOrNull()?.let { (patch, last) -> (box.width - last - patch.columns * unit) / 2 } ?: 0f

            row.map { (patch, at) -> patch to PatchPlace(Offset(box.left + aside + at, down + (tall - patch.rows * unit) / 2), unit) }.also { down += tall + apart }
        }.toMap()
    } ?: patches.associateWith { PatchPlace(box.topLeft, 0f) }

/** What there is to be seen of what has changed as the quilting [now] is shown after the [last], if it is the same game a step on. */
private class Steps(private val now: Quilting, last: Steps?) {
    private val then = last?.now?.takeIf { it.isBefore(now) }
    private val more = then?.run { quilts.zip(now.quilts) { was, quilt -> quilt.buttons - was.buttons } }.orEmpty()
    private val isLaid = then != null && (now.count > then.count || now.hasLeather != then.hasLeather)
    private val isPaid = more.any { it != 0 }

    /** The quilting before its last patch was laid, and how many have been since the first that was shown. */
    val before: Quilting? = if (isLaid) then else last?.before.takeIf { then != null }
    val laid: Int = (last?.laid ?: 0) + if (isLaid) 1 else 0

    /** What each seat has gained or paid, how often any has, and how many spaces a time token has last gone. */
    val gains: List<Int> = if (isPaid) more else last?.gains.takeIf { then != null }.orEmpty()
    val gained: Int = (last?.gained ?: 0) + if (isPaid) 1 else 0
    val gone: Int = then?.run { quilts.zip(now.quilts).maxOfOrNull { (was, quilt) -> quilt.at - was.at } } ?: 0

    private val Quilting.count get() = quilts.sumOf { it.laid.size }

    private fun Quilting.isBefore(now: Quilting) = quilts.size == now.quilts.size && now.count - count in 0..1 && quilts.zip(now.quilts).all { (was, quilt) -> was.at <= quilt.at }
}

/** How far along the last of so many [steps] is, from 0 to 1, each of which lasts so many [millis]. */
@Composable
private fun stepping(steps: Int, millis: Int): () -> Float {
    val way = gliding(steps.toFloat(), millis) { from, to, by -> lerp(maxOf(from, to - 1), to, by) }

    return { (way() - steps + 1).coerceIn(0f, 1f) }
}

/** What it is all drawn with, and how much larger than usual what is written is. */
private class Needle(val patches: ImageBitmap, val patchTags: ImageBitmap, val quilts: ImageBitmap, val timeBoard: ImageBitmap, val parts: ImageBitmap, val measurer: TextMeasurer, val gold: Color, val scale: Float)

/**
 * The [quilting] with the quilt near its player of the seat here, or at one phone of whoever's turn it is. Any patch can be held over it, where a ring on the time board shows
 * how far that would take them. Those that can be bought are ringed.
 */
@Composable
private fun Quilts(pile: PileView, quilting: Quilting, ui: TableUi, touches: Touches, modifier: Modifier) {
    val here = ui.seats.filter { it.here }.map { it.seat.index }
    val near = if (quilting.quilts.size < 2) 0 else quilting.turn?.takeIf { it in here } ?: here.firstOrNull() ?: 0
    // Where both play at one phone, each only as it is to move, for nothing to be held over the quilt of the other
    val isOwn = near in here && quilting.turn != null && (here.size == 1 || !ui.moves[Seat(near)].isNullOrEmpty())
    val held = touches.offers[Seat(near)]?.held?.laid
    val open = touches.offers.values.flatMapTo(mutableSetOf()) { it.lay.keys }

    val last = remember { arrayOfNulls<Steps>(1) }
    val steps = remember(quilting) { Steps(quilting, last[0]).also { last[0] = it } }
    val sewing = stepping(steps.laid, LAYING)
    val gaining = stepping(steps.gained, GAINING)
    val spaces = gliding(quilting.quilts.map { it.at.toFloat() }, steps.gone * TimeBoard.STEP) { from, to, by -> from.zip(to) { was, at -> lerp(was, at, by) } }
    val lastHeld = rememberLast(held)

    val resources = LocalResources.current
    val there = remember(quilting, near, isOwn) {
        if (!isOwn) emptyMap() else (quilting.offered + quilting.later).filter { it != Patch.LEATHER || quilting.turn == near }.associate { resources.getString(R.string.table_patch, it.spoken, it.price, it.time) to it.lying }
    }
    val scale = LocalDensity.current.amongTheCards().fontScale.coerceAtLeast(1f)
    val needle = Needle(patches.read(resources), patchTags.read(resources), quiltBoards.read(resources), timeBoard.read(resources), parts.read(resources), rememberTextMeasurer(cacheSize = 32), LocalTableColors.current.playable, scale)

    val planned = { room: Size, density: Density -> QuiltingPlan(quilting, near, room, density, scale) }

    Canvas(modifier.testTag(pileTag(pile.id)).semantics { contentDescription = pile.label.shown() }.laying(pile, quilting, ui, touches, held, there, of = { Seat(near) }, planned)) {
        val plan = planned(size, this)
        val by = eased(sewing())
        val placesBefore = steps.before?.takeIf { by < 1 && it.isWhole }?.let { QuiltingPlan(it, near, size, this, scale).unsewn?.places }.orEmpty()
        val quilts = quilting.quilts
        // The last patch that another has sewn on is still on its way there, from where it lay
        val flying = quilts.withIndex().firstNotNullOfOrNull { (seat, quilt) ->
            quilt.laid.lastOrNull()?.takeIf { it.patch in placesBefore && it != lastHeld && quilt.laid.size > steps.before!!.quilts[seat].laid.size }?.let { seat to it }
        }

        fun sewn(seat: Int) = quilts[seat].laid.filter { it != flying?.second }

        plan.time?.let { box -> drawTimeBoard(needle, box, quilting, spaces(), landing = held?.let { minOf(quilts[near].at + it.patch.time, TimeBoard.END) }) }
        plan.far?.let { drawQuilt(needle, plan.gridIn(it, this), 1 - near, sewn(1 - near), isTurn = quilting.turn == 1 - near) }
        if (plan.hasQuilt) drawQuilt(needle, plan.grid, near, sewn(near), isTurn = quilting.turn == near)

        plan.unsewn?.run {
            // Of whoever plans here, even as the other plays
            val purse = quilts.getOrNull(if (isOwn) near else quilting.turn ?: near)?.buttons

            if (!quilting.hasLeather) put(parts, needle.parts, pawn, PAWN)
            for ((patch, place) in places) {
                val isOffered = patch in quilting.offered
                val canPay = purse == null || patch.price <= purse
                val lying = patch.lying
                val at = placesBefore[patch]?.let { lerp(it, place, by) } ?: place

                if (held?.patch == patch) {
                    outlined(patch.shape.squares(0), at.corner, at.unit, Gone, 1.dp, dashes())
                } else {
                    drawPatch(needle, lying, at, ring = needle.gold.takeIf { lying.set in open }, alpha = if (!isOffered) LATER else if (canPay) 1f else FAINT)
                }
                if (isOffered && patch != Patch.LEATHER) drawSlip(needle, slipOf(patch), patch, canPay, density * slips)
            }
        }
        plan.between?.let { drawBetween(needle, it, plan.isWide, quilts, near, steps.gains, gaining()) }

        flying?.let { (seat, laid) ->
            val grid = if (seat == near) plan.grid else plan.gridIn(plan.far!!, this)

            drawPatch(needle, laid, lerp(placesBefore.getValue(laid.patch), PatchPlace(grid.corner(laid), grid.unit), by), isRaised = true)
        }
        if (held != null && plan.hasQuilt) {
            val isClear = held.squares.none { it in quilts[near].covered }

            drawPatch(needle, held, PatchPlace(plan.grid.corner(held), plan.grid.unit), isRaised = true, ring = if (isClear) Color.White else Amiss)
        }
    }
}

private val Patch.spoken get() = capitalized(name).replace('_', ' ')

private fun DrawScope.drawPatch(needle: Needle, laid: Laid, place: PatchPlace, isRaised: Boolean = false, ring: Color? = null, alpha: Float = 1f) {
    val (corner, unit) = place
    val squares = laid.shape.squares(laid.lie)

    shaded(squares, corner, unit, isRaised, alpha)
    outlined(squares, corner, unit, Edge, (unit * 0.05f).toDp().coerceAtLeast(0.8.dp), alpha = alpha)

    val flat = laid.copy(lie = 0)
    val isBack = laid.lie >= Laid.LIES / 2
    val pixels = needle.patches.width / ACROSS
    val (column, row) = laid.patch.at
    val whole = IntSize((flat.columns * unit).roundToInt(), (flat.rows * unit).roundToInt())

    withTransform({
        // Or the edges of those beside it on the sheet show
        clipRect(corner.x, corner.y, corner.x + laid.columns * unit, corner.y + laid.rows * unit)
        translate(corner.x + laid.columns * unit / 2, corner.y + laid.rows * unit / 2)
        rotate(90f * (laid.lie % 4), Offset.Zero)
        if (isBack) scale(-1f, 1f, Offset.Zero)
        translate(-whole.width / 2f, -whole.height / 2f)
    }) {
        fun cloth(sheet: ImageBitmap) = drawImage(sheet, IntOffset(column * pixels, row * pixels), IntSize(flat.columns * pixels, flat.rows * pixels), IntOffset.Zero, whole, alpha, filterQuality = FilterQuality.Medium)

        cloth(needle.patches)
        if (isBack) cloth(needle.patchTags)
    }
    if (ring != null) outlined(squares, corner, unit, ring, 2.dp)
}

private fun DrawScope.drawQuilt(needle: Needle, grid: LayingGrid, seat: Int, laid: List<Laid>, isTurn: Boolean) {
    slab(grid.board)
    put(quiltBoards, needle.quilts, grid.board, column = seat % 2)
    if (isTurn) grid.board.inflate(1.dp.toPx()).let { drawRect(needle.gold, it.topLeft, it.size, style = Stroke(2.5.dp.toPx())) }
    for (each in laid) drawPatch(needle, each, PatchPlace(grid.corner(each), grid.unit))
}

/** Where a space of the time board is on [board], or a place on the way from one to the next. */
private fun spotOn(board: Rect, space: Float): Offset {
    // While either token moves, rounding can put one that is at the end a hair past it
    val along = minOf(space, TimeBoard.END.toFloat())
    val (from, to) = listOf(along.toInt(), ceil(along).toInt()).map { TimeBoard.spots[it].let { (x, y) -> Offset(x, y) } }

    return board.topLeft + lerp(from, to, along % 1) * board.width
}

private fun DrawScope.drawTimeBoard(needle: Needle, board: Rect, quilting: Quilting, spaces: List<Float>, landing: Int?) {
    val cell = board.width * 0.119f

    slab(board)
    put(timeBoard, needle.timeBoard, board)
    for (space in quilting.leathers) {
        withTransform({
            spotOn(board, space - 0.5f).let { translate(it.x, it.y) }
            rotate(((space % 4 * 0.08 - 0.12) * 180 / PI).toFloat(), Offset.Zero)
        }) { drawPatch(needle, Patch.LEATHER.lying, PatchPlace(Offset(-cell * 0.42f, -cell * 0.42f), cell * 0.84f)) }
    }
    if (landing != null) {
        for ((color, wide) in listOf(Color.Black to 4.dp, needle.gold to 2.5.dp)) drawCircle(color, cell * 0.46f, spotOn(board, landing.toFloat()), style = Stroke(wide.toPx()))
    }

    // Whoever's turn it is lies on top
    quilting.quilts.indices.sortedBy { it == quilting.turn }.forEachIndexed { order, seat ->
        val isOver = order > 0 && abs(spaces[seat] - spaces[1 - seat]) < 0.5f

        put(parts, needle.parts, Rect(spotOn(board, spaces[seat]) - Offset(0f, if (isOver) cell * 0.22f else 0f), cell * 0.51f), TOKENS + seat % 2)
    }
}

private fun DrawScope.written(needle: Needle, words: String, size: Float, weight: FontWeight = FontWeight.Bold): TextLayoutResult =
    needle.measurer.measure(words, TextStyle(fontSize = size.toSp(), fontWeight = weight))

/** What a patch costs, as its tag has it, so that it can be read however small that is, under the [middle] of it, with so large a [unit]. */
private fun DrawScope.drawSlip(needle: Needle, middle: Offset, patch: Patch, canPay: Boolean, unit: Float) {
    val (price, time) = listOf(patch.price, patch.time).map { written(needle, "$it", size = 13 * unit) }
    val wide = price.size.width + time.size.width + 40 * unit
    val box = Rect(middle - Offset(wide / 2, 0f), Size(wide, 18 * unit))
    var left = box.left + 6 * unit

    slab(box, Tag, down = 1.5.dp)
    drawText(price, if (canPay) Price else Short, Offset(left, box.center.y - price.size.height / 2f))
    left += price.size.width + 2 * unit
    put(parts, needle.parts, Rect(Offset(left, box.top + 3 * unit), Size(12 * unit, 12 * unit)), BUTTON)
    left += 17 * unit
    drawText(time, Time, Offset(left, box.center.y - time.size.height / 2f))
    left += time.size.width + 2 * unit

    drawPath(outline(listOf(0 to 0, 8 to 0, 0 to 11, 8 to 11).map { (x, y) -> Offset(left + x * unit, box.top + (3.5f + y) * unit) }), Time)
}

/** Each seat's buttons beside its own quilt, and between them the tile for filling seven by seven, which goes to whoever has it. */
private fun DrawScope.drawBetween(needle: Needle, box: Rect, isWide: Boolean, quilts: List<Quilt>, near: Int, gains: List<Int>, gaining: Float) {
    // As large as leaves room for the tile
    val unit = minOf(density * needle.scale, if (isWide) minOf(box.width * 0.4f / PURSE_WIDE, box.height / PURSE_HIGH) else minOf(box.width / PURSE_WIDE, box.height * 0.3f / PURSE_HIGH))
    val purse = Size(PURSE_WIDE * unit, PURSE_HIGH * unit)
    val owner = quilts.indexOfFirst { it.hasTile }
    val pull = if (owner < 0) 0 else if (owner == near) 1 else -1
    val (mine, theirs) = if (isWide) {
        listOf(box.left, box.right - purse.width).map { Offset(it, box.center.y - purse.height / 2) }
    } else {
        listOf(box.bottom - purse.height, box.top).map { Offset(box.center.x - purse.width / 2, it) }
    }.map { Rect(it, purse) }
    val room = if (isWide) box.width - 2 * purse.width else box.height - 2 * purse.height
    val side = if (isWide) minOf(box.height, room - 6 * density) else minOf(box.width, (room - 6 * density) / 0.75f)
    val tile = Rect(box.center + if (isWide) Offset(-pull * (room - side) / 2, 0f) else Offset(0f, pull * (room - side * 0.75f) / 2), side / 2)

    put(parts, needle.parts, tile, SPECIAL)
    if (owner >= 0) drawRect(Slips[owner % 2], tile.topLeft + Offset(side * 0.0375f, side * 0.158f), Size(side * 0.925f, side * 0.684f), style = Stroke(2.dp.toPx()))
    drawPurse(needle, mine, quilts[near], near, gains.getOrElse(near) { 0 }, gaining, unit)
    drawPurse(needle, theirs, quilts[1 - near], 1 - near, gains.getOrElse(1 - near) { 0 }, gaining, unit, isAtTop = !isWide)
}

/** How many buttons a seat has, and how many are sewn on its quilt, and for a while over it, or under one that [isAtTop], what it has [gained] or paid. */
private fun DrawScope.drawPurse(needle: Needle, box: Rect, quilt: Quilt, seat: Int, gained: Int, by: Float, unit: Float, isAtTop: Boolean = false) {
    val buttons = written(needle, "${quilt.buttons}", size = 17 * unit)
    val sewn = written(needle, "+${quilt.sewnOn}", size = 11.5f * unit, FontWeight.SemiBold)
    val start = box.center.x - (buttons.size.width + 21 * unit) / 2

    slab(box, Slips[seat % 2], round = 5.dp, down = 2.dp)
    put(parts, needle.parts, Rect(Offset(start, box.top + 3 * unit), Size(18 * unit, 18 * unit)), BUTTON)
    drawText(buttons, Ink, Offset(start + 21 * unit, box.top + 12 * unit - buttons.size.height / 2f))
    drawText(sewn, Ink, Offset(box.center.x - sewn.size.width / 2f, box.top + 28 * unit - sewn.size.height / 2f))
    if (gained == 0 || by == 1f) return

    val alpha = ((1 - by) * 3).coerceAtMost(1f)
    val change = written(needle, gained.signed, size = 15 * unit)
    val away = (2 + 10 * eased(by * 3)) * unit
    val at = Offset(box.center.x, if (isAtTop) box.bottom + away else box.top - away)

    drawRoundRect(Ink, at - Offset(20 * unit, 11 * unit), Size(40 * unit, 22 * unit), CornerRadius(11 * unit), alpha = alpha)
    drawText(change, if (gained > 0) Gained else Paid, at - change.size.toSize().toRect().center, alpha)
}
