package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val TallLane = 52.dp

/** Too low for two lines of text. */
private val LowLane = 24.dp
private val NameWidth = 72.dp..140.dp

/** How much of a lane's height a piece held by its seat is wide. */
private const val HELD = 0.5f

/** At least so many pieces of a chain are to show. */
private const val FEWEST = 3

/** A [chain] that lies straight, in a row of its own across the table, after the [seat] that owns it, if one does, and what that holds. */
data class Lane(val chain: PileView, val seat: SeatUi?, val hand: Spot?)

/** How much of the [room] there is so many lanes take. */
fun lanesHeight(count: Int, room: Dp): Dp = min((TallLane + Gap) * count - Gap, room).coerceAtLeast(1.dp)

/** Each seat in a row with its chain, which says who is at the table and how each stands. */
@Composable
fun Lanes(lanes: List<Lane>, view: TableView, touches: Map<PileId, Touch>, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val tall = ((maxHeight + Gap) / lanes.size - Gap).coerceAtLeast(1.dp)
    val name = (maxWidth / 4).coerceIn(NameWidth.start, NameWidth.endInclusive)
    val room = maxWidth - name - Gap
    val held = tall * HELD
    val fan = held * (lanes.mapNotNull { it.hand }.maxOfOrNull { it.firstInCards } ?: 0f)
    val piece = min(tall, (room - fan - Gap) / (FEWEST * (ALONG + BETWEEN))).coerceAtLeast(1.dp)

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(Gap)) {
        for (lane in lanes) {
            Row(Modifier.height(tall), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                val turnedUp = lane.hand?.takeUnless { it.fanned || it.pile.pieces.isEmpty() }

                LaneName(lane, view, if (tall < LowLane) 1 else 2, Modifier.width(name).fillMaxHeight())
                if (turnedUp != null) {
                    Rack(turnedUp, lane.seat, touch = null, room, tall, color = null)
                } else {
                    Box(Modifier.width(fan)) { lane.hand?.takeIf { it.fanned }?.let { Hand(it, lane.seat, touch = null, held, held * it.firstInCards) } }
                    Track(lane, touches[lane.chain.id], piece, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Whose lane it is and how that seat stands, as large as there is room for on so many [lines]. */
@Composable
private fun LaneName(lane: Lane, view: TableView, lines: Int, modifier: Modifier) {
    val colors = LocalTableColors.current
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val seat = lane.seat
    val name = seat?.name ?: lane.chain.label
    val facts = listOfNotNull(stringResource(R.string.table_away).takeIf { seat?.away == true }) + if (seat == null) emptyList() else view.factsOf(seat.seat)
    val said = (listOf(if (seat?.toAct == true) waitingWords(listOf(seat)) else name) + facts).joinToString()

    Box(modifier.semantics(mergeDescendants = true) { contentDescription = said }, Alignment.CenterStart) {
        Text(
            buildAnnotatedString {
                if (seat?.toAct == true) {
                    withStyle(SpanStyle(colors.cardInk, fontWeight = FontWeight.Bold, background = colors.playable)) { append("$UNBROKEN$name$UNBROKEN") }
                } else {
                    append(name)
                }
                if (facts.isNotEmpty()) {
                    withStyle(SpanStyle(soft)) { append("${if (lines == 1) " " else "\n"}${facts.joinToString("$UNBROKEN· ")}") }
                }
            },
            Modifier.alpha(if (seat?.away == true) 0.7f else 1f),
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(lineHeight = 1.15.em),
            autoSize = TextAutoSize.StepBased(8.sp, 14.sp, 0.5.sp),
        )
    }
}

/** As many of the last of a chain as there is room for, since what matters is where it ends, on rails that show where it goes on. */
@Composable
private fun Track(lane: Lane, touch: Touch?, piece: Dp, modifier: Modifier) = BoxWithConstraints(modifier.height(piece)) {
    val step = piece * (ALONG + BETWEEN)
    val fitting = ((maxWidth + piece * BETWEEN) / step).toInt().coerceAtLeast(1)
    val rails = Modifier.fillMaxSize().rails(LocalTableColors.current.slot)

    // In any language, or the halves that touch would not be those that match
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        PilePieces(lane.chain, lane.chain.pieces.indices.toList().takeLast(fitting), lane.seat, touch, piece, rails, countedIn = null, turn = { -90f }, at = { index ->
            Offset((step * index + piece / 2).toPx(), (piece / -2).toPx())
        })
    }
}

private fun Modifier.rails(color: Color) = drawBehind {
    for (y in listOf(0.25f, 0.75f)) drawLine(color, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx())
}
