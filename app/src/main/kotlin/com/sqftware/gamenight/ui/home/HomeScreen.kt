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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.cutToShow
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick

/**
 * Where a night starts: who this phone's player is, a table nearby to join, and the games to host one of. It shows
 * whatever games it is given, so adding a game to the app adds it here. With [asksName], the player is asked for a name
 * on the way to either, and goes by [name] if they give none.
 */
@Composable
fun <G : Game<*, *, *>> HomeScreen(
    games: List<G>,
    name: String,
    isNameChosen: Boolean,
    asksName: Boolean,
    onRename: (String) -> Unit,
    onPick: (G) -> Unit,
    onJoin: () -> Unit,
) {
    var renaming by rememberSaveable { mutableStateOf(false) }

    // Where the player was going when they were asked for a name: to pick the game at this place, or, past the last, to join.
    // A place can be saved, so that the question is still there if the screen is rebuilt
    var asking by rememberSaveable { mutableStateOf<Int?>(null) }
    val go = { to: Int -> games.getOrNull(to)?.let(onPick) ?: onJoin() }
    val named = { to: Int -> if (asksName) asking = to else go(to) }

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

        Button(onClick = { named(games.size) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_join)) }

        Text(stringResource(R.string.home_heading), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        games.forEachIndexed { place, game ->
            Pick(
                game.name,
                pluralStringResource(R.plurals.home_players, game.players.last, game.players.first, game.players.last),
                onPick = { named(place) },
            )
        }
    }

    if (renaming) {
        NameDialog(
            stringResource(R.string.name_title),
            // The phone's own name is nothing to edit
            if (isNameChosen) name else "",
            stringResource(R.string.name_cancel),
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }

    asking?.let { to ->
        val goAs = { given: String ->
            asking = null
            onRename(given)
            go(to)
        }

        NameDialog(stringResource(R.string.name_ask), "", stringResource(R.string.name_skip), onSave = goAs, onDismiss = { goAs("") })
    }
}

/** A name is typed apart from the one in use, so that half a name is never what the player goes by. */
@Composable
private fun NameDialog(title: String, name: String, dismiss: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    val field = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            val window = LocalWindowInfo.current

            OutlinedTextField(
                value = typed,
                // A host shows no more of a name than this, so there is no use in typing more
                onValueChange = { typed = it.copy(text = it.text.cutToShow()) },
                modifier = Modifier.focusRequester(field).testTag("name"),
                supportingText = { Text(stringResource(R.string.name_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(typed.text) }),
            )

            // The keyboard comes up only for a field in the window in use, which the dialog's is not at first
            LaunchedEffect(window.isWindowFocused) {
                if (window.isWindowFocused) {
                    field.requestFocus()
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(typed.text) }) { Text(stringResource(R.string.name_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}
