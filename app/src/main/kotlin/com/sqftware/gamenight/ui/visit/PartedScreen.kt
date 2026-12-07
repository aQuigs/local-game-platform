package com.sqftware.gamenight.ui.visit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.wordsFor

/** The moment between asking for a seat at the table that goes by [table] and being given one. */
@Composable
fun JoiningScreen(table: Sign, onLeave: () -> Unit) {
    val words = LocalResources.current.wordsFor(table)

    BackHandler(onBack = onLeave)
    KeepScreenOn()

    Message {
        CircularProgressIndicator()
        Text(stringResource(R.string.joining, words.table), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.joining_cancel)) }
    }
}

/**
 * Why this phone is not, or is no longer, at the table that goes by [table]. [onRejoin] is given when its line dropped
 * while it held a seat there, which it can then ask to have back. Without it, a line that dropped is a table that could
 * not be reached.
 */
@Composable
fun PartedScreen(table: Sign, why: Parting, onRejoin: (() -> Unit)?, onLeave: () -> Unit) {
    val words = LocalResources.current.wordsFor(table)

    BackHandler(onBack = onLeave)

    Message {
        val (said, advice) = when (why) {
            Parting.FULL -> stringResource(R.string.parted_full, words.startingTable) to null
            Parting.UNDER_WAY -> stringResource(R.string.parted_under_way, words.table) to stringResource(R.string.parted_under_way_advice, words.host)
            Parting.OTHER_VERSION -> stringResource(R.string.parted_other_version, words.host) to stringResource(R.string.parted_other_version_advice)
            Parting.ENDED -> stringResource(R.string.parted_ended, words.startingHost) to null
            Parting.LOST if onRejoin != null -> stringResource(R.string.parted_lost, words.table) to stringResource(R.string.parted_lost_advice, words.host)
            Parting.LOST -> stringResource(R.string.parted_unreachable, words.table) to stringResource(R.string.parted_unreachable_advice, words.host)
        }

        Text(said, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        advice?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }

        if (onRejoin != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.leave)) }
                Button(onClick = onRejoin) { Text(stringResource(R.string.parted_rejoin)) }
            }
        } else {
            Button(onClick = onLeave) { Text(stringResource(R.string.parted_ok)) }
        }
    }
}

@Composable
private fun Message(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}
