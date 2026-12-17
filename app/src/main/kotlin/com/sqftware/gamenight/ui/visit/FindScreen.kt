package com.sqftware.gamenight.ui.visit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick
import com.sqftware.gamenight.ui.ReadingDialog
import com.sqftware.gamenight.ui.copiedText
import com.sqftware.gamenight.wordsFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun tableTag(table: OpenTable) = "table:${table.id}"

const val ADDRESS_TAG = "address"

const val INVITE_TAG = "invite"

/** How long nothing is found before the screen says what may be keeping a table from showing up. */
private const val NOTHING_YET_MILLIS = 10_000L

/**
 * The tables open nearby, where it [looks] for them, to join one, or else a host's code to [scan], an invite to paste, or where a table is to type,
 * starting from what was last [typed], or [isLinked] to. Each of those is read by [tableAt], and what is typed is told [onTyped].
 */
@Composable
fun FindScreen(
    tables: List<OpenTable>,
    looks: Boolean,
    reachable: Boolean,
    typed: String,
    isLinked: Boolean,
    tableAt: (String) -> OpenTable?,
    scan: suspend () -> String?,
    onTyped: (String) -> Unit,
    onJoin: (OpenTable) -> Unit,
    onBack: () -> Unit,
) {
    var nothingYet by remember { mutableStateOf(false) }
    var entering by rememberSaveable { mutableStateOf(isLinked) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    var scanned by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    // Counted afresh each time the list empties: a table that showed up and went was not being hidden by the network
    LaunchedEffect(tables.isEmpty(), looks, reachable) {
        nothingYet = false

        if (tables.isEmpty() && looks && reachable) {
            delay(NOTHING_YET_MILLIS)
            nothingYet = true
        }
    }

    Page {
        Text(stringResource(R.string.find_title), style = MaterialTheme.typography.displaySmall)

        if (!looks) {
            Caption(stringResource(R.string.find_not_looking))
        } else if (!reachable) {
            Text(stringResource(R.string.find_no_wifi), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        } else if (tables.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.find_looking), style = MaterialTheme.typography.titleMedium)
            }
        }

        for (table in tables) {
            Pick(LocalResources.current.wordsFor(table).startingTable, LocalWording.current.of(table.sign?.game.orEmpty()), onPick = { onJoin(table) }, Modifier.testTag(tableTag(table)))
        }

        if (looks) {
            Caption(stringResource(R.string.find_help))
        }

        if (nothingYet) {
            Caption(stringResource(R.string.find_nothing_yet))
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    val code = scan() ?: return@launch
                    val table = tableAt(code)

                    // As a link does, a code joins by itself only a table nearby, and the player is asked about any other
                    if (table != null && !table.far) {
                        onJoin(table)
                    } else {
                        scanned = code
                        pasting = true
                    }
                }
            },
            Modifier.fillMaxWidth(),
        ) {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.find_scan))
        }
        OutlinedButton(onClick = { pasting = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.find_invite)) }
        OutlinedButton(onClick = { entering = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.find_enter)) }
        TextButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }

    if (entering) {
        ReadingDialog(
            stringResource(R.string.address_title),
            typed,
            stringResource(R.string.address_help),
            stringResource(R.string.address_unread),
            stringResource(R.string.address_join),
            // Everything a host's screen shows is digits and dots, a port too, so the keypad that has just those types all of
            // it with nothing to hunt for
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Go),
            ADDRESS_TAG,
            read = {
                onTyped(it)
                tableAt(it)
            },
            onRead = {
                entering = false
                onJoin(it)
            },
            onDismiss = { entering = false },
        )
    }

    if (pasting) {
        val context = LocalContext.current
        val close = {
            pasting = false
            scanned = null
        }
        // What the player has just scanned, or an invite they have just copied, is already in hand
        val given = remember { scanned ?: context.copiedText().takeIf { tableAt(it) != null }.orEmpty() }

        ReadingDialog(
            stringResource(R.string.find_invite),
            given,
            stringResource(R.string.invite_help),
            stringResource(R.string.invite_unread),
            stringResource(R.string.address_join),
            KeyboardOptions(imeAction = ImeAction.Go),
            INVITE_TAG,
            read = tableAt,
            onRead = {
                close()
                onJoin(it)
            },
            onDismiss = close,
        )
    }
}
