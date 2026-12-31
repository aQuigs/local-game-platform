package com.sqftware.gamenight

import android.hardware.display.DisplayManager
import android.os.ParcelFileDescriptor.AutoCloseInputStream
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.table.pileTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app as it is launched, for what only the real activity can show. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    /** Before the app is launched, so that it does not stop to ask. */
    @get:Rule(order = 0)
    val named = Named("Ann")

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun aGameUnderWayIsStillThereAfterTheScreenIsRebuiltAsOnRotation() {
        compose.tap("War")
        compose.dealHere()
        // A deck just dealt can be touched only once it has been on screen a moment
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag(pileTag(War.deck(Seat(0)))).performClick()
        compose.onNodeWithContentDescription("Player 1: Deck, 25 cards").assertExists()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithContentDescription("Player 1: Deck, 25 cards").assertExists()
    }

    @Test
    fun aGameTakenToACarsScreenIsDrawnLargerThereAndAsItWasBackOnThePhone() {
        val phone = shown()
        val deck = pileTag(War.deck(Seat(0)))
        compose.tap("War")
        compose.dealHere()
        compose.onNodeWithTag(deck).assertExists()

        try {
            shell("settings put global overlay_display_devices 800x480/160")
            val displays = checkNotNull(compose.activity.getSystemService(DisplayManager::class.java))
            compose.waitUntil("a second display", 5_000) { displays.displays.size > 1 }

            for ((display, density) in listOf(displays.displays.last().displayId to 213, phone)) {
                shell("am start --display $display -n ${compose.activity.componentName.flattenToString()}")
                compose.waitUntil("the app on display $display at $density dpi", 5_000) { shown() == display to density }
            }
        } finally {
            shell("settings delete global overlay_display_devices")
        }

        compose.waitUntil("the game", 5_000) { compose.onAllNodesWithTag(deck).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
    }

    /** The display that the app is on, and how dense it is drawn there. */
    private fun shown() = compose.activity.run { display.displayId to resources.configuration.densityDpi }

    private fun shell(command: String) =
        AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)).use { it.readBytes() }

    @Test
    fun aPlayerAskedWhetherToLeaveIsStillBeingAskedAfterTheScreenIsRebuilt() {
        compose.tap("War")
        compose.dealHere()
        compose.onNodeWithTag(pileTag(War.deck(Seat(0)))).assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Keep playing").assertExists()

        compose.activityRule.scenario.recreate()

        compose.onNodeWithText("Keep playing").assertExists()
    }
}
