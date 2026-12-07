package com.sqftware.gamenight.ui.stats

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Tallies

/** How this phone's player has done at each game. */
@Composable
fun StatsScreen(tallies: Map<String, Tally>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    Page(footer = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }) {
        Text(stringResource(R.string.stats_title), style = MaterialTheme.typography.displaySmall)

        if (tallies.isEmpty()) Caption(stringResource(R.string.stats_empty)) else Tallies(tallies.toList())
    }
}
