package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Game

/** The [games] to pick from, those named in [favorites] first. One for which [canPick] is false is grayed out. */
@Composable
fun GameList(games: List<Game<*>>, favorites: Set<String>, onPick: (Game<*>) -> Unit, onFavorite: (Game<*>, Boolean) -> Unit, canPick: (Game<*>) -> Boolean = { true }) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (game in games.sortedByDescending { it.name in favorites }) {
            key(game.name) {
                val name = LocalWording.current.of(game.name)

                Pick(name, playersOf(game.players), onPick = { onPick(game) }, enabled = canPick(game)) {
                    Star(name, game.name in favorites) { onFavorite(game, it) }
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
