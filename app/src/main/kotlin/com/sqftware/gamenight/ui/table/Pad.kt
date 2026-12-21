package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Sketch
import com.sqftware.gamenight.table.WordCard
import com.sqftware.gamenight.ui.pieces.Ink
import com.sqftware.gamenight.ui.pieces.paint
import com.sqftware.gamenight.ui.pieces.plastic
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** How much of its width a sheet has under it, or for each pad there is beside it, for the sand timer and the rest. */
private const val UNDER = 0.3f
private const val BESIDE = 0.5f

/** How much more it has beside it for pens, which are to be large enough to touch. */
private const val PENS = 0.25f

/** How thick a line is, and the binding along the top of a pad, for the width of it. */
private const val LINE = 0.009f
private const val BINDING = 0.03f

private val Sheet = Color(0xFFFFFDF6)
private val Binding = Color(0xFF23395F)
private val Graphite = Color(0xFF3D3D42)
private val Glass = Color(0xFFDFEAEC)
private val CardStock = Color(0xFFFBF5E2)

private val PenSize = 48.dp

/** What is drawn at a table, by the numbers of the sketches, and how to do more of one. */
class Drawings(val all: State<Map<Int, Drawing>> = mutableStateOf(emptyMap()), val draw: (sketch: Int, more: List<Int>) -> Unit = { _, _ -> })

/** These [pads], of which the first is the one to look at. The sand timer, what its owner draws with and any other pad are under it, or beside it in a place that [isWide]. */
internal fun pads(pads: List<PileView>, isWide: Boolean): Whole {
    // Whether they are to be drawn with now or not, for the sheet to stay where it is
    val hasPens = pads.any { pad -> pad.pieces.any { it is Sketch && it.pens.isNotEmpty() } }
    val beside = BESIDE * pads.size + if (hasPens) PENS else 0f

    return Whole(if (isWide) 1 / (1 + beside) else 1 + UNDER, abreast = 0.7f) { pile, ui, _, modifier -> Pads(pile, ui, isWide, modifier) }
}

@Composable
private fun Pads(pile: PileView, ui: TableUi, isWide: Boolean, modifier: Modifier) {
    val others = ui.view.piles.filter { it.kind == PieceKind.PAD && it != pile }

    if (isWide) {
        Row(modifier, Arrangement.spacedBy(Gap * 2), Alignment.Bottom) {
            TopSheet(pile, ui, Modifier.fillMaxHeight().aspectRatio(1f))
            Column(Modifier.fillMaxHeight(), Arrangement.spacedBy(Gap), Alignment.CenterHorizontally) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                    SandTimer(ui.timer, Glass, Modifier.fillMaxHeight().aspectRatio(SAND_ASPECT))
                    Pens(ui, abreast = 2)
                }
                Row { PencilButtons(ui) }
            }
            for (other in others) TopSheet(other, ui, Modifier.weight(1f).aspectRatio(1f))
        }
    } else {
        Column(modifier, Arrangement.spacedBy(Gap)) {
            TopSheet(pile, ui, Modifier.fillMaxWidth().aspectRatio(1f))
            Row(Modifier.weight(1f), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                SandTimer(ui.timer, Glass, Modifier.fillMaxHeight().aspectRatio(SAND_ASPECT))
                Spacer(Modifier.width(Gap))
                PencilButtons(ui)
                Pens(ui, abreast = 4, Modifier.weight(1f, fill = false))
                if (others.isNotEmpty()) Spacer(Modifier.weight(1f))
                for (other in others) TopSheet(other, ui, Modifier.fillMaxHeight().aspectRatio(1f))
            }
        }
    }
}

@Composable
private fun PencilButtons(ui: TableUi) {
    val sketch = ui.view.draws ?: return

    OutlinedIconButton({ ui.drawings.draw(sketch, listOf(Drawing.UNDO)) }) { Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.pad_undo)) }
    OutlinedIconButton({ ui.drawings.draw(sketch, listOf(Drawing.CLEAR)) }) { Icon(painterResource(R.drawable.ic_clear), stringResource(R.string.pad_clear)) }
}

/** What there is to draw with besides a pencil, so many of them [abreast], with a ring around the one in hand. */
@Composable
private fun Pens(ui: TableUi, abreast: Int, modifier: Modifier = Modifier) {
    val sketch = ui.view.piles.flatMap { it.pieces }.filterIsInstance<Sketch>().firstOrNull { it.number == ui.view.draws } ?: return
    // A sheet changes with every touch, and what draws on it seldom
    val inHand by remember(ui.drawings, sketch) { derivedStateOf { ui.drawings.all.value[sketch.number]?.penInHand ?: 0 } }

    Column(modifier.selectableGroup()) {
        for (pens in sketch.pens.withIndex().chunked(abreast)) {
            Row(Modifier.weight(1f, fill = false)) {
                for ((place, dye) in pens) {
                    val isInHand = place == inHand
                    val ring = if (isInHand) Modifier.ringed(Ring * 2, LocalTableColors.current.playable, PenSize / 2) else Modifier

                    Box(
                        Modifier
                            .weight(1f, fill = false)
                            .size(PenSize)
                            .selectable(isInHand, role = Role.RadioButton) { ui.drawings.draw(sketch.number, listOf(Drawing.pen(place))) }
                            .semantics { contentDescription = dye.title },
                        Alignment.Center,
                    ) {
                        // Rimmed like the sheet, for the dark ones to stand out from the table too
                        Box(Modifier.aspectRatio(1f).fillMaxSize(0.75f).then(ring).background(dye.paint, CircleShape).border(Ring, Sheet, CircleShape))
                    }
                }
            }
        }
    }
}

/** The sheet that is drawn on, or the card that says what, which its player turns up to peek. */
@Composable
private fun TopSheet(pile: PileView, ui: TableUi, modifier: Modifier) {
    val tagged = modifier.testTag(pileTag(pile.id))

    when (val top = pile.pieces.firstOrNull()) {
        is WordCard -> WordCardFace(top, tagged)
        is Sketch -> Box(
            tagged
                .semantics { contentDescription = pile.label.shown() }
                .shadow(4.dp, RoundedCornerShape(3.dp))
                .background(Sheet)
                .clipToBounds()
                .drawBehind {
                    drawRect(top.color?.plastic ?: Binding, size = Size(size.width, size.width * BINDING))
                    ui.drawings.all.value[top.number]?.let { drawn(it, top.pens) }
                }
                .then(if (top.number == ui.view.draws) Modifier.penciling(top) { ui.drawings.draw(top.number, it) } else Modifier),
        )
        else -> WordCardBack(ui.peek?.toggle?.takeIf { pile.secret.isNotEmpty() }, tagged)
    }
}

private fun DrawScope.drawn(drawing: Drawing, pens: List<Dye>) {
    fun at(point: Int) = Offset(Drawing.across(point) * size.width, Drawing.down(point) * size.height)

    val lines = drawing.lines
    var path = Path()
    for ((index, line) in lines.withIndex()) {
        at(line.points.first()).let { path.moveTo(it.x, it.y) }
        // A dot too is a line, if one to where it is
        for (point in line.points) at(point).let { path.lineTo(it.x, it.y) }

        // All that one pen draws in a row goes at once
        if (lines.getOrNull(index + 1)?.pen != line.pen) {
            drawPath(path, pens.getOrNull(line.pen)?.paint ?: Graphite, style = Stroke(size.width * LINE, cap = StrokeCap.Round, join = StrokeJoin.Round))
            path = Path()
        }
    }
}

/** Has [onDone] told of all that one finger draws on [sketch]. */
private fun Modifier.penciling(sketch: Sketch, onDone: (List<Int>) -> Unit) = systemGestureExclusion().pointerInput(sketch) {
    fun point(at: Offset) = Drawing.point(at.x / size.width, at.y / size.height)

    awaitEachGesture {
        val down = awaitFirstDown()
        // First, since the last line may have been cut short
        onDone(listOf(Drawing.LIFT, point(down.position)))

        do {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break

            if (change.positionChanged()) onDone((change.historical.map { it.position } + change.position).map(::point).distinct())
            change.consume()
        } while (change.pressed)
    }
}

@Composable
private fun WordCardBack(onPeek: (() -> Unit)?, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.Center) {
    val shape = RoundedCornerShape(10.dp)
    val touched = if (onPeek == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onPeek)

    Box(Modifier.fillMaxSize(0.8f).shadow(6.dp, shape).background(CardStock).then(touched).padding(minOf(maxWidth, maxHeight) * 0.04f).background(Binding, shape), Alignment.Center) {
        if (onPeek != null) Text(stringResource(R.string.pad_peek), color = CardStock, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun WordCardFace(card: WordCard, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.Center) {
    val width = minOf(maxWidth, maxHeight) * 0.8f

    Column(Modifier.shadow(6.dp, RoundedCornerShape(10.dp)).background(CardStock).padding(width * 0.06f), Arrangement.spacedBy(width * 0.025f)) {
        card.lines.forEachIndexed { index, (mark, color, word) ->
            val isChosen = index == card.at
            val ring = if (isChosen) Modifier.border(3.dp, Ink, RoundedCornerShape(4.dp)) else Modifier.alpha(0.45f)

            Row(Modifier.fillMaxWidth(0.8f).then(ring).background(color.print, RoundedCornerShape(4.dp)).padding(width * 0.035f), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                Text(mark.shown(), Modifier.weight(0.16f), style = TextStyle(Ink, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(word.shown(), Modifier.weight(0.84f), style = TextStyle(Ink, fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Normal), maxLines = 1, autoSize = TextAutoSize.StepBased(8.sp, if (isChosen) 20.sp else 15.sp))
            }
        }
    }
}
