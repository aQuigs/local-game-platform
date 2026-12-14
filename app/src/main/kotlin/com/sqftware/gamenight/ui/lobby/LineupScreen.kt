package com.sqftware.gamenight.ui.lobby

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.LINEUP_SIZES
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.ui.Buttons
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.CategoryTabs
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.KeepScreenOn
import com.sqftware.gamenight.ui.ListTab
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.text
import com.sqftware.gamenight.ui.title

/** The host picks which of the [games] that take so many [seated] to play, in the order they are to be played, and what for. */
@Composable
fun LineupScreen(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    seated: Int,
    onCategory: (GameCategory) -> Unit,
    onStart: (List<Game<*>>, Prize) -> Unit,
    onBack: () -> Unit,
) {
    var names by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var prize by rememberSaveable { mutableStateOf(Prize.PLACES) }
    val picked = names.mapNotNull { name -> games.find { it.name == name } }

    val tile = @Composable { game: Game<*>, modifier: Modifier ->
        val place = names.indexOf(game.name) + 1
        val isPicked = place > 0

        CheckedTile(
            game.name,
            isPicked,
            modifier,
            badge = place,
            enabled = isPicked || names.size < LINEUP_SIZES.last && game.fits(seated),
        ) { names = if (it) names + game.name else names - game.name }
    }

    BackHandler(onBack = onBack)
    KeepScreenOn()

    Page(
        footer = {
            Text(stringResource(R.string.lineup_count, picked.size), style = MaterialTheme.typography.bodyLarge)
            Buttons(Modifier.fillMaxWidth(), Alignment.End) {
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
                // Someone may sit down while the games are picked
                Button(onClick = { onStart(picked, prize) }, enabled = picked.size in LINEUP_SIZES && picked.all { it.fits(seated) }) { Text(stringResource(R.string.lineup_start)) }
            }
        },
    ) {
        PageTitle(stringResource(R.string.lineup))
        Caption(stringResource(R.string.lineup_text, LINEUP_SIZES.first, LINEUP_SIZES.last))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.lineup_prize), style = MaterialTheme.typography.titleMedium)
            Choices("prize", Prize.entries, prize, title = { stringResource(it.title) }) { prize = it }
        }
        Caption(stringResource(prize.text))
        TooMany(games, seated)

        CategoryTabs(
            games,
            favorites,
            { it.name },
            { it.category },
            category,
            onCategory,
            front = ListTab(stringResource(R.string.lineup_tab), picked, none = stringResource(R.string.lineup_none), tile = tile),
            tile,
        )
    }
}
