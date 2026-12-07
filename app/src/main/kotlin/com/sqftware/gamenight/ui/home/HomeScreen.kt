package com.sqftware.gamenight.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.Pick
import com.sqftware.gamenight.ui.TypingDialog

/** Where a night starts: who this phone's player is, a table nearby to join, and the [games] to host one of. */
@Composable
fun <G : Game<*, *, *>> HomeScreen(
    games: List<G>,
    player: PlayerName,
    asksName: Boolean,
    onRename: (String) -> Unit,
    onPick: (G) -> Unit,
    onJoin: () -> Unit,
    onStats: () -> Unit,
    onLook: () -> Unit,
    onSound: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }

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

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onStats, Modifier.weight(1f)) { Text(stringResource(R.string.stats_title)) }
            OutlinedButton(onClick = onLook, Modifier.weight(1f)) { Text(stringResource(R.string.look_title)) }
            OutlinedButton(onClick = onSound, Modifier.weight(1f)) { Text(stringResource(R.string.sound_title)) }
        }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (game in games) {
                Pick(game.name, playersOf(game.players), onPick = { onPick(game) })
            }
        }
    }

    if (renaming) {
        NameDialog(
            stringResource(R.string.name_title),
            // The phone's own name is nothing to edit
            if (player.isChosen) player.name else "",
            stringResource(R.string.cancel),
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }

    if (asksName) {
        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_skip), onSave = onRename, onDismiss = { onRename("") })
    }
}

@Composable
private fun playersOf(range: IntRange) =
    if (range.first == range.last) pluralStringResource(R.plurals.home_players_just, range.last, range.last) else pluralStringResource(R.plurals.home_players, range.last, range.first, range.last)

@Composable
private fun NameDialog(title: String, name: String, dismiss: String, onSave: (String) -> Unit, onDismiss: () -> Unit) = TypingDialog(
    title,
    name,
    stringResource(R.string.name_help),
    stringResource(R.string.name_save),
    dismiss,
    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
    tag = "name",
    onSave,
    onDismiss,
    // A host shows no more of a name than this, so there is no use in typing more
    onType = { it.cutToShow() },
)
