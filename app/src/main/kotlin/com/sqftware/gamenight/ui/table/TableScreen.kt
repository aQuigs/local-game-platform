package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.Snapshot
import kotlinx.coroutines.delay

data class Player(val seat: Seat, val name: String)

/** How long a seat's moves are shown before they can be touched. */
private const val SETTLE_MILLIS = 400L

/**
 * A card game in progress, for the seats played on this device. It reaches the game only through each seat's [links]
 * entry, so it is the same screen whether the match runs here or on another phone.
 */
@Composable
fun TableScreen(
    players: List<Player>,
    links: List<SeatLink<CardMove, TableView>>,
    onPlayAgain: () -> Unit,
    onLeave: () -> Unit,
) {
    // A new game brings new links, and what follows one game's links must not outlive them
    key(links) {
        LinkedTable(players, links, onPlayAgain, onLeave)
    }
}

@Composable
private fun LinkedTable(
    players: List<Player>,
    links: List<SeatLink<CardMove, TableView>>,
    onPlayAgain: () -> Unit,
    onLeave: () -> Unit,
) {
    val snapshots = links.associate { it.seat to it.snapshots.collectAsState(initial = null).value }
    val touchable = snapshots.mapValues { (_, snapshot) -> settledMoves(snapshot) }
    // The table is drawn as the first seat here sees it; with several seats here, none of them can hold hidden cards yet
    val shown = snapshots[links.first().seat]
    var leaving by remember { mutableStateOf(false) }

    // Leaving a game under way ends it for everyone, so that is asked about first. One that is over, or whose table has
    // yet to arrive, has nothing to lose.
    BackHandler { if (shown != null && shown.outcome == null) leaving = true else onLeave() }

    if (shown != null) {
        KeepScreenOn()

        Box(Modifier.fillMaxSize()) {
            CardTable(
                TableUi(
                    view = shown.view,
                    seats = players.map { SeatUi(it.seat, it.name, toAct = it.seat in shown.toAct, here = it.seat in snapshots) },
                    moves = touchable,
                ),
                onMove = { seat, move -> snapshots[seat]?.let { seen -> links.first { it.seat == seat }.play(move, seen.version) } },
                Modifier.safeDrawingPadding(),
            )

            shown.outcome?.let { GameOver(it, players, onPlayAgain, onLeave) }
        }
    }

    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text(stringResource(R.string.table_leave_title)) },
            text = { Text(stringResource(R.string.table_leave_text)) },
            confirmButton = { TextButton(onClick = onLeave) { Text(stringResource(R.string.table_leave)) } },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text(stringResource(R.string.table_stay)) } },
        )
    }
}

/**
 * The moves a seat may touch now: those it is offered, once they have been on screen for a moment. A tap already on its
 * way when the table changes, such as the second of a double tap, then lands on nothing instead of acting on a table its
 * player has not taken in. Moves a seat was already offered stay touchable while other seats play.
 */
@Composable
private fun settledMoves(snapshot: Snapshot<CardMove, TableView>?): List<CardMove> {
    val offer = snapshot?.offeredSince
    var settled by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(offer) {
        delay(SETTLE_MILLIS)
        settled = offer
    }

    return if (snapshot != null && settled == offer) snapshot.moves else emptyList()
}

/** A table is looked at far more than it is touched, and a phone that dims mid-game hides the cards from its player. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** Who placed where, over the table as the game left it. */
@Composable
fun GameOver(outcome: Outcome, players: List<Player>, onPlayAgain: () -> Unit, onLeave: () -> Unit) {
    val ordinals = stringArrayResource(R.array.places)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.over_title), style = MaterialTheme.typography.headlineSmall)

                outcome.places.forEachIndexed { place, seats ->
                    val names = players.filter { it.seat in seats }.joinToString { it.name }
                    Text(stringResource(R.string.over_place, ordinals[place], names), style = MaterialTheme.typography.bodyLarge)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.over_done)) }
                    Button(onClick = onPlayAgain) { Text(stringResource(R.string.over_again)) }
                }
            }
        }
    }
}
