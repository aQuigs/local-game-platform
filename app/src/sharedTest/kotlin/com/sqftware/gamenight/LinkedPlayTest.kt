package com.sqftware.gamenight

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.transport.lan.LanAddress
import com.sqftware.gamenight.ui.visit.ADDRESS_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

/** Play at a table reached by a link, as from a scanned code. */
@RunWith(AndroidJUnit4::class)
class LinkedPlayTest : PhonesNearby() {
    private fun linkToAnns() = phone("Ann").run {
        hostsWar()
        "gamenight://${typed()}"
    }

    @Test
    fun aPlayerWhoScansTheCodeInAHostsLobbyGoesToTheirTable() {
        scanner.code = LanAddress(phone("Ann").run { hostsWar(); typed() }).code
        show(phone("Bea"))

        tap("Join a table")
        tap("Scan the host's code")

        awaitText("Waiting for Ann to start")
    }

    @Test
    fun aPlayerWithNoNameIsAskedForOneOnTheWayToTheTable() {
        val link = linkToAnns()
        val bea = phone("Pixel 8", isNameChosen = false)
        show(bea)

        bea.does { follow(link) }
        compose.nameField().performTextInput("Bea")
        tap("Save")

        awaitText("Waiting for Ann to start")
        assertEquals(listOf("Ann", "Bea"), bea.visit().place?.players)
        shoot("link-joined")
    }

    @Test
    fun aPlayerLookingForATableGoesToTheOneLinkedTo() {
        val link = linkToAnns()
        val bea = phone("Bea")
        show(bea)

        tap("Join a table")
        bea.does { follow(link) }

        awaitText("Waiting for Ann to start")
    }

    @Test
    fun aPlayerAtATableStaysThere() {
        val link = linkToAnns()
        val bea = phone("Bea")
        show(bea)
        awaitText("Join Ann's table?")
        compose.inDialog("Not now").performClick()
        hostByTouch()
        val table = bea.screen

        bea.does { follow(link) }

        compose.waitForIdle()
        assertSame(table, bea.screen)
    }

    @Test
    fun aLinkToATableNotNearbyIsFilledInForThePlayerToDecide() {
        val bea = phone("Bea")
        show(bea)

        bea.does { follow("gamenight://203.0.113.7") }

        awaitText("Enter an address")
        compose.onNodeWithTag(ADDRESS_TAG).assertTextContains("203.0.113.7")
        shoot("link-elsewhere", KEYBOARD)
    }

    @Test
    fun aPlayerTurnedAwayFromWhereALinkLedIsNotAskedAboutItAgain() {
        val bea = phone("Bea")
        show(bea)
        bea.does { follow("gamenight://203.0.113.7") }
        awaitText("Enter an address")

        compose.onNodeWithTag(ADDRESS_TAG).performTextReplacement("10.0.0.9")
        tap("Join")
        awaitText("Could not reach the table at 10.0.0.9.")
        tap("OK")

        awaitText("Scan the host's code")
        compose.onNodeWithTag(ADDRESS_TAG).assertDoesNotExist()
    }
}
