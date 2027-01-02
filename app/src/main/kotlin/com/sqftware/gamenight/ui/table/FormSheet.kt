package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Telling
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Draft
import com.sqftware.gamenight.table.Form
import com.sqftware.gamenight.table.FormLine
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.clock
import com.sqftware.gamenight.ui.SizedText
import com.sqftware.gamenight.ui.pieces.FormLook
import com.sqftware.gamenight.ui.pieces.FormLook.timerFace
import com.sqftware.gamenight.ui.pieces.left
import com.sqftware.gamenight.ui.pieces.seconds
import kotlin.time.Duration

/** How low a line may be to be touched, and to be read. With less room there are two columns of them. */
private val LeastLine = 36.dp
private val LeastRead = 30.dp
private val Heading = 40.dp..52.dp
private val Margin = 8.dp

fun lineTag(pile: PileId, line: Int) = "${pileTag(pile)}:line:$line"

/**
 * What the seats here have written on their forms, as this screen has it, of which their host is kept [Telling]. None of it is written once the [timer] is up
 * here, though the host may yet have to say so.
 */
internal class Drafts(
    private val all: MutableMap<PileId, Draft>,
    private val view: TableView,
    private val timer: Timer?,
    private val offers: Map<Seat, Offer>,
    private val telling: Telling,
    private val make: (Seat, Move) -> Unit,
) {
    val shown: Map<PileId, Draft> get() = all

    /** Sends what the host has yet to show of what [seat] wrote, if there is any. */
    fun send(seat: Seat): Boolean {
        val fill = offers[seat]?.fill ?: return false
        val unsent = of(fill.pile).unsent(formOn(fill.pile))
        for ((line, text) in unsent) make(seat, fill.copy(line = line, text = text))

        return unsent.isNotEmpty()
    }

    fun sendAll(): Boolean = offers.keys.count(::send) > 0

    fun moveTo(pile: PileId, line: Int) {
        all[pile] = of(pile).copy(at = line)
    }

    fun type(seat: Seat, key: Char) = write(seat) { typed(key, formOn(it.pile), it.most) }

    fun retype(seat: Seat, line: Int, text: String) = write(seat) { retyped(line, text, it.most) }

    private fun write(seat: Seat, write: Draft.(Move.Fill) -> Draft) {
        val left = timer?.run { -end.elapsedNow() } ?: Duration.INFINITE
        val fill = offers.getValue(seat).run { fill?.takeIf { left > Duration.ZERO && isLive(it) } } ?: return

        all[fill.pile] = of(fill.pile).write(fill)
        telling.tell(left)
    }

    private fun of(pile: PileId) = all[pile] ?: Draft()

    private fun formOn(pile: PileId) = view.pile(pile)?.pieces?.single() as Form
}

@Composable
internal fun rememberDrafts(ui: TableUi, offers: Map<Seat, Offer>, make: (Seat, Move) -> Unit): Drafts {
    val all = remember { mutableStateMapOf<PileId, Draft>() }
    val scope = rememberCoroutineScope()
    val latest = remember { mutableStateOf<Drafts?>(null) }
    val telling = remember { Telling(scope) { latest.value?.sendAll() == true } }
    val drafts = Drafts(all, ui.view, ui.timer, offers, telling, make)

    SideEffect {
        latest.value = drafts
        all.keys.retainAll { ui.view.pile(it) != null }
        telling.tell()
    }
    DisposableEffect(Unit) { onDispose { latest.value?.sendAll() } }

    return drafts
}

/** A [Form] under a heading with what its lines start with, the line that is written on, and the time that is left. */
internal val FormSheet = Whole(aspect = 1.4f, isAsWide = true) { pile, ui, touches, modifier ->
    val form = pile.pieces.singleOrNull() as? Form ?: return@Whole
    val writer = touches.offers.entries.firstOrNull { it.value.fill?.pile == pile.id }?.key
    val isWritten = writer != null
    val draft = touches.drafts[pile.id] ?: Draft()
    val sheet = RoundedCornerShape(6.dp)

    BoxWithConstraints(modifier.testTag(pileTag(pile.id)).shadow(3.dp, sheet).background(FormLook.Paper).border(1.dp, FormLook.Edge, sheet)) {
        val heading = (maxHeight * 0.13f).coerceIn(Heading)
        val columns = if ((maxHeight - heading) / form.lines.size >= if (isWritten) LeastLine else LeastRead) 1 else 2
        val rows = (form.lines.size + columns - 1) / columns

        Column {
            Head(form, form.lines.getOrNull(draft.at)?.takeIf { isWritten }, ui.timer, Modifier.fillMaxWidth().height(heading))
            Row(Modifier.fillMaxSize().padding(horizontal = 2.dp)) {
                for (column in 0 until columns) {
                    Column(Modifier.weight(1f)) {
                        for (line in column * rows until minOf((column + 1) * rows, form.lines.size)) {
                            val isAt = isWritten && line == draft.at
                            val text = draft.text(form, line)
                            val touched = if (isWritten) Modifier.selectable(isAt) { touches.onLine(pile.id, line) } else Modifier


                            Line(line, form.lines[line], text, isAt, Modifier.weight(1f).testTag(lineTag(pile.id, line)).then(touched)) { style, room ->
                                if (isAt && ui.typesOnDevice && writer != null) {
                                    // A field for each, or what a keyboard has yet to commit to one would go in the next
                                    DeviceField(pile.id to line, text, { touches.onRetype(writer, line, it) }, ImeAction.Next, { touches.onKey(writer, Draft.NEXT) }, style.copy(fontSize = 14.sp), room.fillMaxWidth())
                                } else {
                                    Print(if (isAt) "${text}_" else text, style, 18f, room)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Head(form: Form, active: FormLine?, timer: Timer?, modifier: Modifier) = BoxWithConstraints(modifier.background(FormLook.Head)) {
    val high = maxHeight

    Row(Modifier.fillMaxSize().padding(horizontal = Margin), Arrangement.spacedBy(Margin), Alignment.CenterVertically) {
        if (form.start.isNotEmpty()) FormLook.Start(form.start.shown(), high * 0.82f)
        Print(active?.asks ?: form.title, FormLook.Title, 18f, Modifier.weight(1f), lines = 2)
        timer?.let { TimeOn(it, high) }
    }
}

@Composable
private fun TimeOn(timer: Timer, high: Dp) {
    val left by timer.left()
    val seconds = timer.seconds(left)
    val read = stringResource(R.string.time_left, seconds / 60, seconds % 60)

    Row(Modifier.clearAndSetSemantics { contentDescription = read }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Box(Modifier.size(high * 0.7f).timerFace { left })
        Text(clock(seconds), style = FormLook.Title.copy(fontSize = 20.sp, fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false)
    }
}

/** What it asks for, numbered, over what is [written] on it, with its mark beside both. */
@Composable
private fun Line(number: Int, line: FormLine, text: String, isAt: Boolean, modifier: Modifier, written: @Composable (TextStyle, Modifier) -> Unit) {
    val ink = if (line.isCrossed) FormLook.Crossed else FormLook.Written
    val answer = FormLook.Answer.copy(ink, textDecoration = if (line.isCrossed) TextDecoration.LineThrough else null)

    Row(
        modifier
            .fillMaxWidth()
            .background(if (isAt) FormLook.Active else FormLook.Paper)
            .drawBehind { drawLine(FormLook.Rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .padding(horizontal = 5.dp, vertical = 2.dp)
            .semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(4.dp),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.SpaceBetween) {
            Print("${number + 1}. ${line.asks}", FormLook.Asks, 12.5f, Modifier.weight(0.45f))
            written(answer, Modifier.weight(0.55f))
        }
        if (line.mark.isNotEmpty()) Text(line.mark.shown(), style = FormLook.Answer.copy(if (line.isCrossed || line.mark == "0") FormLook.Asked else FormLook.Scored, 18.sp), textAlign = TextAlign.End, maxLines = 1)
    }
}

/** Words as large as fit, at most so [large]. */
@Composable
private fun Print(words: String, style: TextStyle, large: Float, modifier: Modifier, lines: Int = 1) = Box(modifier.fillMaxWidth(), Alignment.CenterStart) {
    if (words.isNotEmpty()) SizedText(words.run { shown(length) }, style = style, maxLines = lines, autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = large.sp))
}
