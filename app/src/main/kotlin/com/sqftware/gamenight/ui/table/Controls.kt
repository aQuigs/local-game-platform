package com.sqftware.gamenight.ui.table

import android.icu.text.ListFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** A seat's name, marked while the table waits on it. */
@Composable
fun SeatName(seat: SeatUi) {
    Row(Modifier.alpha(if (seat.away) 0.7f else 1f), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
        if (seat.toAct) {
            val waiting = waitingWords(listOf(seat))

            Box(Modifier.size(8.dp).clip(CircleShape).background(LocalTableColors.current.playable).semantics { contentDescription = waiting })
        }

        Text(
            seat.name,
            style = MaterialTheme.typography.seatName,
            fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A seat played elsewhere, by name, which is kept [clear] of the table's corner, over what the table keeps of it in so many [lines]. */
@Composable
fun FarSeat(seat: SeatUi, view: TableView, lines: Int, clear: Modifier, modifier: Modifier) {
    val away = stringResource(R.string.table_away).takeIf { seat.away }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(clear) { SeatName(seat) }
        SmallPrint(listOfNotNull(away) + view.factsOf(seat.seat), lines = lines)
    }
}

/** So many [lines] of it, kept even with nothing to say, so that nothing shifts as that changes. Each of the [facts] has its own where they allow. It shrinks before it is cut short. */
@Composable
fun SmallPrint(facts: List<String>, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center, lines: Int = 1) {
    val style = MaterialTheme.typography.smallPrint

    Text(
        facts.joinToString(if (facts.size <= lines) "\n" else "$UNBROKEN· "),
        modifier,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
        minLines = lines,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        autoSize = WholeFacts(style.fontSize),
    )
}

/** As large as [largest] while every line ends between facts. Compose's own sizing would sooner break one in two than shrink it. */
private data class WholeFacts(private val largest: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit =
        generateSequence(largest.value) { it - 0.5f }.first { it <= SMALLEST || performLayout(constraints, text, it.sp).isWhole }.sp

    private val TextLayoutResult.isWhole: Boolean get() {
        val last = lineCount - 1

        return !isLineEllipsized(last) && (0 until last).all { layoutInput.text[getLineEnd(it) - 1] in " \n" }
    }

    private companion object {
        const val SMALLEST = 8f
    }
}

/** More words than this, or any where it is narrower than that, have a band of their own. */
private const val FEW_WORDS = 3
private val Narrow = 240.dp

/** A seat played here, by name after its [mark], with what it is told and what it can do through [onMove]. */
@Composable
fun ControlRow(seat: SeatUi, ui: TableUi, offer: Offer, onMove: (CardMove) -> Unit, modifier: Modifier = Modifier, mark: @Composable () -> Unit = {}) {
    // On a phone everyone plays around, a seat that only turns cards has its deck as near as any button
    val controlled = ui.seats.count { it.here } == 1 || !offer.onlyTurns

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val narrow = maxWidth < Narrow
        val banded = narrow || offer.says.size > FEW_WORDS

        Column {
            if (ui.view.facts.isNotEmpty()) {
                AmongTheCards { SmallPrint(ui.view.factsOf(seat.seat), Modifier.fillMaxWidth(), TextAlign.Start, lines = if (narrow) 2 else 1) }
            }

            // Over the row, whose foot stays where it is: a finger may be holding the button there that brings these up
            if (banded) {
                Words(offer, onMove)
            }

            Row(Modifier.heightIn(min = 56.dp), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
                ui.peek?.let { PeekButton(it, Modifier.align(Alignment.Bottom)) }
                AmongTheCards {
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
                            mark()
                            SeatName(seat)
                        }
                        if (controlled) {
                            Hint(hint(seat, ui, offer))
                        }
                    }
                }
                if (controlled) {
                    Buttons(seat, ui, offer, if (banded) emptyList() else offer.says, onMove, Modifier.widthIn(max = (this@BoxWithConstraints.maxWidth - if (ui.peek == null) 0.dp else PeekSize) * 3 / 4))
                }
            }
        }
    }
}

/** More words to say than fit beside a name. */
@Composable
private fun Words(offer: Offer, onMove: (CardMove) -> Unit) = AmongTheCards {
    // Drawn smaller than they can be touched, to take as few lines as they can from the cards
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(Gap, Alignment.CenterHorizontally), Arrangement.spacedBy(Gap)) {
            for (say in offer.says) {
                FilledTonalButton(onClick = { onMove(say) }, Modifier.widthIn(min = 42.dp).testTag(buttonTag(say)), offer.isLive(say), contentPadding = PaddingValues(horizontal = 10.dp)) { Text(LocalWording.current.of(say.word)) }
            }
        }
    }
}

@Composable
private fun Hint(words: String) {
    Text(words, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun hint(seat: SeatUi, ui: TableUi, offer: Offer): String {
    val waitingOn = ui.seats.filter { it.toAct }
    val touchesPiles = offer.touchesPiles && offer.pick == null

    return when {
        ui.holdup?.words != null -> ui.holdup.words
        seat.toAct && ui.peek?.isOpen == false -> stringResource(R.string.table_peek)
        offer.ready.size > 1 -> stringResource(R.string.table_tap)
        // Until a pick is a whole play there is nothing to press, which a player new to the table should not have to guess
        offer.picks -> if (offer.ready.isEmpty()) stringResource(if (touchesPiles) R.string.table_pick_or_tap_pile else R.string.table_pick) else ""
        seat.toAct && offer.turns.isNotEmpty() && null !in offer.turns -> stringResource(R.string.table_tap_named, oneOf(offer.turns.filterNotNull()))
        seat.toAct && !offer.isEmpty -> stringResource(if (touchesPiles || offer.turns.isNotEmpty()) R.string.table_tap_pile else R.string.table_your_turn)
        // A seat to act is waited on itself, even in the moment before what it is offered can be touched
        seat.toAct || waitingOn.isEmpty() -> ""
        else -> waitingWords(waitingOn)
    }
}

@Composable
private fun oneOf(names: List<String>): String =
    ListFormatter.getInstance(LocalConfiguration.current.locales[0], ListFormatter.Type.OR, ListFormatter.Width.WIDE).format(names)

/** What a seat can do now. Buttons that do not fit side by side take another line: one out of reach is a move lost. */
@Composable
private fun Buttons(seat: SeatUi, ui: TableUi, offer: Offer, says: List<CardMove.Say>, onMove: (CardMove) -> Unit, modifier: Modifier) {
    @Composable
    fun Move(move: CardMove, words: String, lesser: Boolean = false) {
        val tagged = Modifier.testTag(buttonTag(move))
        val live = offer.isLive(move)

        if (lesser) OutlinedButton(onClick = { onMove(move) }, tagged, live) { Text(words) } else Button(onClick = { onMove(move) }, tagged, live) { Text(words) }
    }

    FlowRow(modifier, Arrangement.spacedBy(Gap, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
        // Beside cards to pick, taking a pile or saying a word is the lesser choice. With none, it is all there is to do, and says so
        offer.pressed.forEach { Move(it, ui.view.taking(it), lesser = offer.picks) }
        says.forEach { Move(it, LocalWording.current.of(it.word), lesser = offer.picks) }
        // After the words, so that it stays put when one is gone because another seat said it first. A pick with several places to go is played by touching one of them
        (offer.ready.values.singleOrNull() as? CardMove.Play)?.let { Move(it, ui.playing(it, seat.seat)) }
        offer.onlyTurn?.let { Move(it, ui.view.turning(it)) }

        ui.holdup?.let {
            OutlinedButton(onClick = it.onWayOut) { Text(it.wayOut) }
        }
    }
}

fun buttonTag(move: CardMove) = "button:$move"

@Composable
private fun TableView.taking(take: CardMove.Take) = take.word ?: stringResource(if (take.to.seat == null) R.string.table_move else R.string.table_take, named(take.from)).trim()

@Composable
private fun TableUi.playing(play: CardMove.Play, by: Seat): String = play.word ?: when {
    // From one pile of a seat's own to another, cards are laid out rather than played
    play.to.seat == by && play.from.seat == by && view.pile(play.to)?.place != PilePlace.InMiddle -> stringResource(R.string.table_lay, view.named(play.to)).trim()
    else -> destination(play, by)?.let { stringResource(R.string.table_play_to, it) } ?: stringResource(R.string.table_play)
}

/** What a button calls the pile that cards are played to [by] a seat, if it has anything on screen to call it by. */
fun TableUi.destination(play: CardMove.Play, by: Seat): String? {
    val pile = view.pile(play.to)?.takeIf { it.place != PilePlace.InMiddle }

    // Every seat's pile goes by the same name, so another seat's is told by whose it is
    return pile?.let { seats.firstOrNull { it.seat == play.to.seat && it.seat != by }?.name ?: view.named(play.to).takeIf { pile.isNamed } }
}

/** A card turned into a hand is drawn. */
@Composable
private fun TableView.turning(turn: CardMove.Flip) = turn.word ?: stringResource(if (pile(turn.to)?.layout == PileLayout.SPREAD) R.string.table_draw else R.string.table_turn)

private fun TableView.pile(id: PileId) = piles.firstOrNull { it.id == id }

/** What the game calls a pile, as the name reads inside a sentence. */
private fun TableView.named(id: PileId) = pile(id)?.label.orEmpty().lowercase()
