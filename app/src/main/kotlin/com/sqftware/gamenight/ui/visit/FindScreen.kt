package com.sqftware.gamenight.ui.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick
import com.sqftware.gamenight.ui.TypingDialog
import com.sqftware.gamenight.wordsFor
import kotlinx.coroutines.delay

fun tableTag(table: OpenTable) = "table:${table.id}"

const val ADDRESS_TAG = "address"

/** How long nothing is found before the screen says what may be keeping a table from showing up. */
private const val NOTHING_YET_MILLIS = 10_000L

/** The tables open nearby, to join one, or else to type where one is, starting from what was last [typed]. */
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

@Composable
private fun AddressDialog(before: String, tableAt: (String) -> OpenTable?, onJoin: (OpenTable) -> Unit, onDismiss: () -> Unit) {
    var unread by rememberSaveable { mutableStateOf(false) }

    TypingDialog(
        stringResource(R.string.address_title),
        before,
        stringResource(if (unread) R.string.address_unread else R.string.address_help),
        stringResource(R.string.address_join),
        stringResource(R.string.address_cancel),
        // Everything a host's screen shows is digits and dots, a port too, so the keypad that has just those types all of
        // it with nothing to hunt for
        KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
        ADDRESS_TAG,
        onDone = { typed -> tableAt(typed)?.let(onJoin) ?: run { unread = true } },
        onDismiss,
        isError = unread,
        onType = { it.also { unread = false } },
    )
}
