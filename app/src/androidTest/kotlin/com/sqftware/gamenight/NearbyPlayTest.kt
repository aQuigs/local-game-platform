package com.sqftware.gamenight

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.Rules
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.access.LocalNetworkAccess
import com.sqftware.gamenight.ui.lobby.playerTag
import com.sqftware.gamenight.ui.table.pileTag
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.visit.ADDRESS_TAG
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Play between phones nearby, from each side of the table and through everything that can go wrong on the way. */
@RunWith(AndroidJUnit4::class)
class NearbyPlayTest : PhonesNearby() {
    @get:Rule
    override val compose = createAndroidComposeRule<ComponentActivity>()

    private fun GameNightModel.place() = runBlocking { (screen as Screen.Hosting).room.place.first() }

    private fun show(phone: GameNightModel, access: LocalNetworkAccess = TestAccess()) {
        compose.setContent { GameNightTheme { GameNightApp(phone, access) } }
    }

    @Test
    fun aHostOpensATableDealsToAGuestPlaysTwiceAndClosesIt() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)

        hostByTouch()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
        assertEquals("War", theTable().sign.game)

        bea.joins()
        awaitText("Bea")
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Ann").assertTextContains("You")
        compose.onNodeWithText("Deal").assertIsEnabled().performClick()
        awaitDescribed("Ann: Deck, 26 cards")

        playToTheEnd(here = Seat(0), other = bea)
        compose.onNodeWithText("1st", substring = true).assertExists()
        tap("Play again")
        await("a new deal") { !compose.shows("Game over") }
        compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)

        playToTheEnd(here = Seat(0), other = bea)
        tap("Back to the lobby")
        awaitText("Your table")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        await("the cards put away on Bea's phone") { bea.link() == null }

        tap("Close table")
        compose.inDialog("Close table").performClick()
        awaitText("Host a game")
        await("Bea to be told the table closed") { bea.visit().parted == Parting.ENDED }
        assertEquals(emptyList<OpenTable>(), runBlocking { neighborhood.tables.first() })
    }

    @Test
    fun aHostWhosePhoneDropsOffItsNetworkIsToldUntilItIsBack() {
        show(phone("Ann"))
        hostByTouch()

        neighborhood.reachable.value = false
        await("word that nobody can join") { compose.shows(hasText("nobody can join", substring = true)) }
        assertEquals("the table stays open", "War", theTable().sign.game)

        neighborhood.reachable.value = true
        await("how to join again") { compose.shows(hasText("Join a table nearby", substring = true)) }
        compose.onNodeWithText("nobody can join", substring = true).assertDoesNotExist()
    }

    @Test
    fun someoneLookingForATableOnNoNetworkIsToldUntilTheyAreOnOne() {
        neighborhood.reachable.value = false
        show(phone("Bea"))

        tap("Join a table nearby")
        awaitText("This phone is not on Wi-Fi.")

        neighborhood.reachable.value = true
        awaitText("Looking for tables nearby…")
        compose.onNodeWithText("This phone is not on Wi-Fi.").assertDoesNotExist()
    }

    @Test
    fun aGuestFindsATableIsDealtInPlaysToTheEndAndSeesTheTableClose() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)

        tap("Join a table nearby")
        compose.onNodeWithText("Looking for tables nearby…").assertExists()

        ann.hostsWar()
        awaitText("Ann's table")
        tap("Ann's table")
        awaitText("Waiting for Ann to deal")
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextContains("Bea").assertTextContains("You")
        compose.onNodeWithText("Deal").assertDoesNotExist()

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")

        playToTheEnd(here = Seat(1), other = ann)
        compose.onNodeWithText("1st", substring = true).assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertExists()
        compose.onNodeWithText("Play again").assertDoesNotExist()

        ann.does { home() }
        awaitText("Ann closed the table.")
        tap("OK")
        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun aGameIsSetUpWithTheRulesATableOfItWasLastOpenedWith() {
        show(phone("Ann"))
        tap("Shithead")
        compose.onNodeWithTag(Shithead.eightSkips.key).assertIsOff().performClick()
        tap("Open a table")
        awaitText("Your table")
        tap("Close table")

        tap("Shithead")

        compose.onNodeWithTag(Shithead.eightSkips.key).assertIsOn()
        compose.onNodeWithTag(Shithead.sevenOrLower.key).assertIsOff()
    }

    @Test
    fun aHostsLobbySaysWhatAGuestCanTypeToReachItsTable() {
        val ann = phone("Ann")
        show(ann)

        hostByTouch()

        awaitText("Not on a friend's list? They can enter ${ann.typed()}")
    }

    @Test
    fun aGuestWhoTypesWhatTheHostsLobbySaysIsSeatedAtTheHostsTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.hostsWar()

        joinByTyping(ann.typed())

        // What nothing but the host's answer could have told it: whose table this is, and the game played there
        awaitText("Waiting for Ann to deal")
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextContains("Bea").assertTextContains("You")

        ann.does { home() }
        awaitText("Ann closed the table.")
    }

    @Test
    fun whatIsTypedThatCouldNotBeAnAddressSaysSoAndGoesNowhere() {
        val bea = phone("Bea")
        show(bea)

        joinByTyping("Ann's phone")

        compose.onNodeWithText("That is not an address a table can be at. Check it against the host's screen.").assertExists()
        compose.onNodeWithTag(ADDRESS_TAG).assertExists()
        assertNotNull(bea.screen as? Screen.Finding)
    }

    @Test
    fun anAddressWithNoTableThereCouldNotBeReachedAndIsThereToBePutRight() {
        val bea = phone("Bea")
        show(bea)

        joinByTyping("10.0.0.9")

        awaitText("Could not reach the table at 10.0.0.9.")
        compose.onNodeWithText("Rejoin").assertDoesNotExist()
        tap("OK")
        tap("Enter an address")
        compose.onNodeWithTag(ADDRESS_TAG).assertTextContains("10.0.0.9")

        // Not for the next search, which may be for another table
        tap("Cancel")
        tap("Back")
        tap("Join a table nearby")
        tap("Enter an address")
        compose.onNodeWithText("10.0.0.9").assertDoesNotExist()
    }

    @Test
    fun aGuestWhoTypedItsWayInGetsItsSeatBackByRejoining() {
        val ann = phone("Ann")
        val bea = phone("Bea", patience = IMPATIENT)
        show(bea)
        midGame(ann, bea) { joinByTyping(ann.typed()) }

        goOutOfRange()
        awaitText("Lost the connection to Ann's table.")

        // The table still goes by the name its host gave it, though it is asked for where it was typed to be
        tap("Rejoin")
        awaitText("Lost the connection to Ann's table.")
        compose.onNodeWithText("Lost the connection to the table at ${ann.typed()}.").assertDoesNotExist()

        neighborhood.cannotReach = false
        tap("Rejoin")
        awaitDescribed("Bea: Deck, 25 cards")
        compose.onNodeWithContentDescription("Ann: Deck, 26 cards").assertExists()
    }

    @Test
    fun aHostEndsAGameUnderWayForEveryoneAndKeepsItsTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")

        Espresso.pressBack()
        compose.onNodeWithText("End this game?").assertExists()
        tap("Back to the lobby")

        awaitText("Your table")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        await("the cards put away on Bea's phone") { bea.link() == null }
        assertNotNull(bea.visit().place)
        assertNull(bea.visit().parted)
    }

    @Test
    fun aGuestIsTakenBackToTheLobbyWhenTheHostPutsTheGameAway() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        midGame(ann, bea)

        ann.does { gather(screen as Screen.Hosting) }

        awaitText("Waiting for Ann to deal")
        compose.onNodeWithContentDescription("Bea: Deck, 25 cards").assertDoesNotExist()
    }

    @Test
    fun theNameChosenAtHomeIsTheOneATableGoesBy() {
        val ann = phone("Pixel 8")
        show(ann)

        tap("Change")
        compose.onNodeWithTag("name").performTextReplacement("Ann")
        tap("Save")
        compose.onNodeWithText("Playing as Ann").assertExists()

        hostByTouch()

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Ann")
        assertEquals("Ann", theTable().sign.host)
    }

    @Test
    fun aFullTableTurnsAGuestAway() {
        val ann = phone("Ann")
        val eve = phone("Eve")
        show(eve)
        ann.hostsWar()
        listOf("Bea", "Cy", "Dee").forEach { phone(it).joins() }

        joinByTouch("Ann")

        awaitText("Ann's table is full.")
        compose.onNodeWithText("Rejoin").assertDoesNotExist()
        tap("OK")
        assertBackAtTheTables()
    }

    @Test
    fun aGameUnderWayTurnsAGuestAway() {
        val ann = phone("Ann")
        val cy = phone("Cy")
        show(cy)
        ann.hostsWar()
        phone("Bea").joins()
        ann.deals()

        joinByTouch("Ann")

        awaitText("A game is under way at Ann's table.")
        compose.onNodeWithText("Rejoin").assertDoesNotExist()
        tap("OK")
        assertBackAtTheTables()
    }

    @Test
    fun aGuestWhoseLineDropsMidGameGetsItsSeatBackByRejoining() {
        val ann = phone("Ann")
        val bea = phone("Bea", patience = IMPATIENT)
        show(bea)
        midGame(ann, bea)

        goOutOfRange()
        awaitText("Lost the connection to Ann's table.")

        // A seat is not lost by asking for it back too soon, while the table still cannot be reached
        tap("Rejoin")
        awaitText("Lost the connection to Ann's table.")

        neighborhood.cannotReach = false
        tap("Rejoin")
        awaitDescribed("Bea: Deck, 25 cards")
        compose.onNodeWithContentDescription("Ann: Deck, 26 cards").assertExists()
    }

    @Test
    fun aGuestWhoseLineDropsMidGameStaysAtTheTableWithNoMovesAndComesBackByItself() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.hostsWar()
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")
        ann.deals()
        await("a card for Bea to turn") { compose.shows(hasTestTag(pileTag(War.deck(Seat(1)))) and hasClickAction()) }

        goOutOfRange()
        awaitText("Reconnecting…")
        compose.onNodeWithContentDescription("Bea: Deck, 26 cards").assertHasNoClickAction()
        ann.turnsACard()

        neighborhood.cannotReach = false
        awaitDescribed("Ann: Deck, 25 cards")
        compose.onNodeWithText("Reconnecting…").assertDoesNotExist()
        assertTrue(compose.turnACard(Seat(1)))
        await("Bea's card to be turned") { !compose.shows(hasContentDescription("Bea: Deck, 26 cards")) }
    }

    @Test
    fun aGuestWhoseLineDropsInTheLobbyStaysThereAndComesBackByItself() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.hostsWar()
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")

        goOutOfRange()
        awaitText("Reconnecting…")
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")

        neighborhood.cannotReach = false
        awaitText("Waiting for Ann to deal")
        compose.onNodeWithText("Reconnecting…").assertDoesNotExist()
    }

    @Test
    fun aGuestCanLeaveWhileItIsReconnecting() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        midGame(ann, bea)
        goOutOfRange()
        awaitText("Reconnecting…")

        tap("Leave")
        compose.inDialog("Leave").performClick()
        compose.onNodeWithText("Host a game").assertExists()

        // Its seat is there to be had again, and nothing takes it
        neighborhood.cannotReach = false
        Thread.sleep(3_000)
        assertEquals(setOf(Seat(1)), ann.place().away)
    }

    @Test
    fun aHostIsToldWhenAGuestLosesItsConnectionAndOfferedTheLobby() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")

        goOutOfRange()
        awaitText("Away")
        assertTrue(compose.turnACard(Seat(0)))
        awaitText("Bea lost connection")

        tap("Back to the lobby")
        compose.onNodeWithText("End this game?").assertExists()
        compose.inDialog("Keep playing").performClick()

        neighborhood.cannotReach = false
        await("Bea to be back") { !compose.shows("Away") }
        compose.onNodeWithText("Bea lost connection").assertDoesNotExist()
        compose.onNodeWithText("Back to the lobby").assertDoesNotExist()
    }

    @Test
    fun theHouseRulesAHostChoseReachAGuestsLobbyAndTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.does {
            setUp(War, rules = Rules.DEFAULT.with(War.stakeOption, 1))
            host(screen as Screen.Setup)
        }
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")

        tap("How to play")
        compose.onNodeWithText("The tied players each lay a card face down", substring = true).assertExists()
        compose.onNode(hasText("Cards face down in a war") and hasText("1")).assertExists()
        tap("Close")

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        compose.onNodeWithContentDescription("How to play").performClick()
        compose.onNode(hasText("Cards face down in a war") and hasText("1")).assertExists()
        tap("Close")
        compose.onNodeWithText("House rules at this table").assertDoesNotExist()
    }

    @Test
    fun aHostCanReadHowToPlayInItsLobby() {
        val ann = phone("Ann")
        show(ann)
        hostByTouch()

        tap("How to play")

        compose.onNodeWithText("House rules at this table").assertExists()
    }

    @Test
    fun howToPlayCanBeReadFromAGameOnOnePhone() {
        val ann = phone("Ann")
        show(ann)
        ann.does {
            setUp(War, rules = Rules.DEFAULT.with(War.stakeOption, 2))
            deal(screen as Screen.Setup)
        }

        compose.onNodeWithContentDescription("How to play").performClick()

        compose.onNode(hasText("Cards face down in a war") and hasText("2")).assertExists()
    }

    @Test
    fun aGuestWhoLeftAfterItsLineDroppedGetsItsSeatBackByFindingTheTableAgain() {
        val ann = phone("Ann")
        val bea = phone("Bea", patience = IMPATIENT)
        show(bea)
        midGame(ann, bea)

        goOutOfRange()
        awaitText("Lost the connection to Ann's table.")
        tap("Leave")
        neighborhood.cannotReach = false

        joinByTouch("Ann")

        // Its own seat in the same game: the card it had turned is still turned
        awaitDescribed("Bea: Deck, 25 cards")
        compose.onNodeWithContentDescription("Ann: Deck, 26 cards").assertExists()
    }

    @Test
    fun aGuestWhoLeftAGameOnPurposeGetsItsSeatBackByFindingTheTableAgain() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        midGame(ann, bea)

        Espresso.pressBack()
        compose.onNodeWithText("Your seat is kept until this game ends. To come back, join this table again.").assertExists()
        tap("Leave")

        joinByTouch("Ann")

        awaitDescribed("Bea: Deck, 25 cards")
        compose.onNodeWithContentDescription("Ann: Deck, 26 cards").assertExists()
    }

    @Test
    fun aTableThatCannotBeReachedSaysSoAndOffersNoSeatToRejoin() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.hostsWar()
        tap("Join a table nearby")
        awaitText("Ann's table")

        neighborhood.cannotReach = true
        tap("Ann's table")

        awaitText("Could not reach Ann's table.")
        compose.onNodeWithText("Rejoin").assertDoesNotExist()
        tap("OK")
        assertBackAtTheTables()
    }

    /** Where Ann's is still listed, and can be joined again. */
    private fun assertBackAtTheTables() {
        compose.onNodeWithText("Join a table").assertExists()
        awaitText("Ann's table")
    }

    @Test
    fun aLineThatFailsOnceTheHostHasSaidWhyLeavesTheReasonStanding() {
        val failsAsItCloses = object : Neighborhood by neighborhood {
            override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
                neighborhood.visit(table, visit)
                throw IOException("the line failed as it was closed")
            }
        }
        val ann = phone("Ann")
        show(GameNightModel(failsAsItCloses, TestPlayerName("Eve"), TestHouseRules(), TestPresence()))
        ann.hostsWar()
        listOf("Bea", "Cy", "Dee").forEach { phone(it).joins() }

        joinByTouch("Ann")

        awaitText("Ann's table is full.")
        compose.waitForIdle()
        compose.onNodeWithText("Ann's table is full.").assertExists()
        compose.onNodeWithText("Could not reach Ann's table.").assertDoesNotExist()
    }

    @Test
    fun aSearchThatFailsFindsNoTableAndCanBeLeft() {
        val unsearchable = object : Neighborhood by neighborhood {
            override val tables = flow<List<OpenTable>> { throw IOException("nothing to look on") }
        }
        show(GameNightModel(unsearchable, TestPlayerName("Bea"), TestHouseRules(), TestPresence()))

        tap("Join a table nearby")

        compose.onNodeWithText("Looking for tables nearby…").assertExists()
        tap("Back")
        compose.onNodeWithText("Host a game").assertExists()
    }

    @Test
    fun aSearchThatFailsLooksAgainAfterAPause() {
        var failed = false
        val failsOnce = object : Neighborhood by neighborhood {
            override val tables = flow {
                if (!failed) {
                    failed = true
                    throw IOException("nothing to look on yet")
                }

                emitAll(neighborhood.tables)
            }
        }
        val ann = phone("Ann")
        show(GameNightModel(failsOnce, TestPlayerName("Bea"), TestHouseRules(), TestPresence()))
        ann.hostsWar()

        tap("Join a table nearby")
        compose.onNodeWithText("Looking for tables nearby…").assertExists()
        compose.onNodeWithText("Ann's table").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(3_000)
        awaitText("Ann's table")
    }

    @Test
    fun aSearchStopsWhileTheAppIsOutOfSight() {
        val looking = AtomicInteger()
        val watched = object : Neighborhood by neighborhood {
            override val tables = flow<List<OpenTable>> {
                looking.incrementAndGet()

                try {
                    awaitCancellation()
                } finally {
                    looking.decrementAndGet()
                }
            }
        }
        show(GameNightModel(watched, TestPlayerName("Bea"), TestHouseRules(), TestPresence()))

        tap("Join a table nearby")
        await("the search to start") { looking.get() == 1 }

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        await("the search to stop") { looking.get() == 0 }

        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        await("the search to start again") { looking.get() == 1 }
    }

    @Test
    fun aHostWhoGoesHomeBeforeItsTableFailsToOpenStaysHome() {
        val ann = phone("Ann")
        show(ann)
        neighborhood.cannotOpen = true

        // Before the table has had its moment to open or fail, which no touch is quick enough for
        ann.does {
            setUp(War)
            host(screen as Screen.Setup)
            home()
        }
        compose.waitForIdle()

        compose.onNodeWithText("Host a game").assertExists()
        compose.onNodeWithText("Open a table").assertDoesNotExist()
    }

    @Test
    fun aTableThatCannotBeOpenedLeavesTheHostOnSetupWithTheReason() {
        val ann = phone("Ann")
        show(ann)
        neighborhood.cannotOpen = true

        tap("War")
        tap("Open a table")

        awaitText("Could not open a table. Connect this phone to Wi-Fi or turn on its hotspot, then try again.")
        compose.onNodeWithText("Open a table").assertExists()

        neighborhood.cannotOpen = false
        tap("Open a table")
        awaitText("Your table")
    }

    @Test
    fun aHostWhoseGuestHasGoneIsTakenToTheLobbyInsteadOfDealingToNobody() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()
        awaitText("Bea")
        tap("Deal")
        awaitDescribed("Ann: Deck, 26 cards")
        playToTheEnd(here = Seat(0), other = bea)

        bea.does { home() }
        compose.waitForIdle()
        tap("Play again")

        awaitText("War needs at least 2 players.")
        compose.onNodeWithText("Bea").assertDoesNotExist()
    }

    @Test
    fun aGuestWhoLeavesIsNoLongerAtTheHostsTable() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)
        ann.hostsWar()
        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")

        tap("Leave")
        compose.inDialog("Leave").performClick()

        compose.onNodeWithText("Host a game").assertExists()
        await("Bea's seat to be given up") { runBlocking { (ann.screen as Screen.Hosting).room.place.first().players } == listOf("Ann") }
    }

    @Test
    fun refusingLocalNetworkAccessOpensNoTableAndSaysWhatItIsFor() {
        val ann = phone("Ann")
        show(ann, TestAccess(allowed = false))

        tap("War")
        tap("Open a table")

        compose.onNodeWithText("Allow nearby devices").assertExists()
        compose.onNodeWithText("Open settings").assertExists()
        tap("Not now")
        compose.onNodeWithText("Allow nearby devices").assertDoesNotExist()
        compose.onNodeWithText("Open a table").assertExists()
        assertEquals(emptyList<OpenTable>(), runBlocking { neighborhood.tables.first() })
    }

    @Test
    fun refusingLocalNetworkAccessLooksForNoTable() {
        val bea = phone("Bea")
        show(bea, TestAccess(allowed = false))

        tap("Join a table nearby")

        compose.onNodeWithText("Allow nearby devices").assertExists()
        compose.onNodeWithText("Looking for tables nearby…").assertDoesNotExist()
        assertNull(bea.screen as? Screen.Finding)
    }

    private companion object {
        /** Too little to ask even once for a seat that is lost. */
        val IMPATIENT = 1.seconds
    }
}
