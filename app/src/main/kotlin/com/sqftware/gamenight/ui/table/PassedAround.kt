package com.sqftware.gamenight.ui.table

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.sqftware.gamenight.R
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.inTurnAfter
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Message
import kotlinx.coroutines.delay

private const val LAST_LOOK_MILLIS = 1_500L

/**
 * Who is to see a phone passed around, after [last] if anyone has yet: whom the table waits on, one at a time in turn. A
 * seat it still waits on keeps the phone, and so does the last to see it once the game is over.
 */
fun looker(last: Seat?, toAct: Set<Seat>): Seat? = when {
    toAct.isEmpty() || last in toAct -> last
    last == null -> toAct.minBy { it.index }
    else -> toAct.inTurnAfter(last).first()
}

/**
 * A phone passed between the seats of a game with hands. Each in turn is shown the [table] as their own phone would show
 * it. A moment after the [last] one's move, time to see what came of it, a curtain hides it until the next says the phone is theirs.
 */
@Composable
fun PassedAround(
    players: List<Player>,
    links: List<SeatLink<CardMove, TableView>>,
    role: Role,
    last: Seat?,
    onLook: (Seat) -> Unit,
    table: @Composable (SeatLink<CardMove, TableView>) -> Unit,
) {
    val link = links.firstOrNull { it.seat == last } ?: links.first()
    val now = link.snapshots.collectAsState(initial = null).value ?: return
    val next = looker(last, now.toAct)
    // Saved, so that turning the phone as it is passed does not show the last hand again
    var hidden by rememberSaveable(last, next) { mutableStateOf(last == null) }

    LaunchedEffect(last, next) {
        if (next != last) {
            delay(LAST_LOOK_MILLIS)
            hidden = true
        }
    }

    if (next == null || next == last || !hidden) {
        table(link)
    } else {
        // As the last looker is told it, since the next may be told instead what to do with a hand they have yet to see
        val said = now.view.notice?.takeIf { last != null }

        Curtain(said?.about(players.firstOrNull { it.seat == said.seat }?.name, LocalWording.current), players.first { it.seat == next }.name, role, onLook = { onLook(next) })
    }
}

@Composable
private fun Curtain(said: String?, next: String, role: Role, onLook: () -> Unit) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    // A second tap on the move that brought the curtain up must not lift it
    val settled by produceState(initialValue = false) {
        delay(SETTLE_MILLIS)
        value = true
    }

    BackHandler { leaving = true }
    KeepScreenOn()

    Message {
        if (said != null) {
            Text(said, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Text(stringResource(R.string.pass_to, next), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Button(onClick = onLook, enabled = settled) { Text(stringResource(R.string.pass_taken, next)) }
    }

    if (leaving) {
        Leaving(role, over = false, onStay = { leaving = false })
    }
}
