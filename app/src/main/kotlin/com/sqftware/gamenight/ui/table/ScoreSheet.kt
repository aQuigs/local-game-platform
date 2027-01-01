package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How tall a line is at the most, and how short before the sheet lies in two halves side by side, if it is wide enough. */
private val TallLine = 36.dp
private val ShortLine = 24.dp

private val LabelWidth = 84.dp..150.dp
private val NarrowestColumn = 18.dp

/** How many columns are wide enough on a phone, and how wide they are where more of them scroll, as on the page. */
private const val MOST_COLUMNS = 8
private val ScrolledColumn = 38.dp

private const val LETTERS = 0.6f
private const val SMALLEST = 0.7f
private val LargestLetters = 16.dp

/** How dark what is only penciled in is, for what is inked. */
private const val PENCIL = 0.55f

fun lineTag(label: String) = "line:$label"

fun columnTag(seat: Seat) = "column:${seat.index}"

fun markTag(label: String, seat: Seat) = "mark:$label:${seat.index}"

/** Its lines for so many [seats], whole or in halves as there is [room]. Each has a line of names over it. */
private fun Sheet.halves(seats: Int, width: Dp, room: Dp): List<List<SheetLine>> {
    val isWide = width / 2 >= LabelWidth.start + NarrowestColumn * minOf(seats, MOST_COLUMNS) + Gap

    return if (isWide && lines.size > 1 && room / (lines.size + 1) < ShortLine) lines.chunked((lines.size + 1) / 2) else listOf(lines)
}

/** How much of the [room] there is it takes. */
fun Sheet.height(seats: Int, width: Dp, room: Dp): Dp = min(TallLine * (halves(seats, width, room).maxOf { it.size } + 1), room).coerceAtLeast(1.dp)

/**
 * What every one of [seats] has scored, in a column each. The seat here that has dice to score sees what each line would be
 * worth penciled in, and chooses one by touching it. With a [pencil], a touch marks any place that has nothing written there.
 * Where the seats are too many for a phone, their columns scroll beside the names of the lines, and go to the one [lookedAt].
 */
@Composable
fun ScoreSheet(sheet: Sheet, seats: List<SeatUi>, modifier: Modifier = Modifier, touches: Touches? = null, pencil: Pencil? = null, lookedAt: Seat? = null) {
    val colors = LocalTableColors.current
    val (scorer, offer) = touches?.offers?.entries?.firstOrNull { it.value.scores.isNotEmpty() }?.toPair() ?: (null to null)

    BoxWithConstraints(modifier) {
        val halves = sheet.halves(seats.size, maxWidth, maxHeight)
        val line = maxHeight / (halves.maxOf { it.size } + 1)
        val label = (maxWidth / halves.size * 0.3f).coerceIn(LabelWidth.start, LabelWidth.endInclusive)
        val letters = with(LocalDensity.current) { min(line * LETTERS, LargestLetters * fontScale).coerceAtLeast(1.dp).toSp() }
        val smaller = letters * SMALLEST
        val across = (maxWidth - Gap * (halves.size - 1)) / halves.size - label
        val isCrowded = seats.size > MOST_COLUMNS && across < ScrolledColumn * seats.size
        // In whole pixels, for the space of many of them to be as wide as they are
        val column = if (isCrowded) with(LocalDensity.current) { ScrolledColumn.roundToPx().toDp() } else across / seats.size
        val scroll = rememberScrollState()
        val columns = with(LocalDensity.current) { SeatPlaces(first = 0, column.roundToPx(), across.roundToPx()) }
        // Each cell tries several sizes of its letters, which takes long for hundreds of them
        val shown by remember(columns, isCrowded, seats.size) { derivedStateOf { if (isCrowded) columns.inView(scroll.value, seats.size) else seats.indices } }

        if (isCrowded) Following(scroll, lookedAt, columns) { seats.indexOfFirst { it.seat == lookedAt }.takeIf { it >= 0 }?.let(columns::scrollTo) }

        @Composable
        fun Words(words: String, modifier: Modifier, align: TextAlign, bold: Boolean, ink: Color = colors.cardInk) = SizedText(
            words,
            // Read out with the rest of its line
            modifier.padding(horizontal = 3.dp).clearAndSetSemantics {},
            style = TextStyle(color = ink, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = align),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(smaller, letters),
        )

        @Composable
        fun Cells(first: String, modifier: Modifier, bold: Boolean, cell: @Composable RowScope.(SeatUi, Modifier) -> Unit) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Words(first, Modifier.width(label).padding(start = 3.dp), TextAlign.Start, bold)
            // Without an effect at its ends, which would stretch only the line under the finger
            Row(if (isCrowded) Modifier.horizontalScroll(scroll, overscrollEffect = null) else Modifier, verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(column * shown.first))
                for (at in shown) key(at) { cell(seats[at], Modifier.width(column)) }
                Spacer(Modifier.width(column * (seats.lastIndex - shown.last)))
            }
        }

        @Composable
        fun Line(written: SheetLine, modifier: Modifier) {
            val score = offer?.scores?.get(written.label)
            val chosen = score != null && score == offer.score
            val shade = if (chosen) colors.playable else if (score != null) colors.playable.copy(alpha = 0.22f) else if (written.sum) colors.cardEdge.copy(alpha = 0.35f) else Color.Transparent
            val choice = if (score == null) Modifier else Modifier.selectable(chosen, role = Role.RadioButton) { touches?.onChoose(checkNotNull(scorer), score.takeUnless { chosen }) }

            fun mark(seat: SeatUi) = written.marks.getOrNull(seat.seat.index).orEmpty().withPlainSuits()
            val marked = seats.mapNotNull { seat ->
                if (score != null && seat.seat == scorer) stringResource(R.string.sheet_penciled, seat.name, score.points) else mark(seat).ifEmpty { null }?.let { "${seat.name} $it" }
            }
            val described = Modifier.testTag(lineTag(written.label)).semantics(mergeDescendants = true) { contentDescription = (listOf(written.label) + marked).joinToString() }

            Cells(written.label, modifier.background(shade).ruled(colors.cardEdge).then(described).then(choice), written.sum || chosen) { seat, across ->
                val penciled = score?.points?.takeIf { seat.seat == scorer }
                val words = penciled?.toString() ?: mark(seat)
                val ink = if (Suit.entries.any { it.isRed && it.symbol in words }) colors.cardRed else colors.cardInk
                val isInk = penciled == null || chosen

                if (pencil != null && mark(seat).isEmpty() && !written.sum) {
                    val place = "${written.label}, ${seat.name}"
                    val sign = pencil[written.label, seat.seat]

                    Box(across.fillMaxHeight().testTag(markTag(written.label, seat.seat)).clickable { pencil.touch(written.label, seat.seat) }.semantics { contentDescription = "$place $sign".trim() }, Alignment.Center) {
                        if (sign.isNotEmpty()) Words(sign, Modifier.fillMaxWidth(), TextAlign.Center, bold = true, ink.copy(alpha = PENCIL))
                    }
                } else {
                    Words(words, across, TextAlign.Center, bold = isInk, if (isInk) ink else ink.copy(alpha = PENCIL))
                }
            }
        }

        Row(Modifier.fillMaxSize().selectableGroup(), Arrangement.spacedBy(Gap)) {
            for (half in halves) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(Gap)).background(colors.cardFace)) {
                    Cells("", Modifier.weight(1f).fillMaxWidth().ruled(colors.cardInk), bold = false) { seat, across ->
                        Words(seat.name, across.testTag(columnTag(seat.seat)).background(if (seat.toAct) colors.playable else Color.Transparent).alpha(if (seat.away) PENCIL else 1f), TextAlign.Center, bold = seat.toAct)
                    }
                    half.forEach { Line(it, Modifier.weight(1f).fillMaxWidth()) }
                    // As tall as the other half
                    repeat(halves.first().size - half.size) { Row(Modifier.weight(1f)) {} }
                }
            }
        }
    }
}

/** Underlined. */
private fun Modifier.ruled(color: Color) = drawBehind { drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
