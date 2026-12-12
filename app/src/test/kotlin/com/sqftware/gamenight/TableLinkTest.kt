package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.platform.HouseRules
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PlayerStats
import com.sqftware.gamenight.platform.SavedCueSettings
import com.sqftware.gamenight.platform.SavedFavorites
import com.sqftware.gamenight.platform.SavedPlayerName
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.TestPresence
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.TestUpdates
import com.sqftware.gamenight.platform.Visits
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.UpnpRouter
import com.sqftware.gamenight.transport.lan.thisMachine
import com.sqftware.gamenight.ui.SavedWording
import com.sqftware.gamenight.ui.table.HandOrders
import com.sqftware.gamenight.ui.theme.SavedLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where links lead, with addresses and invites read as the app reads them. */
class TableLinkTest {
    private val invite = "gamenight:AcsAcQdzDQABAgMEBQYHCAkKCwwNDg8AA0FubgADV2Fy"

    private val model = GameNightModel(
        thisMachine(),
        DirectInternet(UpnpRouter({ null })),
        SavedPlayerName(TestStore("name" to "Bea"), device = "Pixel 8"),
        SavedFavorites(TestStore()),
        HouseRules(TestStore()),
        PlayerStats(TestStore()),
        SavedLook(TestStore()),
        SavedWording(TestStore()),
        SavedCueSettings(TestStore()),
        Visits(TestStore()),
        TestPresence(),
        TestUpdates(),
        HandOrders(TestStore()),
    )

    private fun follow(link: String) = model.run {
        follow(link)
        beginLinked()
    }

    @Test
    fun aLinkToATableNearbyJoinsIt() {
        assertEquals(Errand.Accept(OpenTable("192.168.1.20", sign = null)), follow("gamenight://192.168.1.20"))
        assertEquals(Errand.Accept(OpenTable("10.0.2.2.4000", sign = null)), follow("gamenight://10.0.2.2.4000"))
    }

    @Test
    fun aLinkAnywhereElseIsForThePlayerToDecide() {
        listOf("8.8.8.8", "8.8.8.8.4000", "172.32.0.1", "127.0.0.1", "example.com", "192.168.1.20@example.com", "192.168.1.20/x", "").forEach {
            assertEquals(Errand.Join(it), follow("gamenight://$it"))
        }
    }

    @Test
    fun anInviteIsReadFromALinkAsFromAMessageAndIsForThePlayerToDecide() {
        val table = model.tableAt("Join my table! $invite")!!

        assertEquals(OpenTable(invite, Sign("Ann", "War"), far = true, at = table.at), table)
        assertEquals(Errand.Consider(table), follow(invite))
    }

    /** What is filled in is kept by the device while the app is out of sight, and more than it has room for would crash the app. */
    @Test
    fun howeverLongALinkIsOnlySoMuchIsFilledIn() {
        assertEquals(Errand.Join("9".repeat(24)), follow("gamenight://" + "9".repeat(500_000)))
        assertEquals(follow(invite), follow(invite + "." + "9".repeat(500_000)))
    }

    @Test
    fun aLinkIsFollowedOnceAndNotFromAGame() {
        follow("gamenight://192.168.1.20")
        assertNull(model.beginLinked())

        model.setUp(Catalog.first { it.takesTurns })
        model.deal(model.screen as Screen.Setup)
        val game = model.screen

        assertNull(follow("gamenight://192.168.1.20"))
        assertEquals(game, model.screen)
    }
}
