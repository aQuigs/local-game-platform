package com.sqftware.gamenight.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick

/**
 * Where a night starts: who this phone's player is, a table nearby to join, and the games to host one of. It shows
 * whatever games it is given, so adding a game to the app adds it here.
 */
@Composable
fun <G : Game<*, *, *>> HomeScreen(games: List<G>, name: String, onRename: (String) -> Unit, onPick: (G) -> Unit, onJoin: () -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }

    Page {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.home_playing_as, name),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.home_rename)) }
        }

        Button(onClick = onJoin, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        for (game in games) {
            Pick(
                game.name,
                pluralStringResource(R.plurals.home_players, game.players.last, game.players.first, game.players.last),
                onPick = { onPick(game) },
            )
        }
    }

    if (renaming) {
        NameDialog(
            name,
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }
}

/** A name is typed apart from the one in use, so that half a name is never what the player goes by. */
@Composable
private fun NameDialog(name: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var typed by rememberSaveable { mutableStateOf(name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.name_title)) },
        text = {
            OutlinedTextField(
                value = typed,
                // A host shows no more of a name than this, so there is no use in typing more
                onValueChange = { typed = it.cutToShow() },
                modifier = Modifier.testTag("name"),
                supportingText = { Text(stringResource(R.string.name_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(typed) }),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(typed) }) { Text(stringResource(R.string.name_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.name_cancel)) } },
    )
}
