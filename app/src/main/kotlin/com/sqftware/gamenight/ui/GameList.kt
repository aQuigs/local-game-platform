package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.catalog.GamePictures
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
    MediumTabs(games, favorites, { it.name }, { it.medium }, medium, onMedium) { game, modifier ->
        Card(onClick = { onPick(game) }, modifier, enabled = canPick(game)) {
            GameFace(game.name, playersOf(game.players)) {
                Star(LocalWording.current.of(game.name), game.name in favorites, Modifier.align(Alignment.TopEnd)) { onFavorite(game, it) }
            }
        }
    }
}

/** A tab before those of the media, with [games] of any medium. */
class FrontTab<T>(val called: String, val games: List<T>, val isOpen: Boolean, val onOpen: () -> Unit)

/**
 * A tab for each medium there are [games] of, after the [front] one if any, and a grid with a [tile] for each game of the one that is open: [medium], if there are any.
 * Those named in [favorites] come first in a medium, over a line.
 */
@Composable
fun <T> MediumTabs(
    games: List<T>,
    favorites: Set<String>,
    nameOf: (T) -> String,
    mediumOf: (T) -> PieceKind,
    medium: PieceKind,
    onMedium: (PieceKind) -> Unit,
    front: FrontTab<T>? = null,
    tile: @Composable (T, Modifier) -> Unit,
) {
    val tabs = games.map(mediumOf).distinct().sorted()
    val open = if (front?.isOpen == true) null else medium.takeIf { it in tabs } ?: tabs.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tabs.size > 1) {
            val selected = tabs.indexOf(open) + if (front == null) 0 else 1

            PrimaryScrollableTabRow(
                selected,
                containerColor = Color.Transparent,
                edgePadding = 0.dp,
                minTabWidth = 0.dp,
                indicator = { TabRowDefaults.PrimaryIndicator(Modifier.tabIndicatorOffset(selected), width = Dp.Unspecified) },
            ) {
                front?.let { CloseTab(it.called, it.isOpen, it.onOpen) }
                for (tab in tabs) {
                    CloseTab(stringResource(tab.look.called), tab == open) { onMedium(tab) }
                }
            }
        }

        val (first, others) = if (front?.isOpen == true) Pair(emptyList(), front.games) else games.filter { mediumOf(it) == open }.partition { nameOf(it) in favorites }

        Grid(first, others, nameOf, tile)
    }
}

/** Closer to the next than tabs are by themselves, for those of all media to fit across a phone. */
@Composable
private fun CloseTab(called: String, isOpen: Boolean, onOpen: () -> Unit) {
    Tab(isOpen, onOpen, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
        Text(called, Modifier.padding(horizontal = 8.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium, softWrap = false)
    }
}

private val Gap = 8.dp

/** As many [tile]s side by side as leave each wide enough for the longest word in a game's name, with a line between the [first] and the [others]. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun <T> Grid(first: List<T>, others: List<T>, nameOf: (T) -> String, tile: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints {
        val density = LocalDensity.current
        val narrowest = with(density) { MaterialTheme.typography.titleSmall.fontSize.toDp() * 7 }.coerceAtLeast(96.dp)
        val columns = ((maxWidth + Gap) / (narrowest + Gap)).toInt().coerceAtLeast(1)
        // In whole pixels, or rounding could leave no room for the last
        val width = with(density) { ((constraints.maxWidth - Gap.roundToPx() * (columns - 1)) / columns).toDp() }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap), verticalArrangement = Arrangement.spacedBy(Gap), maxItemsInEachRow = columns) {
            // In one loop, so that a game starred or not any more keeps the focus as it moves
            (first + others).forEachIndexed { position, game ->
                if (position == first.size && position > 0) {
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                }
                key(nameOf(game)) { tile(game, Modifier.width(width).fillMaxRowHeight()) }
            }
        }
    }
}

private val pictures by lazy { picturesIn(GamePictures.svg) }

/** What shows on the tile of the game called [game]: its picture, and under that its name and no more than [detailLines] of [detail]. What else is on it lies [over] them. */
@Composable
fun GameFace(game: String, detail: String, detailLines: Int = 1, over: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(start = 2.dp, top = 20.dp, end = 2.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Another version of the app may have games that this one has no picture of
            Box(Modifier.size(56.dp).alpha(LocalContentColor.current.alpha)) {
                pictures[GamePictures.symbolOf(game)]?.let { Picture(it, Modifier.fillMaxSize()) }
            }
            Spacer(Modifier.height(6.dp))
            Text(LocalWording.current.of(game), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = detailLines, overflow = TextOverflow.Ellipsis)
        }
        over()
    }
}

@Composable
private fun Star(game: String, isFavorite: Boolean, modifier: Modifier, onFavorite: (Boolean) -> Unit) {
    // Nearer the corner than a button's margin leaves it, or it would lie over the picture
    IconToggleButton(isFavorite, onFavorite, modifier.offset(8.dp, (-8).dp)) {
        Icon(painterResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline), stringResource(R.string.home_favorite, game), Modifier.size(20.dp))
    }
}

@Composable
private fun playersOf(range: IntRange) =
    if (range.first == range.last) pluralStringResource(R.plurals.home_players_just, range.last, range.last) else pluralStringResource(R.plurals.home_players, range.last, range.first, range.last)
