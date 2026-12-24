package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.isFor
import kotlinx.coroutines.launch

const val DRAWN_TAG = "drawn"

/** Draws one of the [games] for so many [playing] at random, but none [leftOut], which are those unchecked under it. */
@Composable
fun Surprise(games: List<Game<*>>, playing: Int?, onPlaying: (Int?) -> Unit, leftOut: Set<String>, onLeaveOut: (Game<*>, Boolean) -> Unit, onPick: (Game<*>) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val close = { isOpen = false }

    FilledTonalButton(onClick = { isOpen = true }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.surprise)) }

    if (isOpen) {
        OverAll(close) {
            Draw(games, playing, onPlaying, leftOut, onLeaveOut, close) {
                close()
                onPick(it)
            }
        }
    }
}

@Composable
private fun Draw(
    games: List<Game<*>>,
    playing: Int?,
    onPlaying: (Int?) -> Unit,
    leftOut: Set<String>,
    onLeaveOut: (Game<*>, Boolean) -> Unit,
    onClose: () -> Unit,
    onPick: (Game<*>) -> Unit,
) {
    val shown = remember(games, playing) { games.filter { it.isFor(playing) } }
    val pool = shown.filter { it.name !in leftOut }
    var drawn by rememberSaveable { mutableStateOf(pool.randomOrNull()?.name) }
    val game = pool.find { it.name == drawn }

    LaunchedEffect(pool) { if (game == null) drawn = pool.randomOrNull()?.name }

    Page(
        stringResource(R.string.surprise),
        onClose,
        footer = {
            val view = LocalPageView.current
            val scope = rememberCoroutineScope()

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = {
                        drawn = pool.filter { it != game }.random().name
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
        if (game != null) Card(Modifier.testTag(DRAWN_TAG)) { GameFace(game.name, playersOf(game.players)) {} }
        PlayersFilter(playing, onPlaying)
        Caption(stringResource(R.string.surprise_uncheck))
        CategoryTabs(shown, emptySet(), { it.name }, { it.category }, { it.isNiche }, GameCategory.CARDS, onCategory = {}) { each, modifier ->
            val isIn = each.name !in leftOut

            Card(modifier.checkable(isIn, MaterialTheme.shapes.medium) { onLeaveOut(each, !it) }) {
                GameFace(each.name, playersOf(each.players)) { Checkbox(isIn, onCheckedChange = null, Modifier.align(Alignment.TopEnd).padding(6.dp)) }
            }
        }
    }
}
