package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.scrollIntoView
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.GameCategory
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

    private fun showFrom(category: GameCategory, width: Dp = Dp.Unspecified) = compose.show {
        Box(Modifier.width(width)) {
            Page {
                Spacer(Modifier.height(200.dp))
                GameList(Catalog, emptySet(), category, onCategory = { opened += it }, onPick = {}, onFavorite = { _, _ -> })
            }
        }
    }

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

        compose.onNodeWithText("Uno").scrollIntoView().assertIsDisplayed()
        swipe(from = 0.8f, to = 0.2f)

        tab(GameCategory.DICE).assertIsDisplayed().assertIsSelected()
        assertTrue("the tabs are first in view", tab(GameCategory.DICE).getUnclippedBoundsInRoot().top < 100.dp)
        compose.onNodeWithText("Yahtzee").assertIsDisplayed()

        // Under the few games there are
        swipe(from = 0.8f, to = 0.2f, down = 0.9f)

        tab(GameCategory.TILES).assertIsSelected()

        swipe(from = 0.2f, to = 0.8f)

        tab(GameCategory.DICE).assertIsSelected()
        assertEquals(listOf(GameCategory.DICE, GameCategory.TILES, GameCategory.DICE), opened)
    }

    private companion object {
        val NARROW = 320.dp
        val MARGIN = 16.dp
    }
}
