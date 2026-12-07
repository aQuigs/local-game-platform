package com.sqftware.gamenight.ui.visit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Sign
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

    private fun show(why: Parting, seated: Boolean = false, host: String = "Ann") {
        val rejoin: () -> Unit = { rejoined++ }

        compose.setContent {
            GameNightTheme {
                PartedScreen(OpenTable("a", Sign(host, "War")), why, onRejoin = rejoin.takeIf { seated }, onLeave = { left++ })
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
    fun aHostsNameIsLeftAsItsPlayerWroteItWhereItStartsASentence() {
        show(Parting.ENDED, host = "ann")

        compose.onNodeWithText("ann closed the table.").assertExists()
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
    fun aTableKnownOnlyByWhereItIsGoesByThatAndItsHostByNoName() {
        var why by mutableStateOf(Parting.FULL)
        var seated by mutableStateOf(false)
        compose.setContent {
            GameNightTheme {
                PartedScreen(OpenTable("10.0.2.2", sign = null), why, onRejoin = {}.takeIf { seated }, onLeave = {})
            }
        }

        val said = mapOf(
            Parting.FULL to listOf("The table at 10.0.2.2 is full."),
            Parting.UNDER_WAY to listOf("A game is under way at the table at 10.0.2.2.", "You can join once the host is back in the lobby."),
            Parting.OTHER_VERSION to listOf("This phone and the host's have different versions of Game Night."),
            Parting.ENDED to listOf("The host closed the table."),
            Parting.LOST to listOf("Could not reach the table at 10.0.2.2.", "Check that this phone is on the same Wi-Fi as the host's, or on its hotspot."),
        )
        for ((parting, lines) in said) {
            why = parting
            lines.forEach { compose.onNodeWithText(it).assertExists() }
        }

        seated = true
        compose.onNodeWithText("Lost the connection to the table at 10.0.2.2.").assertExists()
        compose.onNodeWithText("Check that this phone is still on the same Wi-Fi as the host's, or on its hotspot, then rejoin.").assertExists()
    }

    @Test
    fun joiningSaysWhichTableByItsHostOrByWhereItIs() {
        var table by mutableStateOf(OpenTable("a", Sign("Ann", "War")))
        compose.setContent {
            GameNightTheme {
                JoiningScreen(table, onLeave = {})
            }
        }

        compose.onNodeWithText("Joining Ann's table…").assertExists()

        table = OpenTable("10.0.2.2", sign = null)
        compose.onNodeWithText("Joining the table at 10.0.2.2…").assertExists()
    }

    @Test
    fun backLeaves() {
        show(Parting.ENDED)

        Espresso.pressBack()

        assertEquals(1, left)
    }
}
