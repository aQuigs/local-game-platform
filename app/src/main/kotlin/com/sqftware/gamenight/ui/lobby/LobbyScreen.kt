package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.GameTitle
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.LeaveDialog
import com.sqftware.gamenight.ui.Page

fun playerTag(seat: Seat) = "player:${seat.index}"

/**
 * A table between games on the phone that hosts it, which is the one that deals. [takes] is how many players the game
 * can be dealt to, and [typed] what a friend whose phone does not find the table can type to reach it. While this phone
 * is not [reachable], it says that in place of how to join. Closing the table sends everyone at it home.
 */
@Composable
fun HostLobby(game: String, guide: Guide, players: List<String>, seat: Seat, takes: IntRange, reachable: Boolean, typed: List<String>, onDeal: () -> Unit, onClose: () -> Unit) {
    val full = players.size >= takes.last
    val dealable = players.size in takes
    var closing by rememberSaveable { mutableStateOf(false) }

    // A host sitting alone closes a table nobody else is at, which there is nothing to ask about
    val close = { if (players.size == 1) onClose() else closing = true }

    Lobby(game, guide, stringResource(R.string.lobby_yours), players, seat, onBack = close) {
        // A table with no seat left stops inviting
        if (!full && !reachable) {
            Text(stringResource(R.string.lobby_no_wifi), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        } else if (!full) {
            Text(stringResource(R.string.lobby_how_to_join), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (typed.isNotEmpty()) {
                Text(
                    stringResource(R.string.lobby_typed, typed.joinToString(stringResource(R.string.lobby_typed_or))),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // What the host is waiting for: enough players to deal, then whoever else is still to come, then nobody
        val waitingFor = when {
            full -> stringResource(R.string.lobby_full)
            dealable -> pluralStringResource(R.plurals.lobby_takes, takes.last, game, takes.first, takes.last)
            else -> pluralStringResource(R.plurals.lobby_needs, takes.first, game, takes.first)
        }
        Text(waitingFor, style = MaterialTheme.typography.bodyLarge)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
            OutlinedButton(onClick = close) { Text(stringResource(R.string.close_table)) }
            Button(onClick = onDeal, enabled = dealable) { Text(stringResource(R.string.lobby_deal)) }
        }
    }

    if (closing) {
        LeaveDialog(
            title = stringResource(R.string.close_title),
            text = stringResource(R.string.lobby_close_text),
            stay = stringResource(R.string.stay),
            leave = stringResource(R.string.close_table),
            onStay = { closing = false },
            onLeave = onClose,
        )
    }
}

/**
 * A table between games on a guest's phone, which waits for the host to deal, or while it is [returning] for its line to
 * the host. [players] starts with the host.
 */
@Composable
fun GuestLobby(game: String, guide: Guide, players: List<String>, seat: Seat, returning: Boolean, onLeave: () -> Unit) {
    val host = players.first()
    var leaving by rememberSaveable { mutableStateOf(false) }

    Lobby(game, guide, stringResource(R.string.table_of, host), players, seat, onBack = { leaving = true }) {
        Text(if (returning) stringResource(R.string.reconnecting) else stringResource(R.string.lobby_waiting, host), style = MaterialTheme.typography.bodyLarge)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = { leaving = true }) { Text(stringResource(R.string.leave)) }
        }
    }

    if (leaving) {
        LeaveDialog(
            title = stringResource(R.string.leave_title, host),
            text = null,
            stay = stringResource(R.string.stay),
            leave = stringResource(R.string.leave),
            onStay = { leaving = false },
            onLeave = onLeave,
        )
    }
}

/**
 * What a table between games shows on any phone at it: whose it is, and who is sitting at it in seat order, with the
 * player on this phone marked. Under that comes whatever [content] the phone's part in the table adds.
 */
@Composable
private fun Lobby(game: String, guide: Guide, whose: String, players: List<String>, seat: Seat, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page {
        GameTitle(game, guide)
        Text(whose, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            players.forEachIndexed { index, name -> PlayerRow(Seat(index), name, here = index == seat.index) }
        }

        content()
    }
}

@Composable
private fun PlayerRow(seat: Seat, name: String, here: Boolean) {
    // Read out as one thing, so that "You" is heard with the name it marks
    Card(Modifier.fillMaxWidth().testTag(playerTag(seat)).semantics(mergeDescendants = true) {}) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (here) {
                Text(stringResource(R.string.lobby_you), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
