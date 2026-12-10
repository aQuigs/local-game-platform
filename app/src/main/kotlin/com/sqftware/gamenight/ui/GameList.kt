package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.pieces.look

/** The [games] to pick from, under [MediumTabs]. One for which [canPick] is false is grayed out. */
@Composable
fun GameList(
    games: List<Game<*>>,
    favorites: Set<String>,
    medium: PieceKind,
    onMedium: (PieceKind) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    canPick: (Game<*>) -> Boolean = { true },
) {
    MediumTabs(games, favorites, { it.name }, { it.medium }, medium, onMedium) { game ->
        val name = LocalWording.current.of(game.name)

        Pick(name, playersOf(game.players), onPick = { onPick(game) }, enabled = canPick(game)) {
            Star(name, game.name in favorites) { onFavorite(game, it) }
        }
    }
}

/** A tab for each medium there are [games] of, and a [row] for each game of the one that is open: [medium], if there are any. Those named in [favorites] come first. */
@Composable
fun <T> MediumTabs(
    games: List<T>,
    favorites: Set<String>,
    nameOf: (T) -> String,
    mediumOf: (T) -> PieceKind,
    medium: PieceKind,
    onMedium: (PieceKind) -> Unit,
    row: @Composable (T) -> Unit,
) {
    val tabs = games.map(mediumOf).distinct().sorted()
    val open = medium.takeIf { it in tabs } ?: tabs.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tabs.size > 1) {
            PrimaryScrollableTabRow(tabs.indexOf(open), containerColor = Color.Transparent, edgePadding = 0.dp, minTabWidth = 0.dp) {
                for (tab in tabs) {
                    Tab(
                        tab == open,
                        onClick = { onMedium(tab) },
                        text = { Text(stringResource(tab.look.called), style = MaterialTheme.typography.titleMedium, softWrap = false) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        for (game in games.filter { mediumOf(it) == open }.sortedByDescending { nameOf(it) in favorites }) {
            key(nameOf(game)) { row(game) }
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
