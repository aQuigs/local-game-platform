package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.ui.theme.LocalTableColors

/** A seat's name, marked while the table waits on it. */
@Composable
fun SeatName(seat: SeatUi) {
    Row(Modifier.alpha(if (seat.away) 0.6f else 1f), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
        if (seat.toAct) {
            val waiting = waitingWords(listOf(seat))

            Box(Modifier.size(8.dp).clip(CircleShape).background(LocalTableColors.current.playable).semantics { contentDescription = waiting })
        }

        Text(
            seat.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (seat.toAct) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A seat played elsewhere, by name. The line that says it is away is kept with nothing to say, so that nothing shifts. */
@Composable
fun FarSeat(seat: SeatUi, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        SeatName(seat)
        Text(
            if (seat.away) stringResource(R.string.table_away) else "",
            style = MaterialTheme.typography.labelSmall,
            color = LocalContentColor.current.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A seat played here, by name, with what it is told and what it can do through [onMove]. */
@Composable
fun ControlRow(seat: SeatUi, ui: TableUi, offer: Offer, onMove: (CardMove) -> Unit, modifier: Modifier = Modifier) {
    // On a phone everyone plays around, a seat that only turns cards has its deck as near as any button
    val controlled = ui.seats.count { it.here } == 1 || offer.picks || offer.takes.isNotEmpty()

    BoxWithConstraints(modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 56.dp), Arrangement.spacedBy(Gap), Alignment.CenterVertically) {
            AmongTheCards {
                Column(Modifier.weight(1f)) {
                    SeatName(seat)
                    if (controlled) {
                        Hint(hint(seat, ui, offer))
                    }
                }
            }
            if (controlled) {
                Buttons(ui.view, offer, ui.holdup, onMove, Modifier.widthIn(max = this@BoxWithConstraints.maxWidth * 3 / 4))
            }
        }
    }
}

@Composable
private fun Hint(words: String) {
    Text(words, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun hint(seat: SeatUi, ui: TableUi, offer: Offer): String {
    val waitingOn = ui.seats.filter { it.toAct }

    return when {
        ui.holdup?.words != null -> ui.holdup.words
        // Until a pick is a whole play there is nothing to press, which a player new to the table should not have to guess
        offer.picks -> if (offer.ready.isEmpty()) stringResource(R.string.table_pick) else ""
        offer.takes.isNotEmpty() || offer.onlyTurn != null -> stringResource(R.string.table_your_turn)
        // A seat to act is waited on itself, even in the moment before what it is offered can be touched
        seat.toAct || waitingOn.isEmpty() -> ""
        else -> waitingWords(waitingOn)
    }
}

/** What a seat can do now. Buttons that do not fit side by side take another line: one out of reach is a move lost. */
@Composable
private fun Buttons(view: TableView, offer: Offer, holdup: Holdup?, onMove: (CardMove) -> Unit, modifier: Modifier) {
    FlowRow(modifier, Arrangement.spacedBy(Gap, Alignment.End), itemVerticalAlignment = Alignment.CenterVertically) {
        for (take in offer.takes) {
            val words = @Composable { Text(stringResource(R.string.table_take, view.named(take.from))) }

            // Beside cards to pick, taking is the lesser choice. With none, it is all there is to do, and says so
            if (offer.picks) OutlinedButton(onClick = { onMove(take) }) { words() } else Button(onClick = { onMove(take) }) { words() }
        }

        for (play in offer.ready) {
            // From one pile of a seat's own to another, cards are laid out rather than played
            val words = if (play.to.seat != null && play.to.seat == play.from.seat) R.string.table_lay else R.string.table_play_to

            Button(onClick = { onMove(play) }) { Text(stringResource(words, view.named(play.to))) }
        }

        offer.onlyTurn?.let { turn ->
            Button(onClick = { onMove(turn) }) { Text(stringResource(R.string.table_turn)) }
        }

        holdup?.let {
            OutlinedButton(onClick = it.onWayOut) { Text(it.wayOut) }
        }
    }
}

/** What the game calls a pile, as the name reads inside a sentence. */
private fun TableView.named(id: PileId) = piles.firstOrNull { it.id == id }?.label.orEmpty().lowercase()
