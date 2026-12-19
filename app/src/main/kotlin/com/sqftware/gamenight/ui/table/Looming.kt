package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.width
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.chat.ChatMark
import com.sqftware.gamenight.ui.chat.LocalChat
import com.sqftware.gamenight.ui.pieces.LocalOnItsBase
import com.sqftware.gamenight.ui.pieces.Surroundings
import com.sqftware.gamenight.ui.pieces.baseUnder
import com.sqftware.gamenight.ui.pieces.narrowestStanding
import com.sqftware.gamenight.ui.pieces.pixelOnItsBase
import com.sqftware.gamenight.ui.pieces.surroundings
import com.sqftware.gamenight.ui.theme.ToRail
import com.sqftware.gamenight.ui.theme.outToRail
import com.sqftware.gamenight.ui.theme.toRail

/** How wide what can be said beside that board is, and how far from that and from the edge. */
private val WordsWidth = 80.dp
private val WordsGap = 8.dp

/** What is left bare around a board beside a looming pile. */
private val Bare = Color(0xFF1B1C1E)

/** For a mark that lies over a picture. */
internal val OverPicture = Modifier.padding(4.dp).background(Color(0xB3101214), CircleShape)

/** A table of which nothing is seen but what looms over it, standing on the stone that its board is let into, or on a wide screen with the board beside it, out to the rail. */
@Composable
internal fun LoomingTable(ui: TableUi, onMove: (Seat, Move) -> Unit, rising: Rising, modifier: Modifier) {
    val touches = rememberTouches(ui, onMove)
    val past = toRail()

    // A touch is not for a table that is still in sight under it
    BoxWithConstraints(modifier.fillMaxSize().pointerInput(Unit) {}) {
        val isBeside = maxWidth > maxHeight
        val pixel = pixelOnItsBase(maxHeight)
        val base = baseUnder(maxWidth, pixel).height
        val beside = ToRail(0.dp, 0.dp, past.right, past.bottom)
        val foot = footBeside(maxWidth + past.left + past.right, maxHeight, beside, ui.view.board?.surroundings)

        Box(Modifier.outToRail(past)) {
            if (isBeside) {
                Row(Modifier.fillMaxSize(), Arrangement.Absolute.Left) {
                    Looming(ui, rising, Modifier.weight(1f).fillMaxHeight())
                    Foot(ui, touches, rising, beside, pixel = null, Modifier.width(foot).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalOnItsBase provides true) { Looming(ui, rising, Modifier.weight(1f).fillMaxWidth()) }
                    Foot(ui, touches, rising, past, pixel, Modifier.fillMaxWidth().height(base + past.bottom))
                }
            }
        }
    }
}

/** How wide a foot [past] the rail by so much is beside what looms in a place so [wide] and [tall]: half of it, or in a short place enough more for its board to fill the height of its [stone], as long as a tower keeps its window and frame in sight. */
private fun footBeside(wide: Dp, tall: Dp, past: ToRail, stone: Surroundings?): Dp {
    val board = stone?.hollowIn(DpRect(0.dp, 0.dp, wide, tall))?.width ?: return wide / 2
    val words = wide - past.room(wide, tall).width

    return max(wide / 2, min(board + words, wide - narrowestStanding(tall + past.bottom)))
}

/** Where a board may lie in a foot so [wide] and [tall] out to this rail, clear of the words beside it. */
private fun ToRail.room(wide: Dp, tall: Dp) = DpRect(left + WordsGap, 0.dp, wide - right - WordsWidth - WordsGap * 2, tall - bottom)

/** Dark where nothing covers it, as much as what looms has [come] from the base of the tower to stand there, and no wider than the [stone] of that base at first nor than itself at last. */
private fun Modifier.bared(stone: Rect?, come: () -> Float) = drawWithContent {
    val alpha = come()
    val seen = lerp(stone ?: size.toRect(), size.toRect(), alpha)

    drawRect(Bare, alpha = alpha)
    clipRect(seen.left, seen.top, seen.right, seen.bottom) { this@drawWithContent.drawContent() }
}

/** The ways into the chat and the [menu], where they are on any table, over whatever looms. */
@Composable
internal fun BoxScope.MarksOver(menu: @Composable (Modifier) -> Unit) {
    LocalChat.current?.let { ChatMark(it, Modifier.align(Alignment.TopStart).then(OverPicture)) }
    menu(Modifier.align(Alignment.TopEnd).then(OverPicture))
}

@Composable
private fun Looming(ui: TableUi, rising: Rising, modifier: Modifier) {
    val pile = checkNotNull(ui.view.looming)

    Box(modifier.clipToBounds().standing(rising).pile(pile, owner = null, touch = null, card = 0.dp)) { Filling(pile, ui.timer) }
}

/**
 * Its board, let into what that is let into, and what can be said beside it, where nothing moves as it comes and goes: under what looms, as part of that where a pixel of its
 * picture is so large, or else in the middle of what is left beside it. What is [past] the rest of the table has none of this. Only once what looms stands are its keys lit,
 * and what has happened is only told to a screen reader.
 */
@Composable
private fun Foot(ui: TableUi, touches: Touches, rising: Rising, past: ToRail, pixel: Dp?, modifier: Modifier) {
    val print = ui.view.board ?: return
    val told = ui.view.notice?.run { about(ui.seats.firstOrNull { it.seat == seat }?.name, LocalWording.current) }.orEmpty()
    val board = Board(ui.view.piles.mapNotNull { pile -> (pile.place as? PilePlace.Cell)?.let { it to pile } }.toMap(), print)
    val surroundings = print.surroundings

    BoxWithConstraints(modifier.semantics { contentDescription = told; liveRegion = LiveRegionMode.Polite }) {
        val room = past.room(maxWidth, maxHeight)
        val hollow = surroundings?.run { pixel?.let { hollowOf(baseUnder(maxWidth, it)) } ?: hollowIn(room) } ?: room
        // As wide as its hollow, which a printed board fills but for a sliver
        val size = board.size(board.cell(hollow.width, Dp.Infinity), hollow.height)
        val corner = DpOffset(hollow.left, hollow.top + (hollow.height - size.height) / 2)
        val stone = with(LocalDensity.current) { surroundings?.around(hollow.toRect()) }

        val bared = if (pixel == null) Modifier.bared(stone) { rising.settled } else Modifier

        Box(Modifier.fillMaxSize().underfoot(rising, stone).then(bared).then(surroundings?.run { Modifier.around(hollow) } ?: Modifier)) {
            if (rising.stands) {
                AmongTheCards {
                    BoardCells(board, ui.seats, touches, ui.timer, Modifier.absoluteOffset(corner.x, corner.y).size(size))
                    WordsBeside(ui, touches, Modifier.align(AbsoluteAlignment.CenterRight).absolutePadding(right = past.right + WordsGap, bottom = past.bottom).width(WordsWidth))
                }
            }
        }
    }
}
