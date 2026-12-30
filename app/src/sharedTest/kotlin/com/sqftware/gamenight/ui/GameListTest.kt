package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.filterBy
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.scrollIntoView
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.takeOff
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameListTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<GameCategory>()
    private var category by mutableStateOf(GameCategory.CARDS)
    private var favorites by mutableStateOf(emptySet<String>())
    private var filter by mutableStateOf(GameFilter())

    /** The category opened is kept, as the app keeps it. */
    private fun showFrom(from: GameCategory, width: Dp = Dp.Unspecified) {
        category = from
        compose.show {
            Box(Modifier.width(width)) {
                Page("Games") {
                    Spacer(Modifier.height(200.dp))
                    GameList(
                        Catalog,
                        filter,
                        onFilter = { filter = it },
                        favorites,
                        category,
                        onCategory = {
                            opened += it
                            category = it
                        },
                        onPick = {},
                        onFavorite = { game, starred -> favorites = if (starred) favorites + game.name else favorites - game.name },
                    )
                }
            }
        }
    }

    private fun search(words: String) = compose.onNodeWithTag(SEARCH_TAG).performTextReplacement(words)

    private fun tab(category: GameCategory) = compose.onNodeWithText(category.name.lowercase().replaceFirstChar(Char::uppercase))

    private fun swipe(from: Float, to: Float, down: Float = 0.5f) = compose.onRoot().performTouchInput { swipe(percentOffset(from, down), percentOffset(to, down)) }

    /** Each tile draws its game's picture, and one that Android cannot read crashes the app as its tab opens. */
    @Test
    fun everyGameIsShownUnderItsTab() {
        showFrom(GameCategory.CARDS)

        for ((category, games) in Catalog.groupBy { it.category }) {
            tab(category).performScrollTo().performClick()
            for (game in games) {
                compose.onNodeWithText(game.name).assertExists()
            }
        }
    }

    @Test
    fun theGamesFewKnowComeAfterAllTheOthersOfTheirCategory() {
        showFrom(GameCategory.CARDS)
        val top = { words: String -> compose.onNodeWithText(words).getUnclippedBoundsInRoot().top }

        assertTrue(top("Bridge") < top("War"))
        assertTrue(top("War") < top("Extra games for nerds"))
        assertTrue(top("Extra games for nerds") < top("Kickback"))

        tab(GameCategory.DICE).performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Extra games for nerds").assertIsNotDisplayed()
    }

    /** On a phone too narrow for them all, or nothing would tell of the rest. */
    @Test
    fun theTabsOnEitherSideOfTheOpenOneAreInView() {
        showFrom(GameCategory.CARDS, NARROW)

        for (category in GameCategory.entries) {
            tab(category).performScrollTo().performClick()
            for (beside in GameCategory.entries.filter { abs(it.ordinal - category.ordinal) <= 1 }) {
                val words = tab(beside).getUnclippedBoundsInRoot()

                assertTrue("$beside beside $category: $words", words.left >= MARGIN && words.right <= NARROW - MARGIN)
            }
        }
    }

    @Test
    fun aSwipeToFewerGamesMovesNothingAboveThem() {
        showFrom(GameCategory.CARDS)
        val start = tab(GameCategory.CARDS).getUnclippedBoundsInRoot().top

        compose.onRoot().performTouchInput { swipe(percentOffset(0.5f, 0.7f), percentOffset(0.5f, 0.6f), durationMillis = 1000) }
        val place = tab(GameCategory.CARDS).getUnclippedBoundsInRoot().top
        assertTrue("scrolled from $start, with the tabs in view: $place", place > 50.dp && place < start - 20.dp)

        swipe(from = 0.8f, to = 0.2f)

        tab(GameCategory.DICE).assertIsSelected()
        assertEquals(place, tab(GameCategory.CARDS).getUnclippedBoundsInRoot().top)
    }

    @Test
    fun aSwipeOpensTheNextCategoryAtItsTop() {
        showFrom(GameCategory.CARDS)

        compose.onNodeWithText("War").scrollIntoView().assertIsDisplayed()
        swipe(from = 0.8f, to = 0.2f)

        tab(GameCategory.DICE).assertIsDisplayed().assertIsSelected()
        assertTrue("the tabs are first in view", tab(GameCategory.DICE).getUnclippedBoundsInRoot().top - compose.onNodeWithText("Games").getUnclippedBoundsInRoot().bottom < 100.dp)
        compose.onNodeWithText("Bunco").assertIsDisplayed()

        // Under the few games there are
        swipe(from = 0.8f, to = 0.2f, down = 0.9f)

        tab(GameCategory.TILES).assertIsSelected()

        swipe(from = 0.2f, to = 0.8f)

        tab(GameCategory.DICE).assertIsSelected()
        assertEquals(listOf(GameCategory.DICE, GameCategory.TILES, GameCategory.DICE), opened)
    }

    /** Or the screen would flash, with the first games of the one left, or without those of the one coming. */
    private fun fromFarDownCardsBothShowAllTheWay(toDice: () -> Unit) {
        showFrom(GameCategory.CARDS)
        val going = compose.onNodeWithText("War").scrollIntoView()
        val coming = compose.onNodeWithText("Shut the Box")
        val place = going.getUnclippedBoundsInRoot().top
        var isIn = false

        compose.mainClock.autoAdvance = false
        toDice()
        repeat(60) {
            compose.mainClock.advanceTimeByFrame()
            if (going.isDisplayed()) assertEquals(place, going.getUnclippedBoundsInRoot().top)
            if (isIn) coming.assertIsDisplayed()
            isIn = coming.isDisplayed()
        }

        assertTrue(isIn)
        tab(GameCategory.DICE).assertIsSelected()
    }

    @Test
    fun aSwipeFromFarDownACategoryShowsBothAllTheWay() = fromFarDownCardsBothShowAllTheWay { swipe(from = 0.8f, to = 0.2f) }

    @Test
    fun aTapOnATabFromFarDownACategoryShowsBothAllTheWay() = fromFarDownCardsBothShowAllTheWay { tab(GameCategory.DICE).performClick() }

    @Test
    fun theTabsStayInReachHoweverFarTheGamesAreScrolled() {
        showFrom(GameCategory.CARDS)

        compose.onNodeWithText("War").scrollIntoView()
        tab(GameCategory.DICE).assertIsDisplayed().performClick().assertIsSelected()

        assertTrue("the games start under the tabs", compose.onNodeWithText("Bunco").getUnclippedBoundsInRoot().top >= tab(GameCategory.DICE).getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun aSearchFindsGamesOfEveryCategoryUntilItIsClearedBackToTheTabThatWasOpen() {
        showFrom(GameCategory.CARDS)
        tab(GameCategory.DICE).performScrollTo().performClick()

        search("whist")
        compose.onNodeWithText("Classic Whist").assertIsDisplayed()
        compose.onNodeWithText("German Whist").assertIsDisplayed()
        compose.onNodeWithText("Hearts").assertDoesNotExist()
        tab(GameCategory.DICE).assertDoesNotExist()
        compose.onNodeWithContentDescription("Favorite German Whist").performClick()

        search("zz")
        compose.onNodeWithText("No games match.").assertExists()

        compose.onNodeWithContentDescription("Clear search").performClick()
        tab(GameCategory.DICE).assertIsSelected()
        compose.onNodeWithText("Bunco").assertExists()
        compose.onNodeWithText("Favorites").assertExists()
    }

    @Test
    fun whatTheGamesAreNarrowedByIsShownUntilItIsTouched() {
        showFrom(GameCategory.CARDS)

        compose.filterBy("4", "Easy", "Moderate", "Long")
        assertEquals(GameFilter(4, setOf(Difficulty.EASY, Difficulty.MODERATE), setOf(Length.LONG)), filter)
        compose.onNodeWithText("Canasta").assertExists()
        compose.onNodeWithText("Bridge").assertDoesNotExist()
        compose.onNodeWithText("Hearts").assertDoesNotExist()

        compose.takeOff("Easy, Moderate")
        compose.onNodeWithText("Bridge").assertExists()
        compose.takeOff("Long")
        compose.takeOff("4 players")
        assertEquals(GameFilter(), filter)
        compose.onNodeWithText("Pinochle").assertExists()
    }

    @Test
    fun aCategoryThatAFilterLeavesNoGamesIsOpenAgainWithoutIt() {
        showFrom(GameCategory.CARDS)
        tab(GameCategory.DICE).performClick()

        compose.filterBy("Hard")
        tab(GameCategory.DICE).assertDoesNotExist()
        tab(GameCategory.CARDS).assertIsSelected()

        compose.takeOff("Hard")
        tab(GameCategory.DICE).assertIsSelected()
        assertEquals(listOf(GameCategory.DICE), opened)
    }

    @Test
    fun aFilterThatLeavesNothingSaysSoAndCanBeCleared() {
        showFrom(GameCategory.CARDS)

        compose.filterBy("1", "Hard", "Short")
        compose.onNodeWithText("No games match.").assertExists()

        compose.filterBy("Clear")
        compose.onNodeWithText("Hearts").assertExists()
    }

    @Test
    fun starredGamesHaveATabOfTheirOwnWhileThereAreAny() {
        showFrom(GameCategory.CARDS)
        compose.onNodeWithText("Favorites").assertDoesNotExist()

        compose.onNodeWithContentDescription("Favorite German Whist").scrollIntoView().performClick()
        compose.onNodeWithText("Favorites").scrollIntoView().performClick().assertIsSelected()
        compose.onNodeWithText("German Whist").assertIsDisplayed()
        compose.onNodeWithText("Hearts").assertDoesNotExist()

        compose.onNodeWithContentDescription("Favorite German Whist").scrollIntoView().performClick()
        compose.onNodeWithText("Favorites").assertDoesNotExist()
    }

    private companion object {
        val NARROW = 360.dp
        val MARGIN = 16.dp
    }
}
