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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.theme.LocalTableColors

private val TallLane = 52.dp

/** Too low for two lines of text. */
private val LowLane = 24.dp
private val NameWidth = 72.dp..140.dp

/** How much of a lane's height a piece held by its seat is wide. */
private const val HELD = 0.5f

/** At least so many pieces of a chain are to show, unless it parts. */
private const val FEWEST = 3

/** How many ends of a chain that parts may be abreast, and how wide each is, in pieces, for its rails to show past it. */
internal val ENDS_ABREAST = 2..7
private const val END = 2.4f

/** How many of those a parting is across: a piece that lies across the chain, and what goes on from it, one under another. */
private const val PARTING = 2

/** Where a [chain] parts into [others], not all of which have a piece yet. */
data class Parting(val chain: PileView, val others: List<PileView>)

/**
 * The row across the table of the [seat] that owns a chain, if one does, and what that holds. The [chain] lies straight, but of one that parts into
 * others of the [chains] only how it ends is shown, for want of room. The page has the same in `parting.js`, a change to one is a change to both.
 */
class Lane(chains: List<PileView>, val seat: SeatUi?, val hand: Spot?) {
    val chain = chains.first { it.place !is PilePlace.Branch }
    private val goingOn = chains.groupBy { (it.place as? PilePlace.Branch)?.pile }
    val partings = chains.mapNotNull { from -> goingOn[from.id]?.takeIf { others -> others.any { it.pieces.isEmpty() } }?.let { Parting(from, it) } }
    val ends = chains.filter { it.id !in goingOn } - partings.flatMap { it.others }.toSet()

    /** How many rows the [partings] take, one under another. */
    private val parting = partings.sumOf { it.others.size }

    /** How many rows it takes with so many ends [abreast], beside the [partings] and then below them. */
    fun rows(abreast: Int): Int = maxOf(parting, (ends.size + parting * PARTING + abreast - 1) / abreast)

    /** The column and the row of each of the [ends]. */
    fun places(abreast: Int): List<Pair<Int, Int>> = List(rows(abreast) * abreast) { it % abreast to it / abreast }.filter { (column, row) -> column >= PARTING || row >= parting }.take(ends.size)
}

/** How [lanes] share the [width] and the [room] below it, with so many ends [abreast]. */
class LanesFit(val lanes: List<Lane>, width: Dp, room: Dp, val abreast: Int) {
    val name = (width / 4).coerceIn(NameWidth.start, NameWidth.endInclusive)
    val beside = width - name - Gap

    /** How tall a lane is that doesn't part. */
    val tall = min(TallLane, (room + Gap) / lanes.sumOf { it.rows(abreast) } - Gap).coerceAtLeast(1.dp)
    val held = tall * HELD
    val fan = held * (lanes.mapNotNull { it.hand }.maxOfOrNull { it.firstInCards } ?: 0f)
    val piece = min(tall, (beside - fan - Gap) / maxOf(FEWEST * (ALONG + BETWEEN), abreast * END)).coerceAtLeast(1.dp)
    val height = lanes.fold(Gap * (lanes.size - 1)) { all, lane -> all + heightOf(lane) }

    fun heightOf(lane: Lane): Dp = max(tall, endsHeight(lane))

    fun endsHeight(lane: Lane): Dp = (piece + Gap) * lane.rows(abreast) - Gap
}

/** With as many ends abreast as leave a piece widest. */
fun List<Lane>.fit(width: Dp, room: Dp): LanesFit = ENDS_ABREAST.map { LanesFit(this, width, room, it) }.maxBy { it.piece }

/** Each seat in a row with its chain, which says who is at the table and how each stands. */
@Composable
fun Lanes(fit: LanesFit, view: TableView, touches: Map<PileId, Touch>) {
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap)) {
        for (lane in fit.lanes) {
            Row(Modifier.height(fit.heightOf(lane)), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                val turnedUp = lane.hand?.takeUnless { it.fanned || it.pile.pieces.isEmpty() }

                LaneName(lane, view, if (fit.tall < LowLane) 1 else 2, Modifier.width(fit.name).fillMaxHeight())
                if (turnedUp != null) {
                    Rack(turnedUp, lane.seat, touch = null, fit.beside, fit.tall, color = null)
                } else {
                    Box(Modifier.width(fit.fan)) { lane.hand?.takeIf { it.fanned }?.let { Hand(it, lane.seat, touch = null, fit.held, fit.held * it.firstInCards) } }
                    // In any language, or the halves that touch would not be those that match
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        if (lane.ends.singleOrNull() != lane.chain) Ends(lane, fit, touches, Modifier.weight(1f).height(fit.endsHeight(lane))) else Track(lane.chain, lane.seat, touches[lane.chain.id], fit.piece, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** How a chain that parts ends. What lies on the chain lies on all of its branches. */
@Composable
private fun Ends(lane: Lane, fit: LanesFit, touches: Map<PileId, Touch>, modifier: Modifier) = Box(modifier) {
    val (across, down) = fit.piece * END to fit.piece + Gap

    @Composable
    fun End(pile: PileView, modifier: Modifier = Modifier) = Track(pile, lane.seat, touches[pile.id], fit.piece, modifier.width(across))

    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        for ((from, others) in lane.partings) {
            Row(horizontalArrangement = Arrangement.spacedBy(fit.piece * BETWEEN), verticalAlignment = Alignment.CenterVertically) {
                PilePieces(from.copy(chips = emptyList()), listOf(from.pieces.lastIndex), lane.seat, touch = null, fit.piece, Modifier.size(fit.piece, fit.piece * ALONG), countedIn = null, at = { Offset.Zero })
                Column(verticalArrangement = Arrangement.spacedBy(Gap)) { others.forEach { End(it) } }
            }
        }
    }
    lane.ends.zip(lane.places(fit.abreast)) { end, (column, row) -> End(end, Modifier.offset(across * column, down * row)) }
    Stake(lane.chain, lane.seat, fit.piece, Modifier.align(Alignment.BottomStart))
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
        SizedText(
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
private fun Track(chain: PileView, seat: SeatUi?, touch: Touch?, piece: Dp, modifier: Modifier) = BoxWithConstraints(modifier.height(piece)) {
    val step = piece * (ALONG + BETWEEN)
    val fitting = ((maxWidth + piece * BETWEEN) / step).toInt().coerceAtLeast(1)
    val rails = Modifier.fillMaxSize().rails(LocalTableColors.current.slot)

    PilePieces(chain, chain.pieces.indices.toList().takeLast(fitting), seat, touch, piece, rails, countedIn = null, turn = { -90f }, at = { index ->
        Offset((step * index + piece / 2).toPx(), (piece / -2).toPx())
    })
}

private fun Modifier.rails(color: Color) = drawBehind {
    for (y in listOf(0.25f, 0.75f)) drawLine(color, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx())
}
