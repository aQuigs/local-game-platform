package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val tokens = TokenSheet.entries.map { sheet ->
    val file = when (sheet) {
        TokenSheet.FIRSTCHIP -> R.drawable.firstchip
        TokenSheet.PUPPETS -> R.drawable.puppets
        TokenSheet.STAGEPROPS -> R.drawable.stageprops
        TokenSheet.ROPETANGLES -> R.drawable.ropetangles
    }

    PictureSheet(file, sheet.columns, sheet.rows)
}

/** The picture of each board, but for those that repeat another. */
private val boards = PrintedBoard.entries.associateWith { board ->
    val file = when (board) {
        PrintedBoard.SHELVES -> R.raw.shelves
        PrintedBoard.SHELF_SETS -> R.raw.shelf_sets
        PrintedBoard.THEATER -> R.drawable.theater
        PrintedBoard.THEATER_RED -> R.drawable.theater_red
        PrintedBoard.THEATER_DARK -> R.drawable.theater_dark
        PrintedBoard.THEATER_DOOR -> R.drawable.theater_door
        PrintedBoard.CHESS_FOR_THREE -> R.raw.chess_for_three
        PrintedBoard.CHESS_FOR_FOUR -> R.raw.chess_for_four
    }

    PictureSheet(file)
}

internal object TokenLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val token = piece as? Token ?: return

        TokenFace(token, modifier.size(width).alpha(if (dimmed) 0.7f else 1f), speaks)
    }
}

/** A token stretched to whatever shape its place is. */
internal object ModelLook : PieceLook(aspect = 1f, corner = 0f, R.plurals.pieces_described) {
    override val pick get() = R.string.table_pick_piece
    override val isFilling get() = true
    override val isCounted get() = false

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Token)?.let { TokenFace(it, modifier.size(width), speaks) }
    }
}

/**
 * Swaying from its top, no two pictures alike, and swinging for a moment once another [picture] has taken the place of the one before, as when a string is cut.
 * On the page, that is `sway` in style.css and `jolt` in roll.js.
 */
@Composable
internal fun Modifier.hanging(picture: Int): Modifier {
    if (isStillWanted) return this

    // In steps too small to see, or a table that nobody touches would be drawn as often as its screen can
    val step by produceState(0L) { while (true) withInfiniteAnimationFrameMillis { value = it / SWAY_STEP } }
    val jolt = remember { Animatable(0f) }
    val first = remember { picture }

    LaunchedEffect(picture) {
        if (picture != first) {
            jolt.snapTo(1f)
            jolt.animateTo(0f, spring(dampingRatio = 0.16f, stiffness = 90f))
        }
    }

    return graphicsLayer {
        transformOrigin = TransformOrigin(0.5f, 0f)
        rotationZ = sin(PI * (step * SWAY_STEP + picture * 370) / SWAY_MILLIS).toFloat() * SWAY + jolt.value * JOLT
        translationY = abs(jolt.value) * size.height * 0.05f
    }
}

/** How long it sways from one side to the other, and each step of that. */
private const val SWAY_MILLIS = 1900
private const val SWAY_STEP = 33

/** How many degrees to either side. */
private const val SWAY = 1.6f
private const val JOLT = 11f

/** The picture of [token], over all of [modifier]'s box, turned as it says. */
@Composable
internal fun TokenFace(token: Token, modifier: Modifier, speaks: Boolean = true) {
    val sheet = token.sheet?.let { tokens[it.ordinal] } ?: return
    val said = token.name.shown().takeIf { speaks }
    val (picture, _, turn) = token

    Box(modifier.rotate(turn.toFloat()).clearAndSetSemantics { if (said != null) contentDescription = said }.pictured(sheet, picture % TokenSheet.ROOM))
}

@Composable
internal fun Modifier.pictured(board: PrintedBoard): Modifier {
    val print = board.repeats ?: board
    val sheet = boards.getValue(print)
    val picture = sheet.read(LocalResources.current)

    return drawBehind {
        val (across, down) = size.width / board.columns to size.height / board.rows
        val wider = (print.columns - board.columns) / 2f * across
        fun lay(lower: Int) = put(sheet, picture, Rect(-wider, lower * down, size.width + wider, (lower + print.rows) * down))

        if (board.without.isEmpty()) lay(board.lower)
        else {
            val seam = (board.lower + board.without.first) * down

            // A row more, for no gap to show between them
            clipRect(bottom = seam + down) { lay(board.lower) }
            clipRect(top = seam) { lay(board.lower - board.without.count()) }
        }
    }
}
