package com.sqftware.gamenight.ui.stats

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.Tallies

/** How this phone's player has done at each game. */
@Composable
fun StatsScreen(tallies: Map<String, Tally>, onBack: () -> Unit) {
    val wording = LocalWording.current

    Page(stringResource(R.string.stats_title), onBack) {
        if (tallies.isEmpty()) Caption(stringResource(R.string.stats_empty)) else Tallies(tallies.map { (game, tally) -> wording.of(game) to tally })
    }
}
