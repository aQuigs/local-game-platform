package com.sqftware.gamenight.ui

import androidx.compose.foundation.gestures.Orientation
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import kotlin.math.absoluteValue
import kotlin.math.sign
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** The [games] to pick from, under [CategoryTabs]. One for which [canPick] is false is grayed out. */
@Composable
fun GameList(
    games: List<Game<*>>,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
    canPick: (Game<*>) -> Boolean = { true },
) {
    CategoryTabs(games, favorites, { it.name }, { it.category }, category, onCategory) { game, modifier ->
        Card(onClick = { onPick(game) }, modifier, enabled = canPick(game)) {
            GameFace(game.name, playersOf(game.players)) {
                Star(LocalWording.current.of(game.name), game.name in favorites, Modifier.align(Alignment.TopEnd)) { onFavorite(game, it) }
            }
        }
    }
}

private val GameCategory.title get() = when (this) {
    GameCategory.CARDS -> R.string.cards
    GameCategory.DICE -> R.string.dice
    GameCategory.TILES -> R.string.tiles
    GameCategory.BOARD -> R.string.board
    GameCategory.WORDS -> R.string.words
    GameCategory.SOCIAL -> R.string.social
    GameCategory.SHOWS -> R.string.shows
}

/** A tab [called] so, of a [category] unless it has games of any. Its [starred] games come first, over a line, each on a [tile]. With no games at all, it says [none]. */
class ListTab<T>(val called: String, val games: List<T>, val starred: List<T> = emptyList(), val none: String = "", val category: GameCategory? = null, val tile: @Composable (T, Modifier) -> Unit)

/**
 * A tab for each category there are [games] of, after the [front] one if any, to tap or to swipe between, and a grid with a [tile] for each game
 * of the one that is open. That is first [category], if there are any, and [onCategory] is told of each one opened after it. Those named in [favorites]
 * come first in a category.
 */
@Composable
fun <T> CategoryTabs(
    games: List<T>,
    favorites: Set<String>,
    nameOf: (T) -> String,
    categoryOf: (T) -> GameCategory,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    front: ListTab<T>? = null,
    tile: @Composable (T, Modifier) -> Unit,
) {
    val categories = games.groupBy(categoryOf).toSortedMap().map { (each, all) ->
        val (starred, others) = all.partition { nameOf(it) in favorites }

        ListTab(stringResource(each.title), others, starred, category = each, tile = tile)
    }
    val tabs = if (categories.size > 1) listOfNotNull(front) + categories else categories
    val pager = rememberPagerState(tabs.indexOfFirst { it.category == category }.takeIf { it >= 0 } ?: (tabs.size - categories.size)) { tabs.size }
    val top = remember { BringIntoViewRequester() }
    // Over the tabs, which would fade at the edge of the page
    val clear = with(LocalDensity.current) { Rect(0f, -Fade.toPx(), 1f, 0f) }
    val current by rememberUpdatedState(tabs)

    LaunchedEffect(pager) {
        snapshotFlow { current.getOrNull(pager.settledPage)?.category }.drop(1).collect {
            it?.let(onCategory)
            // Swiped from far down another, it would open in its middle
            top.bringIntoView(clear)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tabs.size > 1) {
            TabRow(tabs.map { it.called }, pager, Modifier.bringIntoViewRequester(top))
        }

        val heights = remember { mutableMapOf<Int, Int>() }

        HorizontalPager(
            pager,
            // For a swipe under a few games to count too
            Modifier.fillMaxWidth().fillingPage().asTallAsOpen(pager, heights),
            pageSpacing = Gap,
            verticalAlignment = Alignment.Top,
            // It stays open as others come and go before it
            key = { tabs[it].called },
        ) { page ->
            val tab = tabs[page]

            Box(Modifier.onSizeChanged { heights[page] = it.height }) {
                if (tab.starred.isEmpty() && tab.games.isEmpty()) Caption(tab.none) else Grid(tab.starred, tab.games, nameOf, tab.tile)
            }
        }
    }
}

/** The tabs of a [pager], each by what it is [called]. It keeps the open one in its middle, with those on either side in view. */
@Composable
private fun TabRow(called: List<String>, pager: PagerState, modifier: Modifier) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    Box(modifier) {
        PrimaryScrollableTabRow(
            pager.targetPage,
            Modifier.fadingEdges(scroll, Orientation.Horizontal),
            scroll,
            containerColor = Color.Transparent,
            edgePadding = 0.dp,
            minTabWidth = 0.dp,
            indicator = { TabRowDefaults.PrimaryIndicator(Modifier.tabIndicatorOffset(pager.targetPage), width = Dp.Unspecified) },
        ) {
            called.forEachIndexed { page, words ->
                Tab(page == pager.targetPage, onClick = { scope.launch { pager.animateScrollToPage(page) } }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
                    // Closer than tabs are by themselves, for most of them to fit across a phone
                    Text(words, Modifier.padding(horizontal = 8.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium, softWrap = false)
                }
            }
        }

        if (scroll.canScrollBackward) MoreTabs(Modifier.align(Alignment.CenterStart).scale(-1f, 1f))
        if (scroll.canScrollForward) MoreTabs(Modifier.align(Alignment.CenterEnd))
    }
}

/** There are more of them past this edge of the row. A touch goes through to the one under it. */
@Composable
private fun MoreTabs(modifier: Modifier) = Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)

/** As tall as the page that is open, of these [heights], and on the way to another between the two, rather than as tall as the taller until it is there. */
private fun Modifier.asTallAsOpen(pager: PagerState, heights: Map<Int, Int>) = layout { measurable, constraints ->
    val pages = measurable.measure(constraints)
    val toNext = pager.currentPageOffsetFraction
    val open = heights[pager.currentPage] ?: 0
    val next = heights[pager.currentPage + toNext.sign.toInt()] ?: open

    layout(pages.width, constraints.constrainHeight(lerp(open, next, toNext.absoluteValue))) { pages.place(0, 0) }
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
