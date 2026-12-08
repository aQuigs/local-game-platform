package com.sqftware.gamenight.ui.stats

import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.LocalWording
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.Tallies

/** How this phone's player has done at each game. */
@Composable
fun StatsScreen(tallies: Map<String, Tally>, onBack: () -> Unit) {
    val wording = LocalWording.current

    BackHandler(onBack = onBack)

    Page(footer = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }) {
        PageTitle(stringResource(R.string.stats_title))

        if (tallies.isEmpty()) Caption(stringResource(R.string.stats_empty)) else Tallies(tallies.map { (game, tally) -> wording.of(game) to tally })
    }
}
