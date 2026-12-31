package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import kotlin.random.Random
import kotlinx.coroutines.launch

const val DRAWN_TAG = "drawn"

/** What the app draws a game by, which a test can know beforehand. */
val LocalChance = staticCompositionLocalOf<Random> { Random }

/** Draws one of the [games] that [filter] shows at random, but none [leftOut], which are those unchecked under it. */
@Composable
fun Surprise(games: List<Game<*>>, filter: GameFilter, onFilter: (GameFilter) -> Unit, leftOut: Set<String>, onLeaveOut: (Game<*>, Boolean) -> Unit, onPick: (Game<*>) -> Unit, modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val close = { isOpen = false }

    FilledTonalButton(onClick = { isOpen = true }, modifier) { Text(stringResource(R.string.surprise), textAlign = TextAlign.Center) }

    if (isOpen) {
        OverAll(close) {
            Draw(games, filter, onFilter, leftOut, onLeaveOut, close) {
                close()
                onPick(it)
            }
        }
    }
}

@Composable
private fun Draw(
    games: List<Game<*>>,
    filter: GameFilter,
    onFilter: (GameFilter) -> Unit,
    leftOut: Set<String>,
    onLeaveOut: (Game<*>, Boolean) -> Unit,
    onClose: () -> Unit,
    onPick: (Game<*>) -> Unit,
) {
    val shown = remember(games, filter) { games.filter(filter::shows) }
    val pool = shown.filter { it.name !in leftOut }
    val chance = LocalChance.current
    var drawn by rememberSaveable { mutableStateOf(pool.randomOrNull(chance)?.name) }
    val game = pool.find { it.name == drawn }

    LaunchedEffect(pool) { if (game == null) drawn = pool.randomOrNull(chance)?.name }

    Page(
        stringResource(R.string.surprise),
        onClose,
        footer = {
            val view = LocalPageView.current
            val scope = rememberCoroutineScope()

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        drawn = pool.filter { it != game }.random(chance).name
                        scope.launch { view.scrollToStart() }
                    },
                    enabled = pool.size > 1,
                ) { Text(stringResource(R.string.surprise_again)) }
                Button(onClick = { game?.let(onPick) }, Modifier.weight(1f), enabled = game != null) {
                    Text(stringResource(R.string.vote_play, game?.let { LocalWording.current.of(it.name) }.orEmpty()), textAlign = TextAlign.Center)
                }
            }
        },
    ) {
        if (game != null) GameTile(game.name, playersOf(game), Modifier.testTag(DRAWN_TAG))
        Caption(stringResource(R.string.surprise_uncheck))
        CategoryTabs(shown, filter, onFilter, emptySet(), { it.name }, { it.category }, { it.isNiche }, GameCategory.CARDS, onCategory = {}) { each, modifier ->
            val isIn = each.name !in leftOut

            GameTile(each.name, playersOf(each), modifier, isIn, onTap = { onLeaveOut(each, isIn) })
        }
    }
}
