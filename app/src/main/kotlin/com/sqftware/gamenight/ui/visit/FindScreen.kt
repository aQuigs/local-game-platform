package com.sqftware.gamenight.ui.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick
import com.sqftware.gamenight.wordsFor
import kotlinx.coroutines.delay

fun tableTag(table: OpenTable) = "table:${table.id}"

const val ADDRESS_TAG = "address"

/** How long nothing is found before the screen says what may be keeping a table from showing up. */
private const val NOTHING_YET_MILLIS = 10_000L

/**
 * The tables open nearby, to join one. With none found yet it keeps looking, and says what makes a table findable. Once
 * it has looked a while and found nothing, it adds what to try where the network keeps phones from seeing each other.
 * The first of those is always on offer: typing where the table is, as its host's screen shows it, which [tableAt]
 * turns into the table to join, or into null when what was typed could not be where a table is. [typed] is what was typed
 * there before, if anything was. While this phone is not [reachable] by any nearby, there is nothing to look for, and it
 * says so instead.
 */
@Composable
fun FindScreen(tables: List<OpenTable>, reachable: Boolean, typed: String, tableAt: (String) -> OpenTable?, onJoin: (OpenTable) -> Unit, onBack: () -> Unit) {
    var nothingYet by remember { mutableStateOf(false) }
    var entering by rememberSaveable { mutableStateOf(false) }

    // Counted afresh each time the list empties: a table that showed up and went was not being hidden by the network
    LaunchedEffect(tables.isEmpty(), reachable) {
        nothingYet = false

        if (tables.isEmpty() && reachable) {
            delay(NOTHING_YET_MILLIS)
            nothingYet = true
        }
    }

    Page {
        Text(stringResource(R.string.find_title), style = MaterialTheme.typography.displaySmall)

        if (!reachable) {
            Text(stringResource(R.string.find_no_wifi), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        } else if (tables.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.find_looking), style = MaterialTheme.typography.titleMedium)
            }
        }

        for (table in tables) {
            Pick(LocalResources.current.wordsFor(table).startingTable, table.sign?.game.orEmpty(), onPick = { onJoin(table) }, Modifier.testTag(tableTag(table)))
        }

        Text(stringResource(R.string.find_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (nothingYet) {
            Text(stringResource(R.string.find_nothing_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.find_back)) }
            OutlinedButton(onClick = { entering = true }) { Text(stringResource(R.string.find_enter)) }
        }
    }

    if (entering) {
        AddressDialog(
            typed,
            tableAt,
            onJoin = {
                entering = false
                onJoin(it)
            },
            onDismiss = { entering = false },
        )
    }
}

/** Asks where a table is, starting from what was typed [before]. What is typed that could not be where one is stays in the dialog, to be put right. */
@Composable
private fun AddressDialog(before: String, tableAt: (String) -> OpenTable?, onJoin: (OpenTable) -> Unit, onDismiss: () -> Unit) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(before, TextRange(before.length))) }
    var unread by rememberSaveable { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val join = {
        val table = tableAt(typed.text)

        if (table == null) unread = true else onJoin(table)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.address_title)) },
        text = {
            // There is nothing else here to touch first, so the field takes what is typed without a touch. It can only
            // once the dialog's own window is the one the device has turned to: before that no keyboard comes up
            val turnedTo = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(turnedTo) {
                if (turnedTo) field.requestFocus()
            }

            OutlinedTextField(
                value = typed,
                onValueChange = {
                    // Told of the cursor moving too, which puts nothing right
                    unread = unread && it.text == typed.text
                    typed = it
                },
                modifier = Modifier.focusRequester(field).testTag(ADDRESS_TAG),
                supportingText = { Text(stringResource(if (unread) R.string.address_unread else R.string.address_help)) },
                isError = unread,
                singleLine = true,
                // Everything a host's screen shows is digits and dots, a port too, so the keypad that has just those
                // types all of it with nothing to hunt for
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { join() }),
            )
        },
        confirmButton = { TextButton(onClick = join) { Text(stringResource(R.string.address_join)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.address_cancel)) } },
    )
}
