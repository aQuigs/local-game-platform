package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.pieces.look

/** The [games] to pick from, as [GamesByMedium] lists them. One for which [canPick] is false is grayed out. */
@Composable
fun GameList(games: List<Game<*>>, favorites: Set<String>, onPick: (Game<*>) -> Unit, onFavorite: (Game<*>, Boolean) -> Unit, canPick: (Game<*>) -> Boolean = { true }) {
    GamesByMedium(games, favorites, { it.name }, { it.medium }) { game ->
        val name = LocalWording.current.of(game.name)

        Pick(name, playersOf(game.players), onPick = { onPick(game) }, enabled = canPick(game)) {
            Star(name, game.name in favorites) { onFavorite(game, it) }
        }
    }
}

/** A [row] for each of [games], in a section for each medium, where those named in [favorites] come first. */
@Composable
fun <T> GamesByMedium(games: List<T>, favorites: Set<String>, nameOf: (T) -> String, mediumOf: (T) -> PieceKind, row: @Composable (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        for ((medium, section) in games.groupBy(mediumOf).toSortedMap()) {
            key(medium) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(medium.look.called),
                        Modifier.semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.titleMedium,
                    )

                    for (game in section.sortedByDescending { nameOf(it) in favorites }) {
                        key(nameOf(game)) { row(game) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Star(game: String, isFavorite: Boolean, onFavorite: (Boolean) -> Unit) {
    IconToggleButton(isFavorite, onFavorite) {
        Icon(painterResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline), stringResource(R.string.home_favorite, game))
    }
}

@Composable
private fun playersOf(range: IntRange) =
    if (range.first == range.last) pluralStringResource(R.plurals.home_players_just, range.last, range.last) else pluralStringResource(R.plurals.home_players, range.last, range.first, range.last)
