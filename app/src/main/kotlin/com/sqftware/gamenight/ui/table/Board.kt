package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.size
import androidx.compose.ui.unit.width
import androidx.compose.ui.zIndex
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.ui.pieces.Poster
import com.sqftware.gamenight.ui.pieces.PrintedLine
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.felt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/** How long a cell that holds a column may be, in its widths, and how long it is if it can be, for a few pieces to lie clear of each other. */
private val ColumnLength = 3f..7.5f
private const val CLEAR = 5.4f

/** The width worth giving that up for. */
private val Touchable = 28.dp

/** How much of a cell's length a point painted on it takes. */
private const val POINT = 0.92f

private val Frame = 4.dp

/** How much of its row's height a piece thrown onto the board is. */
private const val THROWN = 0.6f

private val Walnut = listOf(Color(0xFF5E3E27), Color(0xFF4A301E))
private val Ridge = Color(0xFF38230F)
private val LightMark = Color(0xFFC9A673)
private val DarkMark = Color(0xFF74382A)

/** A square of maple or of walnut, through which the grain of the board shows. */
private val LightSquare = Color(0xFFE6CB98)
private val DarkSquare = Color(0xFF8A5A36)
private const val INLAID = 0.86f

/** Under what is attacked. */
private val Danger = Color(0xFFD8342B)

/** A square of felt, and an upright board in its front and behind its holes. Each is so far from its middle to its edge, and to a ring around it, for the width of a square. */
private val Felt = Color(0xFF1E8049)
private val Front = listOf(Color(0xFF2A62D0), Color(0xFF1C4FB4))
private val Behind = Color(0xFF0D2547)
private const val HOLE = 0.39f
private const val RIM = 0.42f

/** What a tray is made of, for a cell that is in one. */
internal val Shade.plastic: Color? get() = when (this) {
    Shade.RED_TRAY -> Color(0xFFD3302F)
    Shade.BLUE_TRAY -> Color(0xFF1D6FD1)
    else -> null
}

/** How tall a cell of a printed board is, and how much of its width and height what lies in one takes up: nearly all of a space, but in the middle only so much. */
private const val PRINTED_ASPECT = 1.3f
private val InSpace = Size(0.95f, 0.95f)
private val InMiddle = Size(0.8f, 0.64f)

/** What is printed there: the rim of the board, and the frame of its middle, with a line around it, the light bulbs in it and what it is around. */
private val Rim = Color(0xFF5B1550)
private val Marquee = Color(0xFF25309B)
private val Outline = Color(0xFFDB3F7A)
private val Bulb = Color(0xFFFBF6CE)
private val Stage = Color(0xFFD9D412)

/** How many squares in from each side a board of felt has its dots. */
private const val DOTTED = 2

/** How wide a piece is in a square, for the width of that. */
internal const val IN_SQUARE = 0.84f

/** How long the pieces that won hop for, how often and how high, for their height, and how much later each column of them starts. */
private const val HOP_MILLIS = 900
private const val HOPS = 2
private const val HOP = 0.3f
private const val HOP_LATER_MILLIS = 60

/** How often the rings around what won on an upright board swell, and how long that takes them. */
private const val BEATS = 4
private const val BEAT_MILLIS = 300

/** Where a pile lies on a board: all of it, what of that is its cell, how wide a [piece] of it is, and where in it each of those lies. */
class Spread(val all: DpRect, val cell: DpRect, val piece: Dp, val at: (Int) -> DpOffset)

/** The piles that lie in the cells of a board. */
class Board(cells: Map<PilePlace.Cell, PileView>) {
    /** The farthest first, for what stands nearer to be in front of it. */
    val cells = cells.toList().sortedBy { (cell, _) -> cell.row }.toMap()

    private val columns = cells.keys.maxOf { it.column + it.columns }
    private val rows = cells.keys.maxOf { it.row + it.rows }
    private val hasColumns = cells.any { (cell, pile) -> pile.layout == PileLayout.COLUMN && cell.rows == 1 }
    private val isLined = cells.values.any { it.layout == PileLayout.ROW }

    /** How it lies, unless it is seen from straight above or in front. */
    val slant = if (cells.keys.any { it.isSlanted }) Slant(columns, rows) else null

    private val isPrinted = cells.keys.any { it.shade == Shade.PRINTED }
    private val aspect = if (slant != null) 1f else if (isPrinted) PRINTED_ASPECT else cells.values.maxOf { it.kind.look.aspect }
    private val frame = if (slant == null) Frame else 0.dp

    /** How many cells wide and long it looks. */
    private val extent = slant?.size ?: Size(columns.toFloat(), rows.toFloat())

    val isUpright = cells.keys.any { it.isUpright }
    val plastic: Color? = cells.keys.firstNotNullOfOrNull { it.shade.plastic }
    val edge: Color = plastic ?: if (isUpright) Front.last() else if (isPrinted) Rim else Ridge

    fun isFar(cell: PilePlace.Cell): Boolean = cell.row + cell.rows <= rows / 2

    /** The size of a cell in so much room: as wide as it can well be, and then as long. */
    fun cell(width: Dp, height: Dp): DpSize {
        val room = (height - frame * 2) / extent.height
        val widest = if (hasColumns) max(room / CLEAR, min(room / ColumnLength.start, Touchable)) else room / aspect
        val across = min((width - frame * 2) / extent.width, widest).coerceAtLeast(1.dp)

        return DpSize(across, if (hasColumns) room.coerceIn(across * ColumnLength.start, across * ColumnLength.endInclusive) else across * aspect)
    }

    /** The cell so many columns and rows from the far left corner. */
    private fun at(column: Int, row: Int): PilePlace.Cell? = cells.keys.firstOrNull { column - it.column in 0 until it.columns && row - it.row in 0 until it.rows }

    /** Where [pile] lies in [cell] when that is seen from straight above, where each is of this [size] and they are the [whole] board. */
    fun flat(cell: PilePlace.Cell, pile: PileView, size: DpSize, whole: DpSize): Spread {
        val corner = DpOffset(size.width * cell.column, size.height * cell.row)
        // Not as the box has them, which is only nearly so
        val (across, long) = if (pile.layout == PileLayout.ROW) DpSize(whole.width, whole.height - corner.y) else DpSize(size.width * cell.columns, size.height * cell.rows)
        val box = DpRect(corner, DpSize(across, long))
        val share = when (cell.shade) {
            Shade.PRINTED -> InSpace
            Shade.MARQUEE -> InMiddle
            else -> null
        }
        if (share != null) {
            val rows = if (pile.layout == PileLayout.COLUMN) pile.pieces.size.coerceAtLeast(1) else 1
            val wide = min(across * share.width, long * share.height / (pile.kind.look.aspect * rows))
            val tall = wide * pile.kind.look.aspect

            return Spread(box, box, wide, at = { DpOffset((across - wide) / 2, (long - tall * rows) / 2 + tall * if (rows > 1) it else 0) })
        }

        val piece = if (across == long || cell.isUpright) across * IN_SQUARE else across
        val inset = (across - piece) / 2
        val top = pile.pieces.lastIndex
        val each = across * pile.kind.look.aspect
        val step = if (top < 1) each else min(each, (long - each) / top)

        return Spread(box, box, piece, at = { DpOffset(inset, inset + if (isFar(cell)) step * it else long - each - step * it) })
    }

    /** What a board of cells of this [size] is made of or printed with. */
    fun surface(size: DpSize): Modifier = when {
        plastic != null -> Modifier
        isPrinted -> {
            val middle = cells.keys.filter { it.shade == Shade.MARQUEE }

            Modifier.printed(size, middle.minOf { it.column }, middle.minOf { it.row }, middle.maxOf { it.column + it.columns }, middle.maxOf { it.row + it.rows })
        }
        else -> Modifier.walnut()
    }

    /** As [flat], however it is seen. */
    fun spread(cell: PilePlace.Cell, pile: PileView, size: DpSize, whole: DpSize): Spread = slant?.spread(cell, pile, size.width) ?: flat(cell, pile, size, whole)

    /** Whether there is a heavy line between [cell] and the one so much before it. */
    fun isParted(cell: PilePlace.Cell, across: Int = 0, down: Int = 0): Boolean = at(cell.column - across, cell.row - down)?.let { it.part != cell.part } == true

    /** Whether there is a dot where the upper left corner of [cell] is. */
    fun isDotted(cell: PilePlace.Cell): Boolean = cell.shade == Shade.FELT && cell.column in listOf(DOTTED, columns - DOTTED) && cell.row in listOf(DOTTED, rows - DOTTED)

    /** Its size without its frame: cloth to throw dice on is up to twice as deep as a cell, if [height] allows. */
    fun size(cell: DpSize, height: Dp): DpSize {
        val least = cell.height * extent.height

        return DpSize(cell.width * extent.width, if (isLined) (height - frame * 2).coerceIn(least, least + cell.height) else least)
    }

    /** How much of [room] it takes with its frame. */
    fun height(width: Dp, room: Dp): Dp = size(cell(width, room), room).height + frame * 2
}

@Composable
fun BoardCells(board: Board, seats: List<SeatUi>, touches: Map<PileId, Touch>, modifier: Modifier = Modifier) {
    // In any language, for a piece to be dragged the way the finger goes
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier, Alignment.Center) {
            val size = board.cell(maxWidth, maxHeight)
            val whole = board.size(size, maxHeight)
            val drag = remember(board.cells) { Drag() }
            val flight = LocalFlight.current

            fun glow(cell: PilePlace.Cell, pile: PileView) = pile.glow[0].takeUnless { cell.isUpright || it != Glow.MOVED && !flight.isSeen }
            fun at(box: DpRect) = Modifier.absoluteOffset(box.left, box.top).size(box.size)

            val spreads = remember(board.cells, size, whole) { board.cells.map { (cell, pile) -> Triple(cell, pile, board.spread(cell, pile, size, whole)) } }
            val framed = Modifier.background(board.edge, RoundedCornerShape(Gap)).padding(Frame).size(whole).then(board.surface(size))

            Box((if (board.slant == null) framed else Modifier.size(whole)).dragging(drag, spreads.map { (_, pile, spread) -> pile to spread.all }, whole, touches), AbsoluteAlignment.TopLeft) {
                // All of them first, since a ring around one pile goes over the cells beside it
                Box(board.slant?.lay(size.width) ?: Modifier, AbsoluteAlignment.TopLeft) {
                    for ((cell, pile) in board.cells) {
                        val marked = when {
                            pile.layout == PileLayout.ROW -> Modifier.lined()
                            board.slant != null -> Modifier.printed(cell, board.isFar(cell)).glowing(glow(cell, pile).takeIf { cell.columns == 1 })
                            else -> Modifier.painted(cell.shade, pile.layout, board.isFar(cell)).glowing(glow(cell, pile))
                        }

                        Box(at(board.flat(cell, pile, size, whole).cell).then(marked), Alignment.Center) {
                            if (cell.shade == Shade.MARQUEE && pile.pieces.isEmpty()) {
                                PrintedLine(pile.label.uppercase(), size.width * (cell.rows + 1) / pile.label.length, Poster.copy(Color.White))
                            }
                        }
                    }
                    for ((cell, pile) in board.cells) {
                        Box(at(board.flat(cell, pile, size, whole).cell).ruled(board.isDotted(cell), left = board.isParted(cell, across = 1), top = board.isParted(cell, down = 1)))
                    }
                }
                // Where nothing takes it, a touch would go to a cell beside that has something to, so narrow are they
                Box(Modifier.matchParentSize().pointerInput(Unit) {})
                for ((cell, pile, spread) in spreads) {
                    val owner = seats.firstOrNull { it.seat == pile.id.seat }

                    if (pile.layout == PileLayout.ROW) {
                        BoardRow(pile, owner, touches[pile.id], min(size.height * THROWN, TableCard), at(spread.all))
                    } else {
                        val why = glow(cell, pile)
                        // In a tray, a piece hides all of the cell behind it
                        val isRinged = why == Glow.WON && cell.shade.plastic != null
                        val lifted = if (drag.pile == pile.id || isRinged) Modifier.zIndex(1f) else Modifier
                        val ring = if (isRinged) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, size.width * pile.kind.look.corner, inset = Ring) else Modifier

                        BoardCell(pile, owner, touches[pile.id], spread, drag, at(spread.all).then(lifted).hopping(why, cell.column).then(ring))
                        if ((touches[pile.id] as? Touch.Pieces)?.offer?.isPicked(pile.id, pile.pieces.lastIndex) == true) {
                            for ((_, other, behind) in spreads) {
                                val hidden = behind.cell.within(spread.all).takeIf { it.width > 1.dp && it.height > 1.dp }

                                (touches[other.id] as? Touch.Whole)?.let { if (hidden != null) Hidden(it, at(hidden)) }
                            }
                        }
                    }
                }
                // Over what is behind it
                for ((cell, pile, spread) in spreads.filter { (cell, _) -> cell.isUpright }) {
                    Box(at(spread.cell).holed(cell.rows, pile.glow, isOpen = touches[pile.id] is Touch.Whole))
                }
            }
        }
    }
}

/** The part of where a piece may go that its own tower stands in front of. Two quick taps on that only pick the piece and go no further. */
@Composable
private fun Hidden(whole: Touch.Whole, modifier: Modifier) {
    val now by rememberUpdatedState(whole)

    Box(
        modifier.background(LocalTableColors.current.playable.copy(alpha = 0.35f), RoundedCornerShape(Gap)).pointerInput(Unit) {
            delay(viewConfiguration.doubleTapTimeoutMillis)
            detectTapGestures { now.onTouch() }
        },
    )
}

private fun DpRect.within(other: DpRect) = DpRect(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))

/** A pile in its cell, all of which can be touched for its top piece, since that is the only one that moves. */
@Composable
private fun BoardCell(pile: PileView, owner: SeatUi?, touch: Touch?, spread: Spread, drag: Drag, modifier: Modifier) {
    val top = pile.pieces.lastIndex
    val touched = (touch as? Touch.Pieces)?.takeIf { it.offer.canTouch(pile.id, top) }
    val flight = LocalFlight.current
    val isSquaredUp = pile.layout == PileLayout.STACK && (pile.place as? PilePlace.Cell)?.shade == Shade.MARQUEE
    val touching = if (touched == null) modifier else modifier.clickable(interactionSource = null, indication = null) { touched.onTouch(top) }

    // Of one that is squared up, the top piece may be yet to land
    val shown = pile.pieces.indices.toList().let { if (isSquaredUp) it.takeLast(2) else it }

    PilePieces(pile, shown, owner, touch, spread.piece, touching, countedIn = null, at = { index ->
        val at = spread.at(index)
        val aloft = (at.y + spread.all.width) * flight.aloft(PiecePlace(pile.id, index))

        Offset(at.x.toPx(), (at.y - aloft).toPx()) + if (drag.pile == pile.id && index == top) drag.by else Offset.Zero
    })
}

/** A pile that has the rest of the board to itself, in the middle of it. */
@Composable
private fun BoardRow(pile: PileView, owner: SeatUi?, touch: Touch?, piece: Dp, modifier: Modifier) {
    val step = piece + Gap * 2

    Box(modifier, Alignment.Center) {
        PilePieces(pile, pile.pieces.indices.toList(), owner, touch, piece, Modifier.size(step * pile.pieces.size - Gap * 2, piece), countedIn = null, at = { Offset((step * it).toPx(), 0f) })
    }
}

@Composable
private fun Modifier.glowing(glow: Glow?): Modifier {
    val gold = LocalTableColors.current.playable

    return when (glow) {
        null -> this
        Glow.MOVED -> background(gold.copy(alpha = 0.35f))
        Glow.THREATENED -> background(Brush.radialGradient(listOf(Danger, Danger.copy(alpha = 0.2f))))
        Glow.WON -> background(Brush.radialGradient(listOf(gold, gold.copy(alpha = 0.3f))))
    }
}

/** With a dot in its corner if it is [dotted], and a heavy line along its [left] and its [top]. */
private fun Modifier.ruled(dotted: Boolean, left: Boolean, top: Boolean): Modifier = drawBehind {
    if (dotted) drawCircle(Color.Black, 3.dp.toPx(), Offset.Zero)
    if (left) drawLine(Ridge, Offset.Zero, Offset(0f, size.height), Frame.toPx())
    if (top) drawLine(Ridge, Offset.Zero, Offset(size.width, 0f), Frame.toPx())
}

/** The front of an upright board, with a hole in each of its rows, and around some of those why to look at them. It shows whether it [isOpen] to be dropped into. */
@Composable
private fun Modifier.holed(rows: Int, glow: Map<Int, Glow>, isOpen: Boolean): Modifier {
    val gold = LocalTableColors.current.playable
    val flight = LocalFlight.current
    val beat = beating(Glow.WON in glow.values)

    return drawWithCache {
        val across = size.width
        val middles = List(rows) { Offset(across / 2, size.height - across * (it + 0.5f)) }
        val front = Path().apply {
            fillType = PathFillType.EvenOdd
            // Over the edge of the next, or a seam would show between them
            addRect(Rect(Offset.Zero, Size(across + 1, size.height)))
            middles.forEach { addOval(Rect(it, across * HOLE)) }
        }

        onDrawBehind {
            drawPath(front, Brush.verticalGradient(Front))
            for (middle in middles) {
                // The shade of the board on what is behind it
                drawCircle(Brush.radialGradient(0.72f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.45f), center = middle, radius = across * HOLE), across * HOLE, middle)
                drawCircle(Front.last(), across * (HOLE + 0.01f), middle, style = Stroke(across * 0.03f))
                drawCircle(Color.White, across * (HOLE + 0.05f), middle, alpha = 0.12f, style = Stroke(across * 0.04f))
            }
            // Not before what was dropped there has landed
            for ((position, why) in if (flight.dropped.isEmpty() || flight.progress.value >= LANDED) glow else emptyMap()) {
                val stroke = across * if (why == Glow.WON) 0.05f + 0.03f * beat.value else 0.03f

                // White with a dark edge, to be seen on a disc of any color
                drawCircle(Color.Black, across * RIM, middles[position], alpha = 0.6f, style = Stroke(stroke + across * 0.04f))
                drawCircle(Color.White, across * RIM, middles[position], style = Stroke(stroke))
            }
            if (isOpen) {
                drawLine(gold, Offset(across * 0.25f, 0f), Offset(across * 0.75f, 0f), 3.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** From 0 to 1 and back, and at last to 1, if it is for something that won. */
@Composable
private fun beating(hasWon: Boolean): State<Float> {
    val beat = remember { Animatable(0f) }
    LaunchedEffect(hasWon) {
        if (hasWon) {
            beat.animateTo(1f, repeatable(BEATS * 2 - 1, tween(BEAT_MILLIS), RepeatMode.Reverse))
        }
    }

    return beat.asState()
}

/** Has the pieces that won hop, in a wave from the left. */
@Composable
private fun Modifier.hopping(glow: Glow?, column: Int): Modifier {
    if (glow != Glow.WON) return this

    val part = remember { Animatable(0f) }
    LaunchedEffect(part) { part.animateTo(1f, tween(HOP_MILLIS, delayMillis = column * HOP_LATER_MILLIS, easing = LinearEasing)) }

    return graphicsLayer { translationY = -size.height * HOP * abs(sin(PI.toFloat() * HOPS * part.value)) }
}

/** Wood with its grain, in the shade of the frame around it. */
private fun Modifier.walnut(): Modifier = drawWithCache {
    val random = Random(seed = 1)
    val grain = generateSequence(0f) { it + random.nextInt(2, 9).dp.toPx() }.takeWhile { it < size.width }.map { it to (random.nextFloat() - 0.6f) * 0.3f }.toList()

    onDrawBehind {
        drawRect(Brush.verticalGradient(Walnut))
        for ((x, tone) in grain) {
            drawLine(if (tone > 0) Color.White else Color.Black, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx(), alpha = abs(tone))
        }
    }
}.innerShadow(RectangleShape, Shadow(radius = 10.dp, color = Color.Black, alpha = 0.5f))

/** White, but for a middle in a frame of light bulbs, which is so many cells of this [size] from its [left] and [top] to its [right] and [bottom]. */
private fun Modifier.printed(size: DpSize, left: Int, top: Int, right: Int, bottom: Int): Modifier = drawWithCache {
    val (across, long) = size.toSize()
    val frame = Rect(left * across, top * long, right * across, bottom * long).deflate(across * 0.04f)
    val wide = across * 0.16f
    val bulbs = frame.deflate(wide / 2)
    val (inRow, inColumn) = listOf(bulbs.width, bulbs.height).map { (it / (wide * 1.3f)).roundToInt() }

    onDrawBehind {
        drawRect(Color.White)
        for ((edge, color) in listOf(-0.15f to Outline, 0f to Marquee, 1f to Outline, 1.15f to Stage)) {
            val part = frame.deflate(wide * edge)

            drawRoundRect(color, part.topLeft, part.size, CornerRadius(wide * (1.2f - edge).coerceAtLeast(0f)))
        }
        for (each in 0..inRow) {
            for (y in listOf(bulbs.top, bulbs.bottom)) drawCircle(Bulb, wide * 0.3f, Offset(bulbs.left + bulbs.width * each / inRow, y))
        }
        for (each in 1 until inColumn) {
            for (x in listOf(bulbs.left, bulbs.right)) drawCircle(Bulb, wide * 0.3f, Offset(x, bulbs.top + bulbs.height * each / inColumn))
        }
    }
}

/** Set into the wood and lined with the table's own cloth. */
@Composable
private fun Modifier.lined(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Gap)

    return padding(Frame).felt(scheme.surface, scheme.surfaceVariant, shape).innerShadow(shape, Shadow(radius = 8.dp, color = Color.Black, alpha = 0.6f))
}

private fun Modifier.painted(shade: Shade, layout: PileLayout, far: Boolean): Modifier {
    val isSquare = layout != PileLayout.COLUMN
    val color = when (shade) {
        Shade.PLAIN -> return background(rounded(lerp(Ridge, Walnut.first(), 0.4f), Ridge))
        Shade.LIGHT -> if (isSquare) LightSquare else LightMark
        Shade.DARK -> if (isSquare) DarkSquare else DarkMark
        Shade.FELT -> Felt
        Shade.HOLES -> return background(Behind)
        // Which are printed
        Shade.SHEET, Shade.PRINTED, Shade.MARQUEE -> return this
        Shade.RED_TRAY, Shade.BLUE_TRAY -> return padding(Frame).background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(Frame))
    }
    if (isSquare) {
        return background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.06f), lerp(color, Color.Black, 0.08f))), alpha = if (shade == Shade.FELT) 1f else INLAID)
            .border(Dp.Hairline, Color.Black.copy(alpha = if (shade == Shade.FELT) 0.6f else 0.25f))
    }

    return drawWithCache {
        val (base, tip) = if (far) 0f to size.height * POINT else size.height to size.height * (1 - POINT)
        val point = size.point(base, tip)

        onDrawBehind { drawPath(point, rounded(color, lerp(color, Color.Black, 0.25f))) }
    }
}

/** A triangle so wide, from its [base] to its [tip]. */
internal fun Size.point(base: Float, tip: Float) = Path().apply {
    moveTo(0f, base)
    lineTo(width, base)
    lineTo(width / 2, tip)
    close()
}

/** Lighter along its [middle] than at its [sides]. */
private fun rounded(middle: Color, sides: Color) = Brush.horizontalGradient(0f to sides, 0.35f to middle, 0.65f to middle, 1f to sides)
