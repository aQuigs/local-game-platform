package com.sqftware.gamenight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.filterBy
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.cribbage.Cribbage
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.scrollIntoView
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SurpriseTest {
    @get:Rule
    val compose = createComposeRule()

    private var games by mutableStateOf(listOf<Game<*>>(Hearts, Cribbage, War))
    private var filter by mutableStateOf(GameFilter())
    private var leftOut by mutableStateOf(emptySet<String>())
    private val picked = mutableListOf<Game<*>>()

    private fun drawn() = games.single { compose.shows(hasTestTag(DRAWN_TAG) and hasText(it.name)) }

    private fun toggle(game: Game<*>) = compose.onNode(hasText(game.name) and isToggleable()).scrollIntoView().performClick()

    @Before
    fun open() {
        compose.show {
            Page("Games") {
                Surprise(games, filter, { filter = it }, leftOut, { game, isOut -> leftOut = if (isOut) leftOut + game.name else leftOut - game.name }, onPick = { picked += it })
            }
        }
        compose.tap("Surprise me")
    }

    @Test
    fun anotherGameIsDrawnEachTimeAndTheOneShownIsPlayed() {
        repeat(5) {
            val before = drawn()
            compose.tap("Draw again")
            assertNotEquals(before, drawn())
        }

        val last = drawn()
        compose.tap("Play ${last.name}")

        assertEquals(listOf(last), picked)
    }

    @Test
    fun theGameDrawnAgainIsInViewFromFarDownTheList() {
        val drawnGame = compose.onNodeWithTag(DRAWN_TAG)

        compose.change { games = Catalog }
        toggle(Catalog.last { it.category == GameCategory.CARDS && !it.isNiche })
        drawnGame.assertIsNotDisplayed()

        compose.tap("Draw again")

        drawnGame.assertIsDisplayed()
    }

    @Test
    fun onlyGamesTheFilterShowsThatAreCheckedAreDrawn() {
        compose.filterBy("2")
        toggle(War)

        assertEquals(Cribbage, drawn())
        compose.onNodeWithText("Draw again").assertIsNotEnabled()
    }

    @Test
    fun nothingIsDrawnWithEveryGameUncheckedUntilOneIsCheckedAgain() {
        games.forEach { toggle(it) }
        compose.onNodeWithText("Play ").assertIsNotEnabled()

        toggle(War)

        assertEquals(War, drawn())
    }
}
