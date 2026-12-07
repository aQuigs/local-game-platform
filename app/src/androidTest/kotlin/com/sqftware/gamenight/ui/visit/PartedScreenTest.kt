package com.sqftware.gamenight.ui.visit

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PartedScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var rejoined = 0
    private var left = 0

    private fun show(why: Parting, seated: Boolean = false) {
        val rejoin: () -> Unit = { rejoined++ }

        compose.setContent {
            GameNightTheme {
                PartedScreen("Ann", why, onRejoin = rejoin.takeIf { seated }, onLeave = { left++ })
            }
        }
    }

    @Test
    fun aFullTableSaysSo() {
        show(Parting.FULL)

        compose.onNodeWithText("Ann's table is full.").assertExists()
    }

    @Test
    fun aGameUnderWaySaysWhenToComeBack() {
        show(Parting.UNDER_WAY)

        compose.onNodeWithText("A game is under way at Ann's table.").assertExists()
        compose.onNodeWithText("You can join once Ann is back in the lobby.").assertExists()
    }

    @Test
    fun anotherVersionSaysToUpdateBothPhones() {
        show(Parting.OTHER_VERSION)

        compose.onNodeWithText("This phone and Ann's have different versions of Game Night.").assertExists()
        compose.onNodeWithText("Update Game Night on both phones.").assertExists()
    }

    @Test
    fun aTableThatWasClosedSaysWhoClosedIt() {
        show(Parting.ENDED)

        compose.onNodeWithText("Ann closed the table.").assertExists()
    }

    @Test
    fun aTableNeverSatAtCouldNotBeReachedAndOffersNoWayBackIn() {
        show(Parting.LOST)

        compose.onNodeWithText("Could not reach Ann's table.").assertExists()
        compose.onNodeWithText("Rejoin").assertDoesNotExist()

        compose.onNodeWithText("OK").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aSeatWhoseLineDroppedCanBeRejoinedOrLeft() {
        show(Parting.LOST, seated = true)

        compose.onNodeWithText("Lost the connection to Ann's table.").assertExists()

        compose.onNodeWithText("Rejoin").performClick()
        assertEquals(1, rejoined)

        compose.onNodeWithText("Leave").performClick()
        assertEquals(1, left)
    }

    @Test
    fun backLeaves() {
        show(Parting.ENDED)

        Espresso.pressBack()

        assertEquals(1, left)
    }
}
