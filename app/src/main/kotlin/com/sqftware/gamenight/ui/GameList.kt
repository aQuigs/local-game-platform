package com.sqftware.gamenight.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.canSeatMore
import com.sqftware.gamenight.table.seated
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.math.sign
import kotlinx.coroutines.launch

const val SEARCH_TAG = "search"

/** Those of the [games] that [filter] shows, to pick from under [CategoryTabs]. */
@Composable
fun GameList(
    games: List<Game<*>>,
    filter: GameFilter,
    onFilter: (GameFilter) -> Unit,
    favorites: Set<String>,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    onPick: (Game<*>) -> Unit,
    onFavorite: (Game<*>, Boolean) -> Unit,
) {
    val wording = LocalWording.current
    // What a star is for is said over the first game the list opens on alone
    val tipped = remember { games.firstOrNull { it.category == category }?.name }
    val tile: @Composable (Game<*>, Modifier) -> Unit = { game, modifier ->
        GameTile(game.name, playersOf(game), modifier, onTap = { onPick(game) }) {
            // Nearer the corner than a button's margin leaves it, or it would lie over the picture
            val corner = Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp)
            val star = @Composable { place: Modifier -> Star(wording.of(game.name), game.name in favorites, place) { onFavorite(game, it) } }

            if (game.name == tipped) OnceTip(STAR_TIP, stringResource(R.string.tip_star), corner) { star(Modifier) } else star(corner)
        }
    }

    CategoryTabs(remember(games, filter) { games.filter(filter::shows) }, filter, onFilter, favorites, { it.name }, { it.category }, { it.isNiche }, category, onCategory, tile = tile)
}

/** A search bar for the [query] among so [many] games, with the button for their [filters] at its end, which puts the keyboard away once the player says to search. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun GameSearch(query: TextFieldState, many: Int, filters: @Composable () -> Unit) {
    val focus = LocalFocusManager.current

    Surface(shape = SearchBarDefaults.inputFieldShape, color = SearchBarDefaults.colors().containerColor) {
        SearchBarDefaults.InputField(
            query,
            rememberSearchBarState(),
            onSearch = { focus.clearFocus() },
            Modifier.fillMaxWidth().testTag(SEARCH_TAG),
            placeholder = { Text(pluralStringResource(R.plurals.search_games, many, many)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
            trailingIcon = {
                Row {
                    if (query.text.isNotEmpty()) {
                        IconButton(onClick = query::clearText) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_clear)) }
                    }
                    filters()
                }
            },
        )
    }
}

private val GameCategory.title get() = when (this) {
    GameCategory.CARDS -> R.string.cards
    GameCategory.DICE -> R.string.dice
    GameCategory.TILES -> R.string.tiles
    GameCategory.BOARD -> R.string.board
    GameCategory.MARBLES -> R.string.marbles
    GameCategory.COORDINATION -> R.string.coordination
    GameCategory.WORDS -> R.string.words
    GameCategory.SOCIAL -> R.string.social
    GameCategory.SHOWS -> R.string.shows
    GameCategory.GAMBLING -> R.string.gambling
}

/** A tab [called] so, of a [category] unless it has games of any, with each of its [games] on a [tile], and its [niche] ones after them. With neither, it says [none]. */
class ListTab<T>(
    val called: String,
    val games: List<T>,
    val none: String = "",
    val category: GameCategory? = null,
    val niche: List<T> = emptyList(),
    val tile: @Composable (T, Modifier) -> Unit,
)

/**
 * A search bar over the [games], which are those that the [filter] in it shows, and under it a tab for each category there are games of,
 * after the [front] one if any and one of those named in [favorites] if any are, to tap or to swipe between, and a grid with a [tile] for each
 * game of the one that is open, with those of a category that are [isNiche] in one of their own under it. That is first [category], if there
 * are any, and [onCategory] is told of each one opened after it. Once something is searched for, the games whose names hold it are shown instead.
 */
@Composable
fun <T> CategoryTabs(
    games: List<T>,
    filter: GameFilter,
    onFilter: (GameFilter) -> Unit,
    favorites: Set<String>,
    nameOf: (T) -> String,
    categoryOf: (T) -> GameCategory,
    isNiche: (T) -> Boolean,
    category: GameCategory,
    onCategory: (GameCategory) -> Unit,
    front: ListTab<T>? = null,
    tile: @Composable (T, Modifier) -> Unit,
) {
    val categories = games.groupBy(categoryOf).entries.sortedBy { it.key }.map { (each, all) ->
        val (niche, known) = all.partition(isNiche)

        ListTab(stringResource(each.title), known, category = each, niche = niche, tile = tile)
    }
    val starred = games.filter { nameOf(it) in favorites }.takeIf { it.isNotEmpty() }?.let { ListTab(stringResource(R.string.favorites), it, tile = tile) }
    val tabs = listOfNotNull(front, starred) + categories
    val first = stringResource(category.title)
    var chosen by rememberSaveable { mutableStateOf(first) }
    // Anew with other categories, for the tab its player chose to be open again once a filter that left it no games is off
    val pager = key(categories.map { it.called }) {
        rememberPagerState(tabs.indexOfFirst { it.called == chosen }.takeIf { it >= 0 } ?: (tabs.size - categories.size)) { tabs.size }
    }
    val current by rememberUpdatedState(tabs)
    var opened by remember(pager) { mutableStateOf(tabs.getOrNull(pager.currentPage)?.called) }
    val view = LocalPageView.current
    var top by remember { mutableIntStateOf(0) }
    val query = rememberTextFieldState()
    val words by remember { derivedStateOf { query.text.trim().toString() } }
    val wording = LocalWording.current

    LaunchedEffect(pager) {
        // The pager also calls itself settled for a moment as a finger lets go, with the tab before still in view
        snapshotFlow { current.getOrNull(pager.settledPage).takeIf { pager.currentPageOffsetFraction == 0f } }.collect { tab ->
            if (tab != null && tab.called != opened) {
                opened = tab.called
                chosen = tab.called
                view.backTo(top)
                tab.category?.let(onCategory)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GameSearch(query, games.size) { FilterButton(filter, games.size, onFilter) }
        FiltersOn(filter, onFilter)

        // Everything while nothing is searched for
        val found = remember(games, words, wording) { games.filter { wording.of(nameOf(it)).contains(words, ignoreCase = true) } }

        when {
            found.isEmpty() -> Caption(stringResource(R.string.search_none))

            words.isNotEmpty() -> Grid(found, nameOf, tile)

            else -> key(pager) {
                Column(Modifier.onGloballyPositioned { top = view.topOf(it) }, Arrangement.spacedBy(8.dp)) {
                    if (tabs.size > 1) {
                        TabRow(tabs.map { it.called }, pager, Modifier.staysInView(top))
                    }

                    val heights = remember { mutableStateMapOf<Int, Int>() }

                    HorizontalPager(
                        pager,
                        Modifier.fillMaxWidth().keepingPlace(pager, heights),
                        pageSpacing = Gap,
                        verticalAlignment = Alignment.Top,
                        // It stays open as others come and go before it
                        key = { tabs[it].called },
                    ) { page ->
                        val tab = tabs[page]

                        // Where the tabs are out of view, it comes in from the side where it will be under them once it is open
                        Column(Modifier.offset { IntOffset(0, if (tab.called == opened) 0 else view.past(top)) }.onSizeChanged { heights[page] = it.height }, Arrangement.spacedBy(Gap)) {
                            if (tab.games.isNotEmpty()) Grid(tab.games, nameOf, tab.tile)

                            if (tab.niche.isNotEmpty()) {
                                Heading(stringResource(R.string.niche))
                                Grid(tab.niche, nameOf, tab.tile)
                            } else if (tab.games.isEmpty()) {
                                Caption(tab.none)
                            }
                        }
                    }
                }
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

/**
 * As tall as the page that is open, of these [heights], and on the way to another between the two. It is taller where the screen would otherwise
 * scroll back by itself, as from many games to a few. Swipes count in all of it that is in view, under the games too.
 */
@Composable
private fun Modifier.keepingPlace(pager: PagerState, heights: Map<Int, Int>): Modifier {
    val view = LocalPageView.current
    var top by remember { mutableIntStateOf(0) }
    // Derived, for a scroll to lay it out again only where that changes its height
    val height by remember(pager, view) {
        derivedStateOf {
            val toNext = pager.currentPageOffsetFraction
            val open = heights[pager.currentPage] ?: 0
            val next = heights[pager.currentPage + toNext.sign.toInt()] ?: open

            maxOf(lerp(open, next, toNext.absoluteValue), view.heightToStay(top))
        }
    }

    return onGloballyPositioned { top = view.topOf(it) }.layout { measurable, constraints ->
        // The pager cuts off what lies past its own height, as a page that comes in far down does once the taller one before it is gone
        val pages = measurable.measure(constraints.copy(minHeight = maxOf(height, view.height)))

        layout(pages.width, height) { pages.place(0, 0) }
    }
}

private val Gap = 8.dp

/** As many [tile]s side by side as leave each wide enough for the longest word in a game's name. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun <T> Grid(games: List<T>, nameOf: (T) -> String, tile: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints {
        val density = LocalDensity.current
        val narrowest = with(density) { MaterialTheme.typography.titleSmall.fontSize.toDp() * 7 }.coerceAtLeast(96.dp)
        val columns = ((maxWidth + Gap) / (narrowest + Gap)).toInt().coerceAtLeast(1)
        // In whole pixels, to which a gap is rounded up, or there could be no room for the last
        val width = with(density) { ((constraints.maxWidth - ceil(Gap.toPx()).toInt() * (columns - 1)) / columns).toDp() }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap), verticalArrangement = Arrangement.spacedBy(Gap), maxItemsInEachRow = columns) {
            for (game in games) {
                key(nameOf(game)) { tile(game, Modifier.width(width).fillMaxRowHeight()) }
            }
        }
    }
}

private val pictures by lazy { picturesIn(GamePictures.svg) }

/** The picture of the game called [game]. Another version of the app may have games that this one has none of. */
@Composable
fun GamePicture(game: String, modifier: Modifier) = Box(modifier.alpha(LocalContentColor.current.alpha)) {
    pictures[GamePictures.symbolOf(game)]?.let { Picture(it, Modifier.fillMaxSize()) }
}

private const val STAR_TIP = "tip.star"

@Composable
private fun Star(game: String, isFavorite: Boolean, modifier: Modifier, onFavorite: (Boolean) -> Unit) {
    IconToggleButton(isFavorite, onFavorite, modifier) {
        Icon(painterResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_outline), stringResource(R.string.home_favorite, game), Modifier.size(20.dp))
    }
}

/** What the button that begins [game] says. */
@Composable
fun startOf(game: Game<*>) = stringResource(if (game.deals) R.string.deal else R.string.start)

/** How many play [game] at a table, with a star after the most it is meant for where the host may seat more but does not, as [seatsMore] says. */
@Composable
fun playersOf(game: Game<*>, seatsMore: Boolean = false): String {
    val seated = game.seated(seatsMore)

    return if (seated.last < game.players.last) pluralStringResource(R.plurals.home_players_more, seated.last, seated.first, seated.last) else playersOf(seated)
}

@Composable
fun playersOf(range: IntRange) =
    if (range.first == range.last) pluralStringResource(R.plurals.home_players_just, range.last, range.last) else pluralStringResource(R.plurals.home_players, range.last, range.first, range.last)
