package com.sqftware.gamenight

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.device.Preferences
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.table.pileTag
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

/** The app as it is launched, for what only the real activity can show. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    /** Before the app is launched, so that it does not stop to ask. */
    @get:Rule(order = 0)
    val named = object : ExternalResource() {
        private val saved = Preferences(ApplicationProvider.getApplicationContext(), "player")

        override fun before() {
            saved["name"] = "Ann"
        }

        override fun after() {
            saved["name"] = null
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun aGameUnderWayIsStillThereAfterTheScreenIsRebuiltAsOnRotation() {
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Deal").performClick()
        // A deck just dealt can be touched only once it has been on screen a moment
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(pileTag(War.deck(Seat(0)))).performClick()
        compose.onNodeWithContentDescription("Player 1: Deck, 25 cards").assertExists()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithContentDescription("Player 1: Deck, 25 cards").assertExists()
    }

    @Test
    fun aPlayerAskedWhetherToLeaveIsStillBeingAskedAfterTheScreenIsRebuilt() {
        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Deal").performClick()
        compose.onNodeWithTag(pileTag(War.deck(Seat(0)))).assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Keep playing").assertExists()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithText("Keep playing").assertExists()
    }
}
