package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Chart
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Measure
import com.sqftware.gamenight.table.ResultLine
import com.sqftware.gamenight.table.Results
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.OverAll
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Told apart by anyone, colorblind or not, on any felt that is darkened. The browser's page has the same, in `stats.js`. */
private val LineColors = listOf(Color(0xFFBC8A28), Color(0xFF4C8DE8), Color(0xFFE2604F), Color(0xFFA073E0))

/** In dp, for the players past those there is a color for. */
private val Dashes = listOf(null, floatArrayOf(7f, 4f), floatArrayOf(2f, 4f))

/** The part of the width for the numbers, where what they are is beside them. */
private const val BESIDE = 0.6f

private fun colorOf(line: Int) = LineColors[line % LineColors.size]

private fun DrawScope.strokeOf(line: Int) =
    Stroke(2.dp.toPx(), join = StrokeJoin.Round, pathEffect = Dashes[line / LineColors.size % Dashes.size]?.let { dashes -> PathEffect.dashPathEffect(dashes.map { it.dp.toPx() }.toFloatArray()) })

/** How a [game] that is over went, in numbers, over the whole screen. */
@Composable
fun GameStats(game: String, results: Results, players: List<Player>, onClose: () -> Unit) = OverAll(onClose) { close ->
    val wording = LocalWording.current

    Page(footer = { close() }) {
        Column {
            PageTitle(wording.of(game))
            Text((results.totals.map { wording.of("$it") } + lasting(results.seconds)).joinToString(" · "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        results.chart?.let { Plot(it, players) }
        if (results.lines.isNotEmpty()) Numbers(results.lines, players, results.chart)
    }
}

@Composable
private fun lasting(seconds: Long): String {
    val minutes = (seconds + 30) / 60

    return when {
        seconds < 60 -> stringResource(R.string.stats_seconds, seconds)
        minutes < 60 -> stringResource(R.string.stats_minutes, minutes)
        else -> stringResource(R.string.stats_hours, minutes / 60, minutes % 60)
    }
}

@Composable
private fun Plot(chart: Chart, players: List<Player>) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val label = LocalWording.current.of(chart.label)
    val deal = stringResource(R.string.stats_deal)
    val names = chart.courses.map { course -> players.filter { it.seat in course.side }.joinToString(" & ") { it.name } }
    val described = names.zip(chart.courses) { name, course -> "$name ${course.points.last()}" }.joinToString()

    Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(14.dp)).padding(12.dp), Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)

        // No name is over another, however large they are
        val height = with(LocalDensity.current) { maxOf(190.dp, 18.sp.toDp() * (names.size + 1)) }

        Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = "$label: $described" }) {
            val last = chart.courses.first().points.lastIndex
            val small = TextStyle(fontSize = 11.sp, color = colors.onSurfaceVariant)
            val bold = TextStyle(fontSize = 12.sp, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
            val gap = 8.dp.toPx()
            val all = chart.courses.flatMap { it.points }
            val low = minOf(0, all.min())
            val high = maxOf(low + 1, all.max())
            val marks = marksOf(low, high).map { it to measurer.measure(chart.measure.marked(it), small) }
            val ends = names.map { measurer.measure(it, bold, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = (size.width * 0.3f).toInt())) }

            val left = marks.maxOf { (_, words) -> words.size.width } + gap
            val right = size.width - ends.maxOf { it.size.width } - gap * 1.5f
            val top = ends.first().size.height / 2f
            val bottom = size.height - marks.first().second.size.height * 1.5f

            fun x(step: Int) = left + (right - left) * step / last
            fun y(points: Int) = bottom - (bottom - top) * (points - low) / (high - low)

            for ((points, words) in marks) {
                drawLine(colors.outline.copy(alpha = 0.3f), Offset(left, y(points)), Offset(right, y(points)), 1.dp.toPx())
                drawText(words, topLeft = Offset(left - gap - words.size.width, y(points) - words.size.height / 2f))
            }

            for (step in listOf(0, last / 2, last).distinct()) {
                val round = chart.roundAt(step)
                val said = when {
                    chart.isTimed -> Measure.SECONDS.written(round)
                    step == 0 -> deal
                    else -> "$round"
                }
                val words = measurer.measure(said, small)

                drawText(words, topLeft = Offset(x(step) - words.size.width / 2f, size.height - words.size.height))
            }

            chart.courses.forEachIndexed { line, course ->
                val path = Path().apply { course.points.forEachIndexed { step, points -> if (step == 0) moveTo(x(step), y(points)) else lineTo(x(step), y(points)) } }

                drawPath(path, colorOf(line), style = strokeOf(line))
                drawCircle(colorOf(line), 4.dp.toPx(), Offset(right, y(course.points.last())))
            }

            val lows = apart(chart.courses.map { y(it.points.last()) }, ends, bottom)
            for ((words, low) in ends.zip(lows)) drawText(words, topLeft = Offset(right + gap, low - words.size.height / 2f))
        }
    }
}

/** Round numbers to mark on the way from [low] to [high]. */
internal fun marksOf(low: Int, high: Int): List<Int> {
    val least = (high.toDouble() - low) / 4
    val ten = 10.0.pow(floor(log10(least)))
    val step = (listOf(1, 2, 5, 10).first { it * ten >= least } * ten).toInt().coerceAtLeast(1)

    return (ceil(low / step.toDouble()).toInt()..floor(high / step.toDouble()).toInt()).map { it * step }
}

/** [number] as a person would write it. */
internal fun Measure.written(number: Int): String = when (this) {
    Measure.COUNT -> "%,d".format(Locale.US, number)
    Measure.SECONDS -> "%d:%02d".format(Locale.US, number / 60, number % 60)
    Measure.MILLIS -> "%.2f s".format(Locale.US, number / 1_000f)
    Measure.DOLLARS -> number.dollars
}

/** As [written], but for so many thousands or millions, which take less room. */
internal fun Measure.marked(number: Int): String = when {
    number != 0 && number % 1_000_000 == 0 -> "${written(number / 1_000_000)}M"
    number != 0 && number % 1_000 == 0 && abs(number) >= 10_000 -> "${written(number / 1_000)}k"
    else -> written(number)
}

/** How far down each name goes to be beside its [line]'s end and over no other, and none of them past the [bottom]. */
private fun apart(line: List<Float>, names: List<TextLayoutResult>, bottom: Float): List<Float> {
    val high = names.first().size.height.toFloat()
    val order = line.indices.sortedBy { line[it] }
    val lows = line.toMutableList()

    order.zipWithNext { above, below -> lows[below] = maxOf(lows[below], lows[above] + high) }
    lows[order.last()] = minOf(lows[order.last()], bottom)
    order.reversed().zipWithNext { below, above -> lows[above] = minOf(lows[above], lows[below] - high) }

    return lows
}

private fun ResultLine.said(seat: Seat): String = numbers.getOrNull(seat.index)?.let(measure::written) ?: "–"

/** Each player's numbers in a column, as wide as the longest of them: past the edge, if need be, and never cut short. */
@Composable
private fun Numbers(lines: List<ResultLine>, players: List<Player>, chart: Chart?) = BoxWithConstraints {
    val wording = LocalWording.current
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val longest = lines.maxOf { line -> players.maxOf { measurer.measure(line.said(it.seat), MaterialTheme.typography.bodyMedium).size.width } }
    val least = with(LocalDensity.current) { longest.toDp() }.coerceAtLeast(32.dp) + Gap
    val isBeside = least * players.size <= maxWidth * BESIDE
    val column = maxOf(least, (if (isBeside) maxWidth * BESIDE else maxWidth) / players.size)

    @Composable
    fun Line(label: String, described: String, cell: @Composable (Player) -> Unit) = Column(Modifier.semantics(mergeDescendants = true) { contentDescription = described }) {
        if (!isBeside && label.isNotEmpty()) Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = soft)

        Row(Modifier.padding(vertical = if (isBeside) 8.dp else 4.dp), verticalAlignment = Alignment.Bottom) {
            if (isBeside) Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = soft)
            for (player in players) Column(Modifier.width(column).padding(start = Gap), horizontalAlignment = Alignment.End) { cell(player) }
        }
    }

    Column(Modifier.horizontalScroll(rememberScrollState()).width(maxOf(maxWidth, column * players.size))) {
        Line("", players.joinToString { it.name }) { player ->
            val course = chart?.courses?.indexOfFirst { player.seat in it.side } ?: -1

            if (course >= 0) Canvas(Modifier.padding(bottom = 4.dp).size(20.dp, 3.dp)) { drawLine(colorOf(course), Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 3.dp.toPx(), pathEffect = strokeOf(course).pathEffect) }
            Text(player.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        for (line in lines) {
            val label = wording.of(line.label)

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Line(label, "$label: ${players.joinToString { "${it.name} ${line.said(it.seat)}" }}") { Text(line.said(it.seat), style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false) }
        }
    }
}
