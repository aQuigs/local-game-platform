package com.sqftware.gamenight.ui.lobby

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.back
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.lobby
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.copiedText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbyScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var dealt = 0
    private var left = 0
    private var cleared = 0
    private var ruled = 0

    private val tonight = listOf(Standing("Bea", Tally(played = 3, won = 2)), Standing("Ann", Tally(played = 3, won = 1, lost = 2)))

    private val guide = Guide(listOf("Turn a card."), listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Rounds", "All")))

    private val invited = mutableListOf<String?>()
    private val opened = mutableListOf<Intent>()

    private fun opening(context: Context) = object : ContextWrapper(context) {
        override fun startActivity(intent: Intent) {
            opened += intent
        }
    }

    private fun sharedText() = IntentCompat.getParcelableExtra(opened.single(), Intent.EXTRA_INTENT, Intent::class.java)?.getStringExtra(Intent.EXTRA_TEXT)

    private fun host(
        vararg players: String,
        typed: List<String> = emptyList(),
        pages: List<String> = emptyList(),
        code: String? = null,
        reachable: Boolean = true,
        invitation: Invitation? = null,
        standings: List<Standing> = emptyList(),
        watchers: List<String> = emptyList(),
    ) = compose.show {
        CompositionLocalProvider(LocalContext provides opening(LocalContext.current)) {
            HostLobby(
                lobby(*players, guide = guide, standings = standings).copy(watchers = watchers),
                takes = 2..4,
                WaysIn(reachable, typed, pages, code, invitation, onInvite = { invited += it?.text }),
                paused = emptyList(),
                onResume = {},
                onRules = { ruled++ },
                onChangeGame = {},
                onVote = {},
                onNight = {},
                onDeal = { dealt++ },
                onClear = { cleared++ },
                onClose = { left++ },
            )
        }
    }

    private fun guest(vararg players: String, seat: Int = 1, guide: Guide = this.guide, returning: Boolean = false, ballot: List<Candidate>? = null) =
        compose.show { GuestLobby(lobby(*players, seat = seat, guide = guide).copy(ballot = ballot), returning, favorites = emptySet(), onVote = { _, _ -> }, onLeave = { left++ }) }

    private fun assertCopies(address: String) {
        compose.onNodeWithText(address).assertContentDescriptionContains("Copy").performClick()

        assertEquals(address, compose.runOnIdle { ApplicationProvider.getApplicationContext<Context>().copiedText() })
    }

    @Test
    fun aHostAloneIsToldHowOthersJoinAndHowManyTheGameNeeds() {
        host("Ann")

        compose.onNodeWithText("Your table").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertExists()
        compose.onNodeWithText("War needs at least 2 players.").assertExists()
        compose.onNodeWithText("War takes 2 to 4 players.").assertDoesNotExist()
        compose.onNodeWithText("Table not showing up", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
    }

    @Test
    fun aHostCanCopyAnythingAFriendCanTypeWhosePhoneDoesNotFindTheTable() {
        host("Ann", typed = listOf("192.168.1.23", "10.0.0.5:4000"))

        compose.onNodeWithText("Table not showing up", substring = true).assertExists()
        assertCopies("192.168.1.23")
        assertCopies("10.0.0.5:4000")
    }

    @Test
    fun aHostCanCopyWhatAFriendWithoutTheAppOpensOrShowACodeToScan() {
        host("Ann", pages = listOf("http://192.168.1.23:29452", "http://10.0.0.5:29452"), code = "http://192.168.1.23:29452/join")

        compose.onNodeWithText("No app?", substring = true).assertExists()
        compose.onNodeWithText("Show code").performClick()
        compose.onNodeWithContentDescription("QR code for http://192.168.1.23:29452/join").assertIsDisplayed().assertWidthIsAtLeast(200.dp).assertHeightIsAtLeast(200.dp)
        compose.shoot("host-lobby-code")

        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithContentDescription("QR code", substring = true).assertDoesNotExist()

        assertCopies("http://192.168.1.23:29452")
        assertCopies("http://10.0.0.5:29452")
    }

    @Test
    fun aHostWithNoPageToOpenHasNoCodeToShow() {
        host("Ann", typed = listOf("192.168.1.23"))

        compose.onNodeWithText("Show code").assertDoesNotExist()
        compose.onNodeWithText("Share link").assertDoesNotExist()
    }

    @Test
    fun aHostSharesTheLinkTheirCodeShows() {
        host("Ann", pages = listOf("http://192.168.1.23:29452"), code = "http://192.168.1.23:29452/join")

        compose.onNodeWithText("Share link").performClick()

        assertEquals("http://192.168.1.23:29452/join", sharedText())
    }

    @Test
    fun aHostWithEnoughPlayersCanDealAndIsToldHowManyMoreTheGameTakes() {
        host("Ann", "Bea")

        compose.onNodeWithText("War needs at least 2 players.").assertDoesNotExist()
        compose.onNodeWithText("War takes 2 to 4 players.").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertExists()
        compose.onNodeWithText("Deal").assertIsEnabled().performClick()

        assertEquals(1, dealt)
    }

    @Test
    fun aHostWhoseTableIsFullIsToldSoInsteadOfHowOthersJoin() {
        host("Ann", "Bea", "Cy", "Dee", typed = listOf("192.168.1.23"))

        compose.onNodeWithText("The table is full.").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Table not showing up", substring = true).assertDoesNotExist()
        compose.onNodeWithText("War takes 2 to 4 players.").assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsEnabled()
    }

    @Test
    fun aHostOnNoNetworkIsToldNobodyCanJoinInsteadOfHow() {
        host("Ann", "Bea", typed = listOf("192.168.1.23"), reachable = false)

        compose.onNodeWithText("This phone is not on Wi-Fi, so nobody nearby can join. Connect it to Wi-Fi or turn on its hotspot.").assertExists()
        compose.onNodeWithText("Invite friends elsewhere").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Table not showing up", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsEnabled()
    }

    @Test
    fun aHostOnANetworkIsNotToldOtherwise() {
        host("Ann")

        compose.onNodeWithText("not on Wi-Fi", substring = true).assertDoesNotExist()
    }

    @Test
    fun aHostCanInviteFriendsElsewhere() {
        host("Ann")

        compose.onNodeWithText("Invite friends elsewhere").performClick()

        assertEquals(listOf<String?>(null), invited)
    }

    @Test
    fun aHostSharesAnInviteAsNothingButItsCode() {
        host("Ann", invitation = Invitation.Open("gamenight:AbC"))

        compose.onNodeWithText("Share invite").performClick()

        assertEquals("gamenight:AbC", sharedText())
    }

    @Test
    fun aHostWhoseRouterIsShutCanOpenItByHand() {
        host("Ann", invitation = Invitation.RouterShut(29453, "192.168.1.23"))

        compose.onNodeWithText("forward TCP port 29453 to 192.168.1.23", substring = true).assertExists()
        compose.onNodeWithText("Enter public address").performClick()
        compose.onNodeWithTag(PUBLIC_ADDRESS_TAG).performTextInput("192.168.1.1")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("That is not a public address.").assertExists()

        compose.onNodeWithTag(PUBLIC_ADDRESS_TAG).performTextReplacement("203.0.113.7")
        compose.onNodeWithText("Done").performClick()

        assertEquals(listOf<String?>("203.0.113.7"), invited)
    }

    @Test
    fun aHostWithNoPublicAddressIsToldSomeoneElseCanHost() {
        host("Ann", invitation = Invitation.RouterShut(29453, "192.168.1.23", noAddress = true))

        compose.onNodeWithText("for someone else to host", substring = true).assertExists()
    }

    @Test
    fun aHostWhoseRelayFailedIsToldWhyAndCanTryAgain() {
        host("Ann", invitation = Invitation.RouterShut(29453, "192.168.1.23", relayDown = "free.pinggy.io: timeout"))

        compose.onNodeWithText("did not work either: free.pinggy.io: timeout", substring = true).assertExists()
        compose.onNodeWithText("Try again").performClick()

        assertEquals(listOf<String?>(null), invited)
    }

    @Test
    fun everyoneIsListedInSeatOrderWithThePlayerOnThisPhoneMarked() {
        guest("Ann", "Bea", "Cy", seat = 2)

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        compose.onNodeWithTag(playerTag(Seat(2))).assertTextContains("Cy").assertTextContains("You")
    }

    @Test
    fun aGuestWithNoSeatInTheGameIsListedAsWaitingForOneAndToldTheyWillWatch() {
        compose.show { GuestLobby(lobby("Ann", "Bea").copy(seat = null, watchers = listOf("Eve"), watching = 0), returning = false, favorites = emptySet(), onVote = { _, _ -> }, onLeave = {}) }

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        compose.onNodeWithText("Waiting for a seat").assertExists()
        compose.onNode(hasText("Eve") and hasText("You")).assertExists()
        compose.onNodeWithText("War takes 2 players, so you will watch.").assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertExists()
    }

    @Test
    fun aHostIsToldHowToDealInThoseWaitingForASeat() {
        host("Ann", "Bea", "Cy", "Dan", watchers = listOf("Eve", "Fay"))

        compose.onNodeWithText("Waiting for a seat").assertExists()
        compose.onNodeWithText("Fay").assertExists()
        compose.onNodeWithText("War takes 4 players. Change game to deal Eve and Fay in.").assertExists()
        compose.onNodeWithText("The table is full.").assertDoesNotExist()
    }

    @Test
    fun aGuestWaitsForTheHostAndCannotDeal() {
        guest("Ann", "Bea")

        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertExists()
        compose.onNodeWithText("Deal").assertDoesNotExist()
    }

    @Test
    fun aGuestWithNoLineToItsHostIsToldItIsReconnectingAndCanLeave() {
        guest("Ann", "Bea", returning = true)

        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithText("Waiting for Ann to deal").assertDoesNotExist()
        compose.onNodeWithText("Leave").performClick()
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aHostCanReadHowItsGameIsPlayed() {
        host("Ann")

        readsHowToPlay()
    }

    @Test
    fun aGuestCanReadHowItsHostsGameIsPlayed() {
        guest("Ann", "Bea")

        readsHowToPlay()
    }

    private fun readsHowToPlay() {
        compose.onNodeWithText("How to play").performClick()
        compose.inDialog("Turn a card.").assertExists()
        compose.inDialog("House rules at this table").assertExists()
        compose.onNode(hasText("Jokers") and hasText("On") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Rounds") and hasText("All") and hasAnyAncestor(isDialog())).assertExists()

        compose.onNodeWithText("Close").performClick()
        compose.inDialog("Turn a card.").assertDoesNotExist()
        assertEquals(0, left)
    }

    @Test
    fun aHostSeesEveryHouseRuleAndCanChangeThem() {
        host("Ann")

        compose.onNode(hasText("Jokers") and hasText("On")).assertExists()
        compose.onNode(hasText("Rounds") and hasText("All")).assertExists()
        compose.onNodeWithText("Change").performClick()

        assertEquals(1, ruled)
    }

    @Test
    fun aGuestReadsWhatTheGameIsForAndEveryHouseRuleWithNothingToChange() {
        guest("Ann", "Bea")

        compose.onNodeWithText("Turn a card.").assertExists()
        compose.onNodeWithText("House rules at this table").assertExists()
        compose.onNode(hasText("Jokers") and hasText("On")).assertExists()
        compose.onNode(hasText("Rounds") and hasText("All")).assertExists()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun aHostWhoseAppDoesNotSayHowToPlayLeavesNothingToRead() {
        guest("Ann", "Bea", guide = Guide())

        compose.onNodeWithText("How to play").assertDoesNotExist()
    }

    @Test
    fun aHostAloneClosesItsTableWithoutBeingAsked() {
        host("Ann")

        compose.back()

        assertEquals(1, left)
    }

    @Test
    fun aHostWithGuestsIsAskedBeforeItsTableCloses() {
        host("Ann", "Bea")

        compose.back()
        compose.onNodeWithText("Close this table?").assertExists()
        compose.onNodeWithText("Stay").performClick()
        assertEquals(0, left)

        compose.onNodeWithText("Close table").performClick()
        compose.onNodeWithText("Closing it sends everyone home.").assertExists()
        compose.inDialog("Close table").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aGuestIsAskedBeforeLeaving() {
        guest("Ann", "Bea")

        compose.back()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Stay").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertDoesNotExist()
        assertEquals(0, left)

        compose.onNodeWithText("Leave").performClick()
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aGuestVotingOnTheNextGameIsAskedBeforeLeaving() {
        guest("Ann", "Bea", ballot = listOf(Candidate("Hearts")))
        compose.onNodeWithText("0 of 2 have voted").assertExists()

        compose.back()
        compose.onNodeWithText("Leave Ann's table?").assertExists()
        compose.onNodeWithText("Stay").performClick()
        compose.onNodeWithText("Leave Ann's table?").assertDoesNotExist()

        assertEquals(0, left)
    }

    @Test
    fun howTheNightStandsIsShownOnceAGameHasBeenPlayed() {
        var standings by mutableStateOf(emptyList<Standing>())
        compose.show { GuestLobby(lobby("Ann", "Bea", seat = 1, standings = standings), returning = false, favorites = emptySet(), onVote = { _, _ -> }, onLeave = {}) }
        compose.onNodeWithText("Tonight").assertDoesNotExist()

        standings = tonight

        compose.onNodeWithText("Tonight").assertExists()
        compose.onNodeWithContentDescription("Bea: 3 played, 2 won, 0 lost").assertExists()
        compose.onNodeWithContentDescription("Ann: 3 played, 1 won, 2 lost").assertExists()
        // Which is for the host to do
        compose.onNodeWithText("Clear").assertDoesNotExist()
    }

    @Test
    fun aHostClearsHowTheNightStands() {
        host("Ann", "Bea", standings = tonight)

        compose.onNodeWithText("Clear").performScrollTo().performClick()

        assertEquals(1, cleared)
    }
}
