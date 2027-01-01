package com.sqftware.gamenight.ui.table

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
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
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Prop
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.SlideBoard
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.inHand
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.seenAt
import com.sqftware.gamenight.table.turns
import com.sqftware.gamenight.ui.Mark
import com.sqftware.gamenight.ui.pieces.ContraptionFace
import com.sqftware.gamenight.ui.pieces.FillingFace
import com.sqftware.gamenight.ui.pieces.eased
import com.sqftware.gamenight.ui.pieces.FillingLook
import com.sqftware.gamenight.ui.pieces.InkFace
import com.sqftware.gamenight.ui.pieces.LocalBoardTurned
import com.sqftware.gamenight.ui.pieces.PieceLook
import com.sqftware.gamenight.ui.pieces.PrintedLine
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.pieces.pictured
import com.sqftware.gamenight.ui.target
import com.sqftware.gamenight.ui.theme.LocalTableColors
import com.sqftware.gamenight.ui.theme.felt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.delay

/** How long a cell that holds a column may be, in its widths, and how long it is if it can be, for a few pieces to lie clear of each other. */
private val ColumnLength = 3f..7.5f
private const val CLEAR = 5.4f

/** The width worth giving that up for. */
private val TouchableColumn = 28.dp

/** How much of a cell's length a point painted on it takes. */
private const val POINT = 0.92f

internal val Frame = 4.dp

/** Half the side of a triangle, which is at most as large as one on a rack. */
private val HalfTriangle = 28.dp

/** How much of its row's height a piece thrown onto the board is. */
private const val THROWN = 0.6f

private val Walnut = listOf(Color(0xFF5E3E27), Color(0xFF4A301E))
private val Ridge = Color(0xFF38230F)

/** The field that points are painted on, and the two kinds of those, which both stand out from it as do checkers of either color. */
private val Field = listOf(Color(0xFFB58A5E), Color(0xFF9A7049))
private val LightPoint = Color(0xFFEBD5A6)
private val DarkPoint = Color(0xFF7E2A1D)
private val Shade.point: Color? get() = when (this) {
    Shade.LIGHT -> LightPoint
    Shade.DARK -> DarkPoint
    else -> null
}

/** Where the last move went from and to on a board of squares or points, on whose wood gold is lost. In a hole it would pass for a marble. */
internal val Moved = Color(0xFFFFD21F)

/** A square of maple or of walnut, through which the grain of the board shows. */
private val LightSquare = Color(0xFFE6CB98)
private val DarkSquare = Color(0xFF8A5A36)
private const val INLAID = 0.86f

/** A board of cardboard, and the soft inks it is printed in. */
private val Black = Color(0xFF14151C)
internal val Dye.print: Color get() = when (this) {
    Dye.RED -> Color(0xFFD95A66)
    Dye.ORANGE -> Color(0xFFE0BF95)
    Dye.YELLOW -> Color(0xFFF5EA55)
    Dye.GREEN -> Color(0xFF55B894)
    Dye.BLUE -> Color(0xFF6F9DDD)
    Dye.PURPLE -> Color(0xFFA98BC9)
    Dye.WHITE, Dye.IVORY -> Color(0xFFF6F1E1)
    Dye.BLACK -> Black
    Dye.BROWN -> Color(0xFF9A7355)
    Dye.PINK -> Color(0xFFE79AC8)
}

/** Under what is attacked. */
internal val Danger = Color(0xFFD8342B)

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

/** How dark it is in an opening of one. */
internal val Opening = Color.Black.copy(alpha = 0.35f)

/** How many squares in from each side a board of felt has its dots. */
private const val DOTTED = 2

/** How wide a piece is in a square, for the width of that. */
private const val IN_SQUARE = 0.84f

/** Whether nothing of it is to be seen but what lies there, which takes up nearly all of it. */
private val PilePlace.Cell.isBare get() = shade in listOf(Shade.BARE, Shade.SPACE, Shade.ADDED, Shade.GRID, Shade.OUTLINED, Shade.CHOICE)

/** How much of this cell there is on each side of a piece [wide] in it that has this [look]. */
internal fun PilePlace.Cell.beside(wide: Dp, look: PieceLook): Dp = wide * (1 / (if (isBare) look.inCell else IN_SQUARE) - 1) / 2

/** In a cell one card tall, more cards than this stay as wide as this many would be, and lie on each other as in a hand. */
private const val FEW = 3

/** How much of a card of a fan shows from under the next, in card widths, if there is room for it: its rank, or of one that lies face down only its edge. */
private const val FACE_SHOWS = 0.58f
private const val BACK_SHOWS = 0.18f

/** How much of a square a piece leaves to what is printed there. */
private const val PRINT = 0.42f

/** How wide the line along the edge of a space is, for the width of a cell, and the corner with the way to all of a board. */
private const val EDGE = 0.4f

/** How many times as wide as a space what reaches far past it is. */
private const val FAR_PAST = 2

/** How far from the middle of its length something long still hides a space, in lengths. */
private const val SLIM = 0.15
private val Beside = 40.dp

/** The circle that fits in the middle of a cell, however long that is. */
private val Around = GenericShape { size, _ -> addOval(Rect(size.center, size.minDimension / 2)) }

/** With a corner in the middle of each side. */
internal val Diamond = GenericShape { size, _ ->
    moveTo(size.width / 2, 0f)
    lineTo(size.width, size.height / 2)
    lineTo(size.width / 2, size.height)
    lineTo(0f, size.height / 2)
    close()
}

/** How long the pieces that won hop for, how often and how high, for their height, and how much later each column of them starts. */
private const val HOP_MILLIS = 900
private const val HOPS = 2
private const val HOP = 0.3f
private const val HOP_LATER_MILLIS = 60

/** How often the rings around what won on an upright board swell, and how long that takes them. */
private const val BEATS = 4
private const val BEAT_MILLIS = 300

/** How much there is left to see of a panel that is only to be looked past. */
private const val PASSED = 0.22f

/** And of a piece that is only aimed at an empty place, until a second tap puts it there. */
private const val AIMED = 0.4f

/** How much of its width the ring in a piece that won takes at most, on either side, for what is in it to be seen on a small board. */
private const val WON_RING = 0.12f

/** How long a board takes to be [swungTo][Board.swungTo] another turn. */
private const val SWING_MILLIS = 1200

/** Where a pile lies on a board: all of it, what of that is its cell, how wide a [piece] of it is, how far those are turned, and where in it each lies. */
class Spread(val all: DpRect, val cell: DpRect, val piece: Dp, val turn: Float = 0f, val at: (Int) -> DpOffset) {
    /** Where on the board the piece at [index] lies, which is [aspect] times as tall as it is wide. */
    fun piece(index: Int, aspect: Float): DpRect = DpRect(DpOffset(all.left, all.top) + at(index), DpSize(piece, piece * aspect))
}

/**
 * What a board is made of: the color of its [edge], the width of its [frame], how tall its cells are, for their width, unless their pieces tell,
 * and what is on its [surface] for cells of a size. On some, a piece [hides] all of its cell, or they are no wider than [most].
 */
class Ground(val edge: Color, val frame: Dp = Frame, val aspect: Float? = null, val hides: Boolean = false, val most: Dp = Dp.Infinity, val surface: @Composable (DpSize) -> Modifier = { Modifier })

/** Those of these that lie on a board, by where they do, or only those to choose from in place of all else. */
internal val List<PileView>.cells: Map<PilePlace.Cell, PileView> get() =
    mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { it to pile } }.toMap().let { cells -> cells.filterKeys { it.shade == Shade.CHOICE }.ifEmpty { cells } }

/** The piles that lie in the cells of a board, which may be a [print] that is [turned] so many of its sides, with a part of it to look at [closely]. One that [isWhole] has no more to come, as in How to play. Its player may have [swung] it. */
class Board(cells: Map<PilePlace.Cell, PileView>, private val print: PrintedBoard? = null, val turned: Int = 0, val closely: PilePlace.Cell? = null, isWhole: Boolean = false, val swung: List<String> = emptyList()) {
    /** What is printed all over it, unless there are cards to choose from in its place. */
    val printed = print.takeIf { cells.keys.none { it.shade == Shade.CHOICE } }

    /** Its spaces that are lit and touched as they are printed. */
    val outlines = cells.filterKeys { it.shade == Shade.OUTLINED }.values.mapNotNull { pile -> printed?.outlines?.get(printed.seenAt(pile.id.name, swung))?.let { pile.id to it.turned(turned, printed.sides) } }.toMap()

    /** Those of them that are squares, which the last move went from or to. */
    val moved = cells.values.filter { it.id in outlines && it.kind.look.isInSquare && it.glow[0] == Glow.MOVED }.map { it.id }

    /** Whether something long lies across [space] and others, as an escalator does, and could hide it. What is in a space of its own only stands before the one behind. */
    fun isCovered(space: PilePlace.Cell): Boolean = cells.any { (cell, pile) ->
        val token = pile.pieces.lastOrNull() as? Token
        if (token == null || cell.shade == Shade.OUTLINED || cell.columns < space.columns * FAR_PAST) return@any false
        val (across, down) = cell.middle
        val (along, aside) = space.middle.let { (x, y) -> Vector(x - across, y - down) }.spun(-token.turn * PI / 180)

        abs(along) < cell.columns / 2.0 && abs(aside) < cell.columns * SLIM
    }

    /** Whether a hand keeps one height under it, so that it stays where it is. */
    val isSteady = print?.isSteady == true

    /** Whether it is laid a section at a time as it is explored, with no print for them to lie on, and so grows past any screen: it takes all the room there is, and its player moves about it and zooms in and out by hand. */
    val isMap = !isWhole && print == null && cells.values.any { it.kind == PieceKind.SECTION }

    /** What is part of the board, then what lies flat on it and then what is solid, of each the farthest first, for what stands nearer to be in front of it. What is turned lies over those, and like the panels of a show is as its game lists it. */
    val cells = if (print == PrintedBoard.STUDIO) cells else {
        val (turned, straight) = cells.toList().partition { (cell, _) -> cell.turn != 0 }

        (straight.sortedWith(compareBy({ (_, pile) -> !pile.kind.look.isBuiltIn }, { (_, pile) -> pile.pieces.any { it is Token && it.isSolid } }, { (cell, _) -> cell.row })) + turned).toMap()
    }

    private val columns = printed?.columns ?: cells.keys.maxOf { it.column + it.columns }
    private val rows = printed?.rows ?: cells.keys.maxOf { it.row + it.rows }
    private val hasColumns = cells.any { (cell, pile) -> pile.layout == PileLayout.COLUMN && cell.rows == 1 }
    private val isLined = cells.values.any { it.layout == PileLayout.ROW }
    private val isFanned = cells.any { (cell, pile) -> pile.isFannedToEnd(cell) }

    /** How it lies, unless it is seen from straight above or in front. */
    val slant = if (cells.keys.any { it.isSlanted }) Slant(columns, rows) else null

    private val marquee = if (cells.keys.any { it.shade == Shade.PRINTED }) Marquee(columns, rows) else null

    val pictured = cells.keys.firstNotNullOfOrNull { it.shade.pictured(columns) }

    /** Whether there is no board to see, only what is laid out in rows. */
    val isLaid = printed == null && cells.keys.all { (it.shade == Shade.BARE || it.shade == Shade.SPACE || it.shade == Shade.CHOICE && print == null) && it.dye == null }

    val isMeshed = cells.values.any { it.kind.look.isMeshed }

    /** Whether it is made of the pieces laid on it, and so grows as it is played. */
    private val isGrowing = isMap || print == null && (isMeshed || cells.keys.any { it.isTriangle })

    val ground = when {
        outlines.isNotEmpty() -> Ground(Color.Transparent, frame = 0.dp, aspect = 1f)
        printed?.isFramed == false -> Ground(Color.Transparent, frame = 0.dp, aspect = 1f) { Modifier.pictured(printed, cells.keys) }
        printed != null -> Ground(Ridge, aspect = 1f) { Modifier.pictured(printed, cells.keys) }
        slant != null -> Ground(Color.Transparent, frame = 0.dp, aspect = 1f)
        isLaid -> Ground(Color.Transparent, frame = 0.dp)
        marquee != null -> marquee.ground
        cells.keys.any { it.isTriangle } -> Ground(Color.Transparent, frame = 0.dp, aspect = sqrt(3f), most = HalfTriangle)
        pictured != null -> pictured
        cells.keys.any { it.dye != null } -> Ground(Black, aspect = 1f)
        cells.keys.any { it.shade.print != null } -> LetterGround
        else -> cells.keys.firstNotNullOfOrNull { it.shade.plastic }?.let { Ground(it, hides = true) } ?: Ground(if (cells.keys.any { it.isUpright }) Front.last() else Ridge) { Modifier.wood(if (hasColumns) Field else Walnut) }
    }
    private val aspect = ground.aspect ?: cells.values.maxOf { it.kind.look.cell }
    private val frame = ground.frame

    /** How many cells wide and long it looks. */
    private val extent = slant?.size ?: Size(columns.toFloat(), rows.toFloat())

    /** As it lies in a [room]: one with pits is long, and in one wider than high it is turned for its left side to be the nearest. */
    fun lyingIn(room: DpSize): Board =
        if (room.width <= room.height || cells.keys.none { it.shade == Shade.PIT }) this else Board(cells.mapKeys { (cell, _) -> cell.copy(column = cell.row, row = columns - cell.column - cell.columns, columns = cell.rows, rows = cell.columns) })

    /** As its player sees it after these [turns] of theirs, if it has [any][PrintedBoard.turns]: each pile lies, and is said to, where another did. */
    fun swungTo(turns: List<String>): Board {
        val spaces = cells.entries.associate { (cell, pile) -> pile.id.name to (cell to pile.label) }
        // One that a host sent without some of its spaces stays as it is
        if (print == null || print.turns.isEmpty() || !spaces.keys.containsAll(print.outlines.keys)) return this

        return Board(cells.values.associate { pile -> spaces.getValue(print.seenAt(pile.id.name, turns)).let { (cell, label) -> cell to pile.copy(label = label) } }, print, turned, closely, swung = turns)
    }

    /** Where the middle of each space is, by name, on a board that its player has [swung]. */
    private val middles = if (print == null || swung.isEmpty()) emptyMap() else cells.entries.associate { (cell, pile) -> print.seenAt(pile.id.name, swung) to Offset(cell.column + cell.columns / 2f, cell.row + cell.rows / 2f) }
    private val reach by lazy { middles.values.run { Rect(minOf { it.x }, minOf { it.y }, maxOf { it.x }, maxOf { it.y }) } }

    /** How many cells from where it is seen a [pile] still is with only the first [turns] made of those that it was [swung]: each swings it about its own middle, but no farther out than any space. */
    fun swing(pile: PileView, turns: Float): Offset {
        val made = turns.toInt()
        val turn = swung.getOrNull(made)
        if (print == null || turn == null) return Offset.Zero

        val start = print.seenAt(pile.id.name, swung.take(made))
        val (now, next, over) = List(3) { middles.getValue(print.seenAt(start, List(it) { turn })) }
        val middle = (now + over) / 2f
        val angle = (turns - made) * PI.toFloat() / 2
        val at = middle + (now - middle) * cos(angle) + (next - middle) * sin(angle)

        return Offset(at.x.coerceIn(reach.left, reach.right), at.y.coerceIn(reach.top, reach.bottom)) - middles.getValue(print.seenAt(pile.id.name, swung))
    }

    fun isFar(cell: PilePlace.Cell): Boolean = cell.row + cell.rows <= rows / 2

    /** The size of a cell in so much room: as wide as it can well be, and then as long. */
    fun cell(width: Dp, height: Dp): DpSize {
        val room = (height - frame * 2) / extent.height
        val widest = if (hasColumns) max(room / CLEAR, min(room / ColumnLength.start, TouchableColumn)) else room / aspect
        // More than nothing, though the cells of a printed board may be much less than a dp
        val across = minOf((width - frame * 2) / extent.width, widest, ground.most).coerceAtLeast(0.1.dp)

        return DpSize(across, if (hasColumns) room.coerceIn(across * ColumnLength.start, across * ColumnLength.endInclusive) else across * aspect)
    }

    /** How it is seen with only a [part] in sight. */
    internal fun look(part: PilePlace.Cell) = Look(columns / part.columns.toFloat(), Offset(part.column / columns.toFloat(), part.row / rows.toFloat()))

    /** How a map is seen with a [part] of it in the middle of what is in sight, as near as fits and [most] allow, where all of it [filled] so much of that, in its middle. */
    internal fun look(part: PilePlace.Cell, filled: Size, most: Float): Look {
        val (across, down) = filled.width / columns to filled.height / rows
        val scale = minOf(1 / (across * part.columns), 1 / (down * part.rows)).coerceIn(1f, most)
        val middle = Offset((1 - filled.width) / 2 + across * (part.column + part.columns / 2f), (1 - filled.height) / 2 + down * (part.row + part.rows / 2f))

        return Look(scale, middle - Offset(0.5f, 0.5f) / scale).within(filled)
    }

    /** How many times as large as all of it a map is at most, where all of it [filled] so much of what is in sight: its narrowest cell a quarter as wide as that. */
    internal fun closest(filled: Size): Float = maxOf(1f, columns / (4 * filled.width * cells.keys.minOf { it.columns }))

    /** The cell so many columns and rows from the far left corner. */
    private fun at(column: Int, row: Int): PilePlace.Cell? = cells.keys.firstOrNull { column - it.column in 0 until it.columns && row - it.row in 0 until it.rows }

    /** Where [pile] lies in [cell] when that is seen from straight above, where each is of this [size] and they are the [whole] board. */
    fun flat(cell: PilePlace.Cell, pile: PileView, size: DpSize, whole: DpSize): Spread {
        val corner = DpOffset(size.width * cell.column, size.height * cell.row)
        // Not as the box has them, which is only nearly so
        val across = if (pile.layout == PileLayout.ROW) whole.width else size.width * cell.columns
        val long = if (pile.layout == PileLayout.ROW || pile.isFannedToEnd(cell)) whole.height - corner.y else size.height * cell.rows
        val box = DpRect(corner, DpSize(across, long))
        if (pile.layout == PileLayout.FAN) return fanned(pile, size.width * minOf(cell.columns, cell.rows), box, isAcross = cell.columns > cell.rows)
        if (cell.dye != null) return inRows(pile, size, box, above = PRINT)
        if (cell.isBare) return inRows(pile, size, box, isLarge = cell.shade == Shade.SPACE || cell.shade == Shade.CHOICE && print == null)
        if (marquee != null) return marquee.spread(cell, pile, size, box)
        if (pictured != null) return pile.spreadOver(box, cell, if (pictured.hides) 0.98f else 0.9f)

        val piece = if (across == long || cell.isUpright) across * IN_SQUARE else across
        val inset = (across - piece) / 2
        val top = pile.pieces.lastIndex
        val each = across * pile.kind.look.aspect
        val step = if (top < 1) each else min(each, (long - each) / top)

        return Spread(box, box, piece, at = { DpOffset(inset, inset + if (isFar(cell)) step * it else long - each - step * it) })
    }

    /** Each piece on the one before, in a place so [wide], from the top of its [box] down or along it, and all of them closer together where there would be no room. */
    private fun fanned(pile: PileView, wide: Dp, box: DpRect, isAcross: Boolean): Spread {
        val aspect = pile.kind.look.aspect
        val piece = wide * pile.kind.look.inCell
        val inset = (wide - piece) / 2
        val room = if (isAcross) box.width - wide else box.height - wide * aspect
        val starts = pile.pieces.dropLast(1).runningFold(0f) { start, under -> start + if (under == null) BACK_SHOWS else FACE_SHOWS }
        val step = if (starts.last() == 0f) piece else min(piece, room / starts.last())

        return Spread(box, box, piece, at = { (step * starts[it]).let { start -> if (isAcross) DpOffset(inset + start, inset * aspect) else DpOffset(inset, inset * aspect + start) } })
    }

    /** Whether it hangs down to the foot of the table, and so has all the height there is. */
    private fun PileView.isFannedToEnd(cell: PilePlace.Cell) = layout == PileLayout.FAN && cell.row + cell.rows == rows && cell.rows > cell.columns

    /** Its pieces side by side in the middle of its [box], as close as the breadth of the [Token]s of their sheet lets them, in as many rows as leave them widest, or if they are only moved about a board and not [isLarge] two cells or what a printed one has for them, with so much of it left [above] them. */
    private fun inRows(pile: PileView, size: DpSize, box: DpRect, above: Float = 0f, isLarge: Boolean = false): Spread {
        val room = box.height * (1 - above)
        val aspect = pile.kind.look.aspect
        if (print != null && pile.isToBetOn) return Spread(box, box, size.width * columns / print.chipsAbreast, at = { DpOffset.Zero })
        if (pile.kind.look.rise > 0 && pile.layout == PileLayout.STACK) return stacked(pile, box)

        val isSpread = pile.layout == PileLayout.SPREAD || pile.layout == PileLayout.SUPPLY
        val places = if (isSpread) pile.places else emptyList()
        val count = (pile.pieces.size + pile.gaps.size).takeIf { isSpread && it > 0 } ?: 1
        val few = min(box.width / FEW, room / aspect)
        // Where one is to be chosen or read, all of each is seen
        val laps = pile.layout == PileLayout.SPREAD && pile.kind.isCard && (pile.place as? PilePlace.Cell)?.shade != Shade.CHOICE && count > FEW && few * count > box.width && few * aspect * 2 > room
        val breadth = if (laps) (box.width / few - 1) / (count - 1) else (pile.pieces.firstOrNull() as? Token)?.sheet?.breadth ?: 1f

        fun rows(across: Int) = (count + across - 1) / across
        fun widest(across: Int) = minOf(box.width / (1 + (across - 1) * breadth), room / (rows(across) * aspect), if (isLarge || pile.kind.isCard || pile.kind.look.run { isBuiltIn || rise > 0 }) Dp.Infinity else print?.run { size.width * columns / abreast } ?: (size.width * 2))

        val across = (count downTo 1).maxBy(::widest)
        val each = widest(across)
        val step = each * breadth
        val piece = each * pile.kind.look.inCell
        val left = (box.width - step * (across - 1) - piece) / 2
        val top = box.height - room + (room - each * aspect * rows(across) + (each - piece) * aspect) / 2

        return Spread(box, box, piece, at = { (places.getOrNull(it) ?: 0).let { index -> DpOffset(left + step * (index % across), top + each * aspect * (index / across)) } })
    }

    /** Tiles one on another, on their sides where they are larger so. */
    private fun stacked(pile: PileView, box: DpRect): Spread {
        val aspect = pile.kind.look.aspect
        val (upright, across) = listOf(box.width to box.height, box.height to box.width).map { (wide, tall) -> min(wide, tall / aspect) * pile.kind.look.inCell }
        val piece = max(upright, across)

        return Spread(box, box, piece, turn = if (across > upright) 90f else 0f, at = { DpOffset((box.width - piece) / 2, (box.height - piece * aspect) / 2 - piece * pile.kind.look.rise * it) })
    }

    /** As [flat], however it is seen. */
    fun spread(cell: PilePlace.Cell, pile: PileView, size: DpSize, whole: DpSize): Spread = slant?.spread(cell, pile, size.width) ?: flat(cell, pile, size, whole)

    /** Whether there is a heavy line between [cell] and the one so much before it. */
    fun isParted(cell: PilePlace.Cell, across: Int = 0, down: Int = 0): Boolean = at(cell.column - across, cell.row - down)?.let { it.part != cell.part } == true

    /** Whether there is a dot where the upper left corner of [cell] is. */
    fun isDotted(cell: PilePlace.Cell): Boolean = cell.shade == Shade.FELT && cell.column in listOf(DOTTED, columns - DOTTED) && cell.row in listOf(DOTTED, rows - DOTTED)

    /** How large it is with its frame in a [room], before anything on it is given more height than its cells have. One that grows has all of that from the start. */
    fun fitted(room: DpSize): DpSize = when {
        isGrowing -> room
        print != null -> height(room.width, room.height).let { DpSize((it - frame * 2) * print.columns / print.rows + frame * 2, it) }
        else -> size(cell(room.width, room.height), height = 0.dp) + DpSize(frame * 2, frame * 2)
    }

    /** Its size without its frame: cloth to throw dice on is up to twice as deep as a cell, if [height] allows, and a fan has all of that. */
    fun size(cell: DpSize, height: Dp): DpSize {
        val least = cell.height * extent.height
        val room = height - frame * 2

        return DpSize(cell.width * extent.width, if (isFanned) max(least, room) else if (isLined) room.coerceIn(least, least + cell.height) else least)
    }

    /** How wide it is with its frame, if it is as high as [room]. A printed board and what is laid out in its place take as much, for all to stay where it is. */
    fun width(room: Dp): Dp = if (print != null) room * maxOf(print.columns, print.rows) / print.rows else cell(Dp.Infinity, room).width * extent.width + frame * 2

    /** How much of [room] it takes with its frame. */
    fun height(width: Dp, room: Dp): Dp = if (isMap) room else frame * 2 + if (print != null) min((width - frame * 2) / print.columns, (room - frame * 2) / print.rows) * print.rows else size(cell(width, room), room).height
}

/** Where a [pile] of a board lies, and each of its [pieces]. */
private class Lying(val pile: PileView, val box: Rect, val pieces: List<Rect>)

/**
 * The [piles] of a board, the farthest first, each of which is hit as if it were at least so large, but for a touch on what is [solid]. One with an outline is hit by that. Only one
 * piece of each is dragged, but where they lie in a fan or are touched each by itself ([isApart]), any that can be played is. Those that [leave] the board are not dragged on it.
 */
private class BoardGround(private val piles: List<Lying>, private val touches: Map<PileId, Touch>, private val least: Size, private val solid: List<Rect>, private val outlines: Outlines, private val leave: (PileView) -> Boolean) : DragGround {
    private fun touchable(box: Rect): Rect {
        val reach = Offset(maxOf(least.width, box.width), maxOf(least.height, box.height)) / 2f

        return Rect(box.center - reach, box.center + reach)
    }

    private val isMeshed = piles.any { it.pile.kind.look.isMeshed }

    private val Lying.takesPick get() = touches.takesPick(pile.id)

    /**
     * What stands in front of something is out of the way of it, and of where what is picked can go. A space is there as it is printed, and all else on it only
     * by what stands there.
     */
    private fun under(at: Offset, isSought: (Touch?) -> Boolean): Lying? {
        fun Lying.far() = outlines.far(pile.id, at)
        fun Lying.isNear() = far()?.let { it < least.width / 2 } ?: (at in touchable(box))

        val sought = piles.filter { isSought(touches[it.pile.id]) }
        val hit = piles.filter { at in it.box && (it.far() == null || it.pile.pieces.isNotEmpty()) }.let { hit -> if (isMeshed) listOfNotNull(hit.minByOrNull { (it.box.center - at).getDistance() }) else hit }
        val space = piles.firstOrNull { it.far() == 0f }
        fun nearby() = if (isMeshed || solid.any { at in it }) null else sought.filter { it.isNear() }.minByOrNull { it.far() ?: (it.box.center - at).getDistance() }

        return space?.takeIf { it in sought } ?: hit.lastOrNull { it in sought && it.takesPick } ?: hit.lastOrNull { it in sought } ?: space ?: nearby() ?: hit.lastOrNull()
    }

    /** What a tap there touches, and what that does. */
    fun touchedAt(at: Offset): Pair<PileId, () -> Unit>? {
        val lying = under(at) { it != null } ?: return null
        val touch = when (val touch = touches[lying.pile.id]) {
            // Kept from the cell of a space beside it, which may reach over this one
            null -> return if (outlines.far(lying.pile.id, at) == 0f || isMeshed && touches.isNotEmpty()) lying.pile.id to {} else null
            is Touch.Whole -> touch.onTouch
            is Touch.Pieces -> touch.mover(lying.pile)?.takeIf { touch.offer.canTouch(lying.pile.id, it) }?.let { { touch.onTouch(it) } } ?: return null
        }

        return lying.pile.id to touch
    }

    override fun pieceAt(at: Offset): PiecePlace? = under(at) { it is Touch.Pieces }?.takeUnless { leave(it.pile) }?.let { PiecePlace(it.pile.id, it.touchedAt(at) ?: touches[it.pile.id].mover(it.pile) ?: return null) }

    private fun Lying.touchedAt(at: Offset): Int? {
        val offer = (touches[pile.id] as? Touch.Pieces)?.offer ?: return null

        return if (pile.layout == PileLayout.FAN || pile.isApart) pieces.indexOfLast { at in it }.takeIf { offer.canPlay(pile.id, it) } else null
    }

    override fun inOrder(pile: PileId, positions: Set<Int>): List<Int> = piles.first { it.pile.id == pile }.pile.carried(positions).sorted()

    /** A slip over a tower is no drag to what is behind it, and a model, longer than where it goes, is dropped by its first part, wherever it is held, or stays picked. */
    override fun pileAt(at: Offset, from: PiecePlace, by: Offset): PileId? {
        val lying = piles.first { it.pile.id == from.pile }
        val box = lying.box
        if (lying.pile.kind == PieceKind.MODEL) return cornered(box.translate(by)) ?: from.pile

        val to = under(at) { it is Touch.Whole }?.pile?.id
        val off = outlines.far(from.pile, at)
        // Spaces may be nearer to each other than a slip goes
        val slip = if (to != null && touches.takesPick(to) && outlines.far(to, at) == 0f) minOf(least.width, box.width) else least.width
        val isSlip = if (off == null) at in box && by.getDistance() < box.width / 2 else off == 0f || by.getDistance() < slip / 2

        return if (isSlip) from.pile else to
    }

    /** A space that can be gone to, though a pawn stands before it. */
    override fun slidOn(start: Offset, end: Offset): PileId? =
        piles.map { it.pile.id }.firstOrNull { space -> touches[space] is Touch.Whole && listOf(start, end).all { outlines.far(space, it) == 0f } }

    /** Where it can go whose corner [moved] is nearest, if that is within half of it. */
    private fun cornered(moved: Rect): PileId? = piles.filter { it.takesPick }
        .minByOrNull { (it.box.topLeft - moved.topLeft).getDistance() }
        ?.takeIf { abs(it.box.left - moved.left) < it.box.width / 2 && abs(it.box.top - moved.top) < it.box.height / 2 }?.pile?.id
}

/** What lies on a [board], and how it answers [touches]. A picture of it marks where a piece [goes] and what it [takes]. */
@Composable
fun BoardCells(board: Board, seats: List<SeatUi>, touches: Touches, timer: Timer?, modifier: Modifier = Modifier, goes: Set<PileId> = emptySet(), takes: Set<PileId> = emptySet()) {
    // In any language, for a piece to be dragged the way the finger goes
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, LocalBoardTurned provides board.turned) {
        // What its player would rather see, all of it or where they moved it by hand, until what there is to look at closely is another
        var looked by remember(board.closely) { mutableStateOf<Look?>(null) }
        val part = board.closely?.takeUnless { looked == Look.Whole }
        val drawn = LocalFlight.current.drawn

        BoxWithConstraints(modifier.drawnAs(purse(seat = null)), Alignment.Center) {
            val fits = board.cell(maxWidth, maxHeight)
            val place = board.size(fits, maxHeight)
            // A map has all the room there is, with all of it in the middle
            val sight = if (board.isMap) DpSize(maxWidth, maxHeight) else place
            val filled = Size(place.width / sight.width, place.height / sight.height)
            val most = if (board.isMap) board.closest(filled) else 1f
            val look = looked ?: part?.let { if (board.isMap) board.look(it, filled, most) else board.look(it) } ?: Look.Whole
            val isWhole = look == Look.Whole
            val zoom = rememberZoom(look)
            val near = animateFloatAsState(if (board.closely == null && isWhole) 0f else 1f, tween(ZOOM_MILLIS))
            // Drawn fading, without the board being laid out again meanwhile
            val isNear by remember { derivedStateOf { near.value > 0 } }

            SideEffect { drawn.look = look }

            val size = fits * look.scale
            val whole = board.size(size, maxHeight)
            fun shift(room: Dp, all: Dp, at: Float) = ((room - all) / 2 - room * at) * look.scale
            val corner = if (board.isMap) DpOffset(shift(sight.width, place.width, look.corner.x), shift(sight.height, place.height, look.corner.y)) else DpOffset(-size.width * (part?.column ?: 0), -size.height * (part?.row ?: 0))
            // What others bet meanwhile takes no chip out of its player's hand
            val drag = remember(board.cells.mapValues { (_, pile) -> pile.copy(theirs = emptyList()) }) { Drag() }
            val flight = LocalFlight.current

            // A scanned card has a ring of its own
            fun glow(cell: PilePlace.Cell, pile: PileView, since: Flight = flight) = pile.glow[0].takeUnless { cell.isUpright || cell.isTriangle || if (it == Glow.MOVED) pile.pieces.firstOrNull() is ScannedCard else !since.isSeen && !flight.isSeen }
            fun at(box: DpRect) = Modifier.absoluteOffset(box.left, box.top).size(box.size)
            fun pressing(pile: PileView) = (touches.piles[pile.id] as? Touch.Whole)?.onTouch

            val spreads = remember(board.cells, size, whole) { board.cells.map { (cell, pile) -> Triple(cell, pile, board.spread(cell, pile, size, whole)) } }
            // How many turns it has come to, as its pieces swing to where they are seen already, for the next to be put down meanwhile
            val turns = remember { Animatable(board.swung.size.toFloat()) }
            LaunchedEffect(board.swung) { turns.animateTo(board.swung.size.toFloat(), tween(SWING_MILLIS, easing = ::eased)) }
            fun swinging(pile: PileView) = if (pile.pieces.isEmpty()) Modifier else Modifier.absoluteOffset { board.swing(pile, turns.value).let { (x, y) -> IntOffset((size.width * x).roundToPx(), (size.height * y).roundToPx()) } }
            // The spaces of a printed board may be too small to hit
            val least = if (board.printed == null) DpSize.Zero else LocalViewConfiguration.current.minimumTouchTargetSize
            fun pieces(pile: PileView, spread: Spread) = pile.pieces.indices.map { spread.piece(it, pile.kind.look.aspect) }
            // A touch on a piece that has more than one cell of it is never for what is beside it, unless it is a die, which only lies there
            val solid = if (board.printed == null || board.outlines.isNotEmpty()) emptyList() else spreads.filter { (cell, pile) -> cell.columns * cell.rows > 1 && !pile.kind.isRolled }.flatMap { (_, pile, spread) -> pieces(pile, spread) }
            val outlines = with(LocalDensity.current) { remember(board.outlines, whole) { Outlines(board.outlines, whole.toSize()) } }
            val ground = with(LocalDensity.current) { BoardGround(spreads.map { (_, pile, spread) -> Lying(pile, spread.all.toRect(), pieces(pile, spread).map { it.toRect() }) }, touches.piles, least.toSize(), solid.map { it.toRect() }, outlines, touches::leave) }
            val framed = board.ground.run { Modifier.background(edge, RoundedCornerShape(Gap)).padding(frame).size(whole).then(surface(size)) }

            SideEffect { drawn.onBoard = drag }

            val byHand = if (board.isMap) Modifier.movedByHand(zoom, most, filled) { looked = it } else Modifier
            val seen = if (!board.isMap && part == null && !zoom.isOn) Modifier else Modifier.clip(RoundedCornerShape(Gap)).size(sight).then(byHand).then(zoom.layer).wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)
                .absoluteOffset(corner.x, corner.y)
            val tapped = if (board.outlines.isEmpty() && !board.isMeshed) Modifier else Modifier.tapped(ground::touchedAt)

            Box(seen.then(if (board.slant == null) framed else Modifier.size(whole)).then(tapped).dragging(drag, ground, touches.piles), AbsoluteAlignment.TopLeft) {
                val lit = board.cells.filterValues { it.isLit && it.id in board.outlines && (touches.piles[it.id] as? Touch.Whole)?.isRinged == true }
                val line = max(size.width * EDGE, 1.dp)

                if (board.printed != null && board.outlines.isNotEmpty()) {
                    LitPrint(board.printed, board.turned, outlines, lit.values.map { it.id }, board.moved, { drag.over }, line)
                }
                // The spaces of a printed board have nothing to paint, and are too small to do without a touch beside them
                if (board.printed == null) {
                    // Of a picture, which has the rest on it, only those that glow
                    val drawn = if (board.pictured == null) board.cells else board.cells.filter { (cell, pile) -> glow(cell, pile) != null }

                    // All of them first, since a ring around one pile goes over the cells beside it
                    Box(board.slant?.lay(size.width) ?: Modifier, AbsoluteAlignment.TopLeft) {
                        for ((cell, pile) in drawn) {
                            val dye = cell.dye
                            val flat = board.flat(cell, pile, size, whole)
                            val point = cell.shade.point.takeIf { pile.layout == PileLayout.COLUMN }
                            val marked = when {
                                pile.layout == PileLayout.ROW -> Modifier.lined()
                                dye == Dye.BLACK -> Modifier
                                dye != null -> Modifier.background(dye.print).border(Dp.Hairline, Color.White)
                                board.slant != null -> Modifier.printed(cell, board.isFar(cell)).glowing(glow(cell, pile).takeIf { cell.columns == 1 })
                                cell.shade == Shade.CHOICE -> if (pile.glow.isEmpty()) Modifier else Modifier.requiredSize(flat.piece, flat.piece * pile.kind.look.aspect).ringed(Ring * 2, LocalTableColors.current.playable, corner = Ring)
                                point != null -> Modifier.point(if (glow(cell, pile) == null) point else Moved, board.isFar(cell))
                                board.pictured != null -> Modifier.painted(cell.shade).glowing(glow(cell, pile))
                                board.isMeshed -> Modifier
                                else -> Modifier.painted(cell.shade).glowing(glow(cell, pile), moved = Moved.copy(alpha = 0.6f))
                            }

                            Box(at(flat.cell).then(marked), if (dye != null && pile.pieces.isNotEmpty()) Alignment.TopCenter else Alignment.Center) {
                                if (cell.shade == Shade.MARQUEE) MarqueeLabel(pile, flat.piece)
                                if (board.isLaid && pile.kind.isCard) Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(flat.at(0).x, flat.at(0).y).size(flat.piece, flat.piece * pile.kind.look.aspect).slot(pile, flat.piece))
                                if (dye != null) PrintedLine(pile.label.shown(), flat.cell.width * minOf(0.4f, 1.5f / pile.label.length), TextStyle(if (dye == Dye.BLACK) Color.White else Black, fontFamily = FontFamily.Serif))
                                if (cell.shade.print != null) SquareLabel(cell.shade, size.width)
                            }
                        }
                        for ((cell, pile) in drawn) {
                            val flat = at(board.flat(cell, pile, size, whole).cell)

                            Box(if (cell.shade.print != null) flat.toothed(cell.shade) else flat.ruled(board.isDotted(cell), left = board.isParted(cell, across = 1), top = board.isParted(cell, down = 1)))
                        }
                    }
                    // Where nothing takes it, a touch would go to a cell beside that has something to, so narrow are they.
                    Box(Modifier.matchParentSize().pointerInput(Unit) {})
                } else {
                    // Likewise, but only within these
                    CompositionLocalProvider(LocalViewConfiguration provides LocalViewConfiguration.current.exact()) {
                        solid.forEach { Box(at(it).pointerInput(Unit) {}) }
                    }
                }
                for ((cell, pile, spread) in spreads) {
                    key(pile.id) {
                        val owner = seats.firstOrNull { it.seat == pile.id.seat }
                        val isDragged = drag.pile == pile.id
                        val say = touches.inPlace[pile.id]

                        if (say != null) {
                            LitKey(say, pressing(pile), at(spread.all))
                        } else if (pile.pieces.singleOrNull() is SlideBoard) {
                            SlideBoardCell(pile, touches, timer, at(spread.all))
                        } else if (pile.layout == PileLayout.ROW) {
                            BoardRow(pile, owner, touches.piles[pile.id], min(size.height * THROWN, TableCard), at(spread.all))
                        } else if (pile.kind.look.isFilling) {
                            val isOut = (pile.pieces.singleOrNull() as? Prop)?.isOut == true
                            // A picture's cells glow themselves
                            val glowing = glow(cell, pile)?.takeIf { board.pictured == null }?.let { Modifier.ringed(Ring, it.color, Gap) } ?: Modifier

                            FilledCell(pile, owner, touches.piles[pile.id], timer, drag.takeIf { isDragged }, at(spread.all).zIndex(if (isDragged) 2f else if (isOut) 1f else 0f).then(glowing))
                        } else {
                            // Once seen, it stays so while something else is on its way
                            val why = glow(cell, pile, since = remember(pile.glow[0]) { flight })
                            val isRinged = why != null && (board.ground.hides || board.isMeshed) && pile.pieces.isNotEmpty()
                            // What is printed there is to be read, as is every card that lies there
                            val isFramed = board.printed != null && (pile.isToBetOn || pile.kind.isCard)
                            // Over the pieces beside it, which stand wider than their places
                            val isGoal = board.printed != null && !isFramed && touches.piles.takesPick(pile.id)
                            val height = if (isDragged) 2f else if (isRinged || isGoal || board.ground.hides && touches.piles[pile.id] is Touch.Whole) 1f else 0f
                            val color = why.color
                            val ring = if (isRinged) Modifier.ringed(if (why == Glow.MOVED) Ring else Ring * 2, color, size.width * pile.kind.look.corner, shape = pile.cut) else Modifier

                            // Around a piece that covers what is printed, or along several
                            val round = if (pile.layout == PileLayout.STACK) Around else CircleShape
                            // What tells that it can be touched goes over that of a move
                            val rim = if (why == Glow.WON) Modifier.border(min(Ring * 1.5f, spread.piece * WON_RING), color, round) else Modifier.ringed(Ring, Color.White, corner = 0.dp, shape = round)
                            val disc = when {
                                board.printed == null || why == null || pile.id in board.moved -> Modifier
                                isFramed -> Modifier.border(Ring * 2, color)
                                pile.kind.look.isInSquare -> Modifier.glowing(why, round)
                                else -> Modifier.glowing(why, round, moved = LocalTableColors.current.playable.copy(alpha = 0.8f)).then(rim)
                            }

                            // What is tried there has left its hand
                            val tried = touches.tried(pile.id)
                            val shown = if (tried == null) pile else pile.copy(pieces = pile.pieces + tried.piece)
                            val held = if (tried == null || drawn.isDragging(tried.from.pile)) Modifier else Modifier.drawnAs(tried.from)

                            BoardCell(shown, owner, touches.piles[pile.id], spread, drag, swinging(pile).then(at(spread.all)).then(held).zIndex(height).rotate(cell.turn.toFloat()).hopping(why.takeIf { !isFramed }, cell.column / cell.columns).then(ring).then(disc))
                            if (board.printed == null && !board.isMeshed && (touches.piles[pile.id] as? Touch.Pieces)?.offer?.isPicked(pile.id, pile.pieces.lastIndex) == true) {
                                for ((_, other, behind) in spreads) {
                                    val hidden = behind.cell.within(spread.all).takeIf { it.width > 1.dp && it.height > 1.dp }

                                    (touches.piles[other.id] as? Touch.Whole)?.let { if (hidden != null) Hidden(it, at(hidden)) }
                                }
                            }
                        }
                    }
                }
                LitOver(outlines, lit.filterKeys(board::isCovered).values.map { it.id }, line)
                CompositionLocalProvider(LocalViewConfiguration provides LocalViewConfiguration.current.exact()) {
                    for ((_, pile, spread) in spreads) touches.inPlace[pile.id]?.let { KeyTab(it, pressing(pile), at(spread.all)) }
                }
                for ((_, pile, spread) in spreads) key(pile.id) { KeptOn(pile.id, touches, at(spread.all)) }
                for ((_, pile, spread) in spreads) if (pile.id in goes || pile.id in takes) Box(at(spread.all).target(takes = pile.id in takes))
                // Over what is behind it
                for ((cell, pile, spread) in spreads.filter { (cell, _) -> cell.isUpright }) {
                    Box(at(spread.cell).holed(cell.rows, pile.glow, isOpen = touches.piles[pile.id] is Touch.Whole))
                }
            }
            // As that is seen, for it to be moved and cut off alike
            val tall = spreads.firstOrNull { (_, pile) -> pile.pieces.firstOrNull() is Contraption }
            tall?.let { (_, pile, spread) ->
                Box(Modifier.overhead().then(seen).size(whole), AbsoluteAlignment.TopLeft) { ContraptionFace(pile.pieces.first() as Contraption, at(spread.all).padding(1.dp), over = true) }
            }
            if (isNear) Box(Modifier.size(sight).graphicsLayer { alpha = near.value }, AbsoluteAlignment.BottomRight) { Nearness(isWhole, isMoved = looked != null && part != null) { looked = if (looked == null) Look.Whole else null } }
        }
    }
}

/** The way to all of a board and back, or back to where play is once a hand has [isMoved] it, which a finger finds from a little beside it too. */
@Composable
private fun Nearness(isWhole: Boolean, isMoved: Boolean, onTouch: () -> Unit) {
    val touched by rememberUpdatedState(onTouch)
    val (said, icon) = when {
        isMoved -> R.string.table_back_to_play to R.drawable.ic_recenter
        isWhole -> R.string.table_look_closely to R.drawable.ic_zoom_in
        else -> R.string.table_see_whole to R.drawable.ic_zoom_out
    }

    Box(Modifier.size(Beside).pointerInput(Unit) { detectTapGestures { touched() } }, AbsoluteAlignment.BottomRight) {
        Mark(stringResource(said), icon, onTouch, OverPicture)
    }
}

/** With nothing touched from beside it. */
private fun ViewConfiguration.exact() = object : ViewConfiguration by this {
    override val minimumTouchTargetSize = DpSize.Zero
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

internal fun DpRect.within(other: DpRect) = DpRect(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))

/** A pile in its cell, all of which can be touched for the only piece that moves. */
@Composable
private fun BoardCell(pile: PileView, owner: SeatUi?, touch: Touch?, spread: Spread, drag: Drag, modifier: Modifier) {
    val moves = touch.mover(pile)
    val flight = LocalFlight.current
    val touching = if (touch is Touch.Pieces && moves != null && touch.offer.canTouch(pile.id, moves)) modifier.clickable(interactionSource = null, indication = null) { touch.onTouch(moves) } else modifier

    val shown = if (pile.layout == PileLayout.STACK && (pile.kind.isCard || pile.counters.isNotEmpty())) flight.topOf(pile) else pile.pieces.indices.toList()

    PilePieces(pile, shown, owner, touch, spread.piece, touching, countedIn = spread.all.width.takeIf { pile.layout == PileLayout.HEAP }, turn = { spread.turn }, at = { index ->
        val at = spread.at(index)
        val piece = PiecePlace(pile.id, shown[index])
        val aloft = (at.y + spread.all.width) * flight.aloft(piece)

        Offset(at.x.toPx(), (at.y - aloft).toPx()) + if (drag.holds(piece)) drag.by else Offset.Zero
    })
}

/** What a ring that tells of this glow is drawn in. */
internal val Glow?.color: Color
    @Composable get() = when (this) {
        Glow.THREATENED -> Danger
        // Not as if it could be touched
        Glow.MOVED -> Color.White
        else -> LocalTableColors.current.playable
    }

/** A pile whose one piece takes up all of its cell but for a seam around it, and goes with the finger of a [drag] of it. */
@Composable
private fun FilledCell(pile: PileView, owner: SeatUi?, touch: Touch?, timer: Timer?, drag: Drag?, modifier: Modifier) {
    val isPicked = (touch as? Touch.Pieces)?.offer?.isPicked(pile.id, 0) == true
    val picking = if (touch is Touch.Pieces && touch.offer.canTouch(pile.id, 0)) Modifier.picking(touch, pile, 0, 0.dp) else Modifier
    val aimed = pile.turned[0].takeIf { pile.pieces.isEmpty() && 0 in pile.glow }
    val shown = when {
        aimed != null -> pile.copy(pieces = listOf(aimed))
        isPicked -> pile.copy(pieces = pile.pieces.map { it?.inHand })
        else -> pile
    }
    val dragged = if (drag == null) Modifier else Modifier.graphicsLayer { if (drag.holds(PiecePlace(pile.id, 0))) drag.by.let { translationX = it.x; translationY = it.y } }

    Box(modifier.then(dragged).padding(1.dp).pile(pile, owner, touch, 0.dp).then(picking)) {
        val solid = if (aimed != null) AIMED else if (0 in pile.faded) PASSED else 1f

        Filling(shown, timer, Modifier.alpha(solid).then(if (pile.kind.look is FillingLook) Modifier.asItArrives(PiecePlace(pile.id, 0)) else Modifier))
    }
}

/** The one piece of a pile, which fills the place of that, and may tumble there, or as ink be drawn there. */
@Composable
internal fun Filling(pile: PileView, timer: Timer?, modifier: Modifier = Modifier) {
    if (pile.kind == PieceKind.INK) {
        val flight = LocalFlight.current

        InkFace(pile.pieces.singleOrNull(), { flight.unInked(PiecePlace(pile.id, 0)) }, modifier.fillMaxSize())
    } else {
        val tumble = if (pile.pieces.isEmpty()) null else rememberTumble(pile, 0)

        FillingFace(pile.pieces.singleOrNull(), timer, { tumble?.left?.value ?: 0f }, modifier.fillMaxSize())
    }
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
private fun Modifier.glowing(glow: Glow?, shape: Shape = RectangleShape, moved: Color = LocalTableColors.current.playable.copy(alpha = 0.35f)): Modifier {
    val gold = LocalTableColors.current.playable

    return when (glow) {
        null -> this
        Glow.MOVED -> background(moved, shape)
        Glow.THREATENED -> background(Brush.radialGradient(listOf(Danger, Danger.copy(alpha = 0.2f))), shape)
        Glow.WON -> background(Brush.radialGradient(listOf(gold, gold.copy(alpha = 0.3f))), shape)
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
internal fun beating(hasWon: Boolean): State<Float> {
    val beat = remember { Animatable(0f) }
    LaunchedEffect(hasWon) {
        if (hasWon) {
            beat.snapTo(0f)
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
private fun Modifier.wood(tones: List<Color>): Modifier = drawWithCache {
    val random = Random(seed = 1)
    val grain = generateSequence(0f) { it + random.nextInt(2, 9).dp.toPx() }.takeWhile { it < size.width }.map { it to (random.nextFloat() - 0.6f) * 0.3f }.toList()

    onDrawBehind {
        drawRect(Brush.verticalGradient(tones))
        for ((x, tone) in grain) {
            drawLine(if (tone > 0) Color.White else Color.Black, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx(), alpha = abs(tone))
        }
    }
}.innerShadow(RectangleShape, Shadow(radius = 10.dp, color = Color.Black, alpha = 0.5f))

/** Set into the wood and lined with the table's own cloth. */
@Composable
private fun Modifier.lined(): Modifier {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Gap)

    return padding(Frame).felt(scheme.surface, scheme.surfaceVariant, shape).innerShadow(shape, Shadow(radius = 8.dp, color = Color.Black, alpha = 0.6f))
}

private fun Modifier.painted(shade: Shade): Modifier {
    val color = when (shade) {
        Shade.PLAIN -> return background(rounded(lerp(Ridge, Walnut.first(), 0.4f), Ridge))
        Shade.LIGHT -> LightSquare
        Shade.DARK -> DarkSquare
        Shade.FELT -> Felt
        Shade.HOLES -> return background(Behind)
        // Which are printed, or not there
        Shade.SHEET, Shade.PRINTED, Shade.MARQUEE, Shade.BARE, Shade.SPACE, Shade.ADDED, Shade.GRID, Shade.OUTLINED, Shade.CHOICE, Shade.FIELD, Shade.TRIANGLE_UP, Shade.TRIANGLE_DOWN, Shade.DOTTED -> return this
        Shade.BETWEEN_DOTS -> return clip(Diamond)
        Shade.DIMPLE -> return wrapContentWidth().aspectRatio(1f, matchHeightConstraintsFirst = true).border(Ring, Ridge, CircleShape).clip(CircleShape)
        Shade.PIT, Shade.PEGHOLE, Shade.CROSSING -> return clip(CircleShape)
        Shade.LETTERS, Shade.DOUBLE_LETTER, Shade.TRIPLE_LETTER, Shade.DOUBLE_WORD, Shade.TRIPLE_WORD, Shade.STAR -> return printedSquare(checkNotNull(shade.print))
        Shade.RED_TRAY, Shade.BLUE_TRAY -> return padding(Frame).background(Opening, RoundedCornerShape(Frame))
    }

    return background(Brush.linearGradient(listOf(lerp(color, Color.White, 0.06f), lerp(color, Color.Black, 0.08f))), alpha = if (shade == Shade.FELT) 1f else INLAID)
        .border(Dp.Hairline, Color.Black.copy(alpha = if (shade == Shade.FELT) 0.6f else 0.25f))
}

/** A point painted on the field, from the side of the board that its cell is at. */
private fun Modifier.point(color: Color, far: Boolean): Modifier = drawWithCache {
    val (base, tip) = if (far) 0f to size.height * POINT else size.height to size.height * (1 - POINT)
    val point = size.point(base, tip)

    onDrawBehind { drawPath(point, rounded(color, lerp(color, Color.Black, 0.25f))) }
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
