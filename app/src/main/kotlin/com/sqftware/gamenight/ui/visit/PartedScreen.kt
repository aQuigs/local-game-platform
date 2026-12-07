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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.ui.KeepScreenOn

/** The moment between asking for a seat at [host]'s table and being given one. */
@Composable
fun JoiningScreen(host: String, onLeave: () -> Unit) {
    BackHandler(onBack = onLeave)
    KeepScreenOn()

    Message {
        CircularProgressIndicator()
        Text(stringResource(R.string.joining, host), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        OutlinedButton(onClick = onLeave) { Text(stringResource(R.string.joining_cancel)) }
    }
}

/**
 * Why this phone is not, or is no longer, at [host]'s table. [onRejoin] is given when its line dropped while it held a
 * seat there, which it can then ask to have back. Without it, a line that dropped is a table that could not be reached.
 */
@Composable
fun PartedScreen(host: String, why: Parting, onRejoin: (() -> Unit)?, onLeave: () -> Unit) {
    BackHandler(onBack = onLeave)

    Message {
        val (said, advice) = when (why) {
            Parting.FULL -> R.string.parted_full to null
            Parting.UNDER_WAY -> R.string.parted_under_way to R.string.parted_under_way_advice
            Parting.OTHER_VERSION -> R.string.parted_other_version to R.string.parted_other_version_advice
            Parting.ENDED -> R.string.parted_ended to null
            Parting.LOST if onRejoin != null -> R.string.parted_lost to R.string.parted_lost_advice
            Parting.LOST -> R.string.parted_unreachable to R.string.parted_unreachable_advice
        }

        Text(stringResource(said, host), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        advice?.let {
            Text(stringResource(it, host), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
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
