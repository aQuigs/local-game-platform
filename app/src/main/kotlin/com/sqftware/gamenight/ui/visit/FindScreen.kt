package com.sqftware.gamenight.ui.visit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Pick
import kotlinx.coroutines.delay

fun tableTag(table: OpenTable) = "table:${table.id}"

/** How long nothing is found before the screen says what may be keeping a table from showing up. */
private const val NOTHING_YET_MILLIS = 10_000L

/**
 * The tables open nearby, to join one. With none found yet it keeps looking, and says what makes a table findable. Once
 * it has looked a while and found nothing, it adds what to try where the network keeps phones from seeing each other.
 */
@Composable
fun FindScreen(tables: List<OpenTable>, onJoin: (OpenTable) -> Unit, onBack: () -> Unit) {
    var nothingYet by remember { mutableStateOf(false) }

    // Counted afresh each time the list empties: a table that showed up and went was not being hidden by the network
    LaunchedEffect(tables.isEmpty()) {
        nothingYet = false

        if (tables.isEmpty()) {
            delay(NOTHING_YET_MILLIS)
            nothingYet = true
        }
    }

    Page {
        Text(stringResource(R.string.find_title), style = MaterialTheme.typography.displaySmall)

        if (tables.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.find_looking), style = MaterialTheme.typography.titleMedium)
            }
        }

        for (table in tables) {
            Pick(stringResource(R.string.table_of, table.sign.host), table.sign.game, onPick = { onJoin(table) }, Modifier.testTag(tableTag(table)))
        }

        Text(stringResource(R.string.find_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (nothingYet) {
            Text(stringResource(R.string.find_nothing_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        TextButton(onClick = onBack) { Text(stringResource(R.string.find_back)) }
    }
}
