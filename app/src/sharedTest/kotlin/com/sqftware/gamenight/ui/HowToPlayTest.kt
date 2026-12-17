package com.sqftware.gamenight.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.ui.table.LocalHeard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HowToPlayTest {
    @get:Rule
    val compose = createComposeRule()

    private val picture = "The table just after the deal"

    @Test
    fun howToPlayOpensWithAPictureOfTheDealtTableThatNothingTouches() {
        val heard = mutableListOf<Heard>()
        var closed = false
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }, LocalExample provides { Hearts.example(Rules.DEFAULT) }) { HowToPlay("Hearts", Hearts.guide(Rules.DEFAULT)) { closed = true } }
        }

        compose.onNodeWithText("Hearts").assertIsDisplayed()
        compose.waitUntil { compose.onAllNodesWithContentDescription(picture).fetchSemanticsNodes().isNotEmpty() }
        // Where the hand is, which a tap at the table would shake
        compose.onNodeWithContentDescription(picture).assertIsDisplayed().assertHasNoClickAction().performTouchInput { click(bottomCenter.copy(y = bottom - height / 10)) }

        compose.onNodeWithContentDescription(picture).assertIsDisplayed()
        assertEquals(emptyList<Heard>() to false, heard to closed)
    }
}
