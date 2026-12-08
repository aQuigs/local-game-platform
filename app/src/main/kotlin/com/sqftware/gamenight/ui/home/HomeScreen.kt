package com.sqftware.gamenight.ui.home

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.OfferDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.Pick
import com.sqftware.gamenight.ui.ReadingDialog

const val INVITE_TAG = "invite"

/** Where a night starts: who this phone's player is, a table to join, and the [games] to host one of, those named in [favorites] first. */
@Composable
fun <G : Game<*, *, *>> HomeScreen(
    games: List<G>,
    favorites: Set<String>,
    player: PlayerName,
    asksName: Boolean,
    offersUpdate: Boolean,
    onRename: (String) -> Unit,
    onPick: (G) -> Unit,
    onFavorite: (G, Boolean) -> Unit,
    onJoin: () -> Unit,
    invitedTo: (String) -> OpenTable?,
    onAccept: (OpenTable) -> Unit,
    onStats: () -> Unit,
    onLook: () -> Unit,
    onSound: () -> Unit,
    onUpdate: () -> Unit,
    onPutOffUpdate: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }
    var pasting by rememberSaveable { mutableStateOf(false) }

    Page {
        PageTitle(stringResource(R.string.app_name))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.home_playing_as, player.name),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.home_rename)) }
        }

        Button(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }
        OutlinedButton(onClick = { pasting = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_invite)) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onStats, Modifier.weight(1f)) { Text(stringResource(R.string.stats_title)) }
            OutlinedButton(onClick = onLook, Modifier.weight(1f)) { Text(stringResource(R.string.look_title)) }
            OutlinedButton(onClick = onSound, Modifier.weight(1f)) { Text(stringResource(R.string.sound_title)) }
        }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (game in games.sortedByDescending { it.name in favorites }) {
                key(game.name) {
                    val name = LocalWording.current.of(game.name)

                    Pick(name, playersOf(game.players), onPick = { onPick(game) }) {
                        Star(name, game.name in favorites) { onFavorite(game, it) }
                    }
                }
            }
        }
    }

    if (renaming) {
        NameDialog(
            stringResource(R.string.name_title),
            // The phone's own name is nothing to edit
            if (player.isChosen) player.name else "",
            stringResource(R.string.name_help),
            stringResource(R.string.cancel),
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }

    if (pasting) {
        val context = LocalContext.current
        // An invite the player has just copied is already in hand
        val copied = remember { context.copiedText().takeIf { invitedTo(it) != null }.orEmpty() }

        ReadingDialog(
            stringResource(R.string.home_invite),
            copied,
            stringResource(R.string.invite_help),
            stringResource(R.string.invite_unread),
            stringResource(R.string.address_join),
            KeyboardOptions(imeAction = ImeAction.Go),
            INVITE_TAG,
            read = invitedTo,
            onRead = {
                pasting = false
                onAccept(it)
            },
            onDismiss = { pasting = false },
        )
    }

    if (asksName) {
        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_help), stringResource(R.string.name_skip), onSave = onRename, onDismiss = { onRename("") })
    }

    // Found a moment after the app opens, when the player may be typing already
    if (offersUpdate && !renaming && !pasting && !asksName) {
        OfferDialog(stringResource(R.string.update_title), stringResource(R.string.update_text), stringResource(R.string.update), onUpdate, onPutOffUpdate)
    }
}

@Composable
private fun Star(game: String, isFavorite: Boolean, onFavorite: (Boolean) -> Unit) {
    IconToggleButton(isFavorite, onFavorite) {
        Icon(painterResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline), stringResource(R.string.home_favorite, game))
    }
}

private fun Context.copiedText(): String = getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text?.toString().orEmpty()

@Composable
private fun playersOf(range: IntRange) =
    if (range.first == range.last) pluralStringResource(R.plurals.home_players_just, range.last, range.last) else pluralStringResource(R.plurals.home_players, range.last, range.first, range.last)
