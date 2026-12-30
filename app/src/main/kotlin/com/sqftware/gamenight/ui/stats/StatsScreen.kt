package com.sqftware.gamenight.ui.stats

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Tallies

/** How this phone's player has done at each game, and the way to every one that ended here. */
@Composable
fun StatsScreen(tallies: Map<String, Tally>, onHistory: () -> Unit, onBack: () -> Unit) {
    val wording = LocalWording.current

    Page(stringResource(R.string.stats_title), onBack, beside = { TextButton(onHistory) { Text(stringResource(R.string.history_title)) } }) {
        if (tallies.isEmpty()) Caption(stringResource(R.string.stats_empty)) else Tallies(tallies.map { (game, tally) -> wording.of(game) to tally })
    }
}
