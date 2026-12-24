package com.sqftware.gamenight.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.checkers.Checkers
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OverviewTest {
    @get:Rule
    val compose = createComposeRule()

    private val picked = mutableListOf<Game<*>>()

    @Test
    fun holdingAGamePopsUpWhatItIsAndPicksNothing() {
        compose.show { Page("Games") { GameList(listOf(Checkers), emptySet(), GameCategory.BOARD, {}, { picked += it }, { _, _ -> }) } }
        // Held still, as the few moves would otherwise play over and over while the test waits
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText(Checkers.name).performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText(Checkers.overview).assertIsDisplayed()
        compose.onNodeWithContentDescription("A few moves of the game").assertIsDisplayed()

        compose.onNodeWithText("Close").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText(Checkers.overview).assertDoesNotExist()
        assertEquals(emptyList<Game<*>>(), picked)

        compose.onNodeWithText(Checkers.name).performClick()
        assertEquals(listOf<Game<*>>(Checkers), picked)
    }
}
