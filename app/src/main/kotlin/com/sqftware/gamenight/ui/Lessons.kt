package com.sqftware.gamenight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.pieces.LocalDeck
import com.sqftware.gamenight.ui.pieces.LocalInLesson
import com.sqftware.gamenight.ui.pieces.look
import com.sqftware.gamenight.ui.table.Board
import com.sqftware.gamenight.ui.table.BoardCells
import com.sqftware.gamenight.ui.table.Drawings
import com.sqftware.gamenight.ui.table.PilePieces
import com.sqftware.gamenight.ui.table.TableUi
import com.sqftware.gamenight.ui.table.Touches
import com.sqftware.gamenight.ui.table.Wholes
import com.sqftware.gamenight.ui.table.cells
import com.sqftware.gamenight.ui.table.isWhole
import com.sqftware.gamenight.ui.table.slot
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.ceil

private val Allowed = Color(0xFF6FCF7C)
private val NotAllowed = Color(0xFFFF7A6B)

/** Where a piece can go, and around what it can take there. */
private val Free = Color(0xFF2E9E5B)

private val Mat = Color(0x40000000)
private val Between = 12.dp
private val Gap = 8.dp
private val ArrowWidth = 24.dp

/** The widest a piece is drawn, and a square of a board. */
private val PieceWidth = 46.dp
private val SquareWidth = 40.dp
private val Widest = 320.dp
private val Tallest = 400.dp

/** How much of each piece shows in a fan but for the last, and how far apart they lie in a row, in their widths. */
private const val FANNED = 0.5f
private const val APART = 1.07f

/** The most letters of a caption that go under a scene. A longer one has its scene to the left of it, in this much of the width. */
private const val LONGEST_UNDER = 14
private const val BESIDE = 0.55f

/** How wide a piece is at least, or fewer scenes stand abreast. */
private val Least = 13.dp

private const val MOST_ABREAST = 4
private const val MOST_BOARDS_ABREAST = 3
private const val MOST_WIDE_ABREAST = 2

/** How many pieces wide a toy or a printed board is, however much of that is in sight. */
private const val WIDE = 4f

private val untouched = Touches(emptyMap(), emptyMap(), { _, _ -> }, { _, _ -> }, { _, _ -> })

/** A part of How to play, under its title. What shows it is on a mat, with what is said of that, and any tables there are of these [players]. */
@Composable
internal fun LessonOf(lesson: Lesson, players: List<String> = emptyList()) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val wording = LocalWording.current
    val says = @Composable { Text(wording.of(lesson.says), style = MaterialTheme.typography.bodyLarge) }

    if (lesson.title.isNotEmpty()) Text(wording.of(lesson.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

    val shows = lesson.shows
    if (shows == null) {
        says()
    } else {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Mat).padding(Between), Arrangement.spacedBy(Between)) {
            CompositionLocalProvider(LocalWording provides wording.copy(names = players)) {
                Illustrated(shows, Modifier.clearAndSetSemantics { contentDescription = wording.of(shows.described) })
            }
            says()
        }
    }
}

@Composable
private fun Illustrated(shown: Illustration, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val scenes = shown.scenes

    if (scenes.any { it.caption.length > LONGEST_UNDER }) {
        val width = maxWidth * BESIDE
        val each = scenes.each(width)

        Column(verticalArrangement = Arrangement.spacedBy(Between)) {
            for (scene in scenes) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Between)) {
                    Box(Modifier.width(width)) { Drawn(scene, each) }
                    Caption(scene, TextAlign.Start)
                }
            }
        }
    } else {
        val most = if (scenes.any { it.table.isWide }) MOST_WIDE_ABREAST else if (scenes.any { it.table.cells.isNotEmpty() }) MOST_BOARDS_ABREAST else MOST_ABREAST
        val between = if (shown.inOrder) ArrowWidth else Between
        val word = widestWord(scenes)
        // Less than its share, or the last of them could be rounded off the row
        val (abreast, width) = (most downTo 1).map { scenes.size.split(scenes.size.split(it)) }.map { it to (maxWidth - between * (it - 1)) / it - 1.dp }.first { (many, wide) -> many == 1 || wide >= word && scenes.each(wide) * scenes.minOf { it.table.smallest } >= Least }
        val each = scenes.each(width)

        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(between, Alignment.CenterHorizontally), Arrangement.spacedBy(Between), maxItemsInEachRow = abreast) {
            scenes.forEachIndexed { index, scene ->
                Column(Modifier.width(width), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth(), Alignment.Center) {
                        if (shown.inOrder && index % abreast > 0) Arrow(Modifier.align(Alignment.CenterStart).offset(x = -ArrowWidth))
                        Drawn(scene, each)
                    }
                    Caption(scene, TextAlign.Center)
                }
            }
        }
    }
}

/** How many groups of at most so [many] this comes to. */
private fun Int.split(many: Int) = (this + many - 1) / many

/** How wide the widest word under these is, which would be broken over two lines in less. */
@Composable
private fun widestWord(scenes: List<Scene>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleSmall
    val wording = LocalWording.current

    return with(LocalDensity.current) { scenes.maxOfOrNull { measurer.measure(it.captionIn(wording), style).multiParagraph.minIntrinsicWidth }?.let { ceil(it).toDp() } ?: 0.dp }
}

private fun Scene.captionIn(wording: Wording) = isAllowed?.let { if (it) "✓\u00A0" else "✗\u00A0" }.orEmpty() + wording.of(caption)

@Composable
private fun Caption(scene: Scene, align: TextAlign) {
    if (scene.caption.isEmpty() && scene.isAllowed == null) return

    val color = scene.isAllowed?.let { if (it) Allowed else NotAllowed } ?: Color.Unspecified

    Text(scene.captionIn(LocalWording.current), color = color, textAlign = align, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun Arrow(modifier: Modifier = Modifier) =
    Text("→", modifier.width(ArrowWidth), color = LocalTableColors.current.playable, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)

/** What a [scene] shows, and after an arrow what comes of it, each piece as wide as [each] allows. */
@Composable
private fun Drawn(scene: Scene, each: Dp) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
    Laid(scene.table, each, scene.goes, scene.takes, scene.drawings)
    scene.next?.let {
        Arrow()
        Laid(it, each)
    }
}

/** How wide every piece in these can be, for each scene to fit in [width], or next to nothing where another device sends more than that. */
private fun List<Scene>.each(width: Dp): Dp = minOf { (table, _, next) ->
    val shown = listOfNotNull(table, next)

    (width - shown.fold((ArrowWidth + Gap * 2) * (shown.size - 1)) { all, one -> all + Gap * (one.loose.size + one.cells.size.coerceAtMost(1) + one.toys.size.coerceAtMost(1) - 1) }) / shown.map { it.across }.sum()
}.coerceAtLeast(1.dp)

private val TableView.cells: Map<PilePlace.Cell, PileView> get() = piles.cells

private val TableView.toys: List<PileView> get() = piles.filter { it.isWhole }

/** What lies beside its board or its toy, if it has one. */
private val TableView.loose: List<PileView> get() = piles.filter { it.place !is PilePlace.Cell && it.layout != PileLayout.ASIDE && !it.isWhole }

/** Whether it has a toy, or a board that is a picture more than so many squares. */
private val TableView.isWide: Boolean get() = board != null || closely != null || toys.isNotEmpty()

private val TableView.columns: Int get() = board?.columns ?: cells.keys.maxOfOrNull { it.column + it.columns } ?: 0
private val TableView.rows: Int get() = board?.rows ?: cells.keys.maxOf { it.row + it.rows }

/** How many pieces wide it is, a square of its board as wide as one. */
private val TableView.across: Float get() = (if (isWide) WIDE else columns.toFloat()) + loose.map { it.across }.sum()

/** How wide its smallest piece is likewise: more than one only on a board of squares finer than its pieces, as Catan's. */
private val TableView.smallest: Int get() = if (isWide || loose.isNotEmpty()) 1 else cells.keys.minOfOrNull { it.columns } ?: 1

private val PileView.across: Float get() = 1 + (pieces.size - 1).coerceAtLeast(0) * step

private val PileView.step: Float get() = when (layout) {
    PileLayout.FAN -> FANNED
    PileLayout.STACK -> 0f
    else -> APART
}

/** The board or the toy of a [table], with a mark where a piece [goes] and on what it [takes], and its other piles beside it, each piece as wide as [each] allows. */
@Composable
private fun Laid(table: TableView, each: Dp, goes: Set<PileId> = emptySet(), takes: Set<PileId> = emptySet(), drawings: Map<Int, Drawing> = emptyMap()) = CompositionLocalProvider(LocalDeck provides table.deck, LocalInLesson provides true) {
    val width = if (table.isWide) minOf(each * WIDE, Widest) else minOf(each, SquareWidth) * table.columns

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Gap)) {
        if (table.toys.isNotEmpty()) {
            Box {
                Wholes(table.toys, width, Tallest, here = null, isPictured = true).Draw(TableUi(table, seats = emptyList(), moves = emptyMap(), drawings = remember(drawings) { Drawings(mutableStateOf(drawings)) }, isExample = true), untouched)
                // Or a finger that starts on it would play with it rather than scroll the page
                Box(Modifier.matchParentSize().pointerInput(Unit) {})
            }
        }
        if (table.cells.isNotEmpty()) {
            val board = remember(table) { Board(table.cells, table.board, table.turned, isWhole = true) }
            val part = table.closely

            if (part == null) {
                BoardCells(board, seats = emptyList(), untouched, timer = null, Modifier.size(width, board.height(width, Tallest)), goes, takes)
            } else {
                val cell = width / part.columns

                Box(Modifier.size(width, cell * part.rows).clipToBounds().wrapContentSize(Alignment.TopStart, unbounded = true).offset(-cell * part.column, -cell * part.row)) {
                    BoardCells(board, seats = emptyList(), untouched, timer = null, Modifier.size(cell * table.columns, cell * table.rows), goes, takes)
                }
            }
        }
        for (pile in table.loose) {
            val piece = minOf(each, PieceWidth)

            PilePieces(pile, pile.pieces.indices.toList(), owner = null, touch = null, piece, Modifier.size(piece * pile.across, piece * pile.kind.look.aspect).slot(pile, piece), countedIn = null, at = { Offset((piece * (pile.step * it)).toPx(), 0f) })
        }
    }
}

/** A mark on a square of a board: a dot where a piece can go, or a ring around what it [takes] there. */
internal fun Modifier.target(takes: Boolean): Modifier = drawWithContent {
    drawContent()

    val across = size.minDimension
    if (takes) {
        drawCircle(NotAllowed, across * 0.42f, style = Stroke(across * 0.09f))
    } else {
        drawCircle(Color.White, across * 0.2f)
        drawCircle(Free, across * 0.16f)
    }
}
