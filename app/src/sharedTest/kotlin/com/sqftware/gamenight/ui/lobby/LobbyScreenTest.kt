package com.sqftware.gamenight.ui.lobby

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.Screen
import com.sqftware.gamenight.back
import com.sqftware.gamenight.breaksBetweenWords
import com.sqftware.gamenight.choose
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.filterBy
import com.sqftware.gamenight.games.avalon.Avalon
import com.sqftware.gamenight.games.bridge.Bridge
import com.sqftware.gamenight.games.clue.Clue
import com.sqftware.gamenight.games.euchre.Euchre
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.games.yahtzee.Yahtzee
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.lobby
import com.sqftware.gamenight.platform.Candidate
import com.sqftware.gamenight.platform.Goal
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.HouseRule
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Pick
import com.sqftware.gamenight.platform.Place
import com.sqftware.gamenight.platform.Prize
import com.sqftware.gamenight.platform.Standing
import com.sqftware.gamenight.platform.Tally
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seated
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.takeOff
import com.sqftware.gamenight.tap
import com.sqftware.gamenight.ui.SEARCH_TAG
import com.sqftware.gamenight.ui.SEAT_MORE_TAG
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
    private val toppedUp = mutableListOf<Int>()
    private var ruled = 0
    private val picked = mutableListOf<Pair<String, Pick>>()

    private val tonight = listOf(Standing("Bea", Tally(played = 3, won = 2)), Standing("Ann", Tally(played = 3, won = 1, lost = 2)))

    private val guide = Guide(listOf("Turn a card."), listOf(HouseRule.Switch("Jokers", on = true), HouseRule.Pick("Rounds", "All")))

    private val invited = mutableListOf<String?>()
    private val seatedMore = mutableListOf<Boolean>()
    private var setup by mutableStateOf<Screen.Setup?>(Screen.Setup(War, 1, Rules.DEFAULT))
    private var showsWaysIn by mutableStateOf(true)
    private val opened = mutableListOf<Intent>()

    private fun opening(context: Context) = object : ContextWrapper(context) {
        override fun startActivity(intent: Intent) {
            opened += intent
        }
    }

    private fun sharedText() = IntentCompat.getParcelableExtra(opened.single(), Intent.EXTRA_INTENT, Intent::class.java)?.getStringExtra(Intent.EXTRA_TEXT)

    private fun host(
        vararg players: String,
        addresses: List<String> = emptyList(),
        code: String? = null,
        reachable: Boolean = true,
        invitation: Invitation? = null,
        standings: List<Standing> = emptyList(),
        watchers: List<String> = emptyList(),
        out: Set<String> = emptySet(),
        picks: List<Int?> = emptyList(),
        game: Game<*>? = War,
        guide: Guide = this.guide,
        goal: Goal? = null,
        broke: List<String> = emptyList(),
        seatsMore: Boolean = false,
        phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() },
    ) {
        setup = game?.let { Screen.Setup(it, players.size, Rules.DEFAULT) }
        compose.show {
            DeviceConfigurationOverride(phone) {
                CompositionLocalProvider(LocalContext provides opening(LocalContext.current)) {
                    HostLobby(
                        lobby(*players, guide = guide, standings = standings).copy(game = setup?.game?.name, watchers = watchers, free = ((game?.seated(seatsMore)?.last ?: MOST_SEATED) - players.size).coerceAtLeast(0), out = out, teams = game?.let { it.teams(players.size.coerceIn(it.players), Rules.DEFAULT) }, picks = picks, goal = goal, broke = broke),
                        setup?.game,
                        setup?.rules ?: Rules.DEFAULT,
                        WaysIn(reachable, addresses, code, invitation, onInvite = { invited += it?.text }),
                        showsWaysIn,
                        onShowWaysIn = { showsWaysIn = it },
                        paused = emptyMap(),
                        onResume = {},
                        onRules = {
                            ruled++
                            setup = setup?.copy(rules = it)
                        },
                        onSeatMore = { seatedMore += it },
                        onChangeGame = {},
                        onVote = {},
                        onNight = {},
                        onDeal = { dealt++ },
                        onPick = { name, pick -> picked += name to pick },
                        onTopUp = { toppedUp += it },
                        onClear = { cleared++ },
                        onClose = { left++ },
                        onTell = {},
                    )
                }
            }
        }
    }

    private fun guest(vararg players: String, seat: Int = 1, guide: Guide = this.guide, returning: Boolean = false, ballot: List<Candidate>? = null) =
        guest(lobby(*players, seat = seat, guide = guide).copy(ballot = ballot), returning)

    private fun guest(place: Place, returning: Boolean = false) =
        compose.show { GuestLobby(place, returning, favorites = emptySet(), onVote = { _, _ -> }, onPick = { picked += place.me to it }, onLeave = { left++ }) }

    private fun assertCopies(shown: String, address: String = shown) {
        compose.onNodeWithText(shown).performScrollTo().assertContentDescriptionContains("Copy").performClick()

        assertEquals(address, compose.runOnIdle { ApplicationProvider.getApplicationContext<Context>().copiedText() })
    }

    @Test
    fun aHostAloneIsToldHowOthersJoinAndHowManyTheGameIsFor() {
        host("Ann")

        compose.onNodeWithText("Change game").assertExists()
        compose.onNodeWithText("In the room").assertExists()
        compose.onNodeWithText("Elsewhere").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertExists()
        compose.onNodeWithText("War is for 2 to 8+ players. Friends join on their own phones.").assertExists()
        compose.onAllNodesWithText("Empty seat").assertCountEquals(1)
        compose.onNodeWithText("Not found", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
    }

    @Test
    fun aHostWithNoGameYetIsToldThatFriendsCanJoinMeanwhile() {
        host("Ann", "Bea", game = null)

        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithText("Pick a game").assertIsEnabled()
        compose.onNodeWithText("Vote").assertIsEnabled()
        compose.onNodeWithText("Friends can join on their own phones while you pick a game.").assertExists()
        compose.onNodeWithText("In the room").assertExists()
        compose.onNodeWithText("Change game").assertDoesNotExist()
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
    }

    @Test
    fun aGuestWithNoGameYetIsToldThatTheHostIsPickingOne() {
        guest(lobby("Ann", "Bea", seat = 1).copy(game = null))

        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithText("Waiting for Ann to pick a game").assertExists()
        compose.onNodeWithText("How to play").assertDoesNotExist()
    }

    @Test
    fun aHostIsShownASeatForEachPlayerTheGameStillNeeds() {
        host("Ann", game = Hearts)

        compose.onAllNodesWithText("Empty seat").assertCountEquals(2)
        compose.onNodeWithText("Hearts is for 3 to 5 players. Friends join on their own phones.").assertExists()
    }

    @Test
    fun aGameForOneNumberOfPlayersSaysSo() {
        host("Ann", game = Bridge)

        compose.onNodeWithText("Bridge is for 4 players. Friends join on their own phones.").assertExists()
    }

    @Test
    fun aHostDealsAGameThatDealsHandsAndStartsAnyOther() {
        host("Ann", "Bea", "Cy", game = Yahtzee)

        compose.onNodeWithText("Start").assertIsEnabled()
        compose.onNodeWithText("Deal").assertDoesNotExist()

        for (game in listOf(War, Clue)) {
            setup = setup?.copy(game = game)
            compose.onNodeWithText("Deal").assertIsEnabled()
        }
    }

    @Test
    fun aHostCanCopyAnyAddressThatWorksInTheAppAndInABrowserAsALink() {
        host("Ann", addresses = listOf("http://192.168.1.23:29452/join", "http://10.0.0.5:4000/join"))

        compose.onNodeWithText("Not found, or on a computer?", substring = true).assertExists()
        assertCopies("192.168.1.23:29452", "http://192.168.1.23:29452/join")
        assertCopies("10.0.0.5:4000", "http://10.0.0.5:4000/join")
    }

    @Test
    fun aHostAlwaysShowsACodeToScan() {
        host("Ann", addresses = listOf("http://192.168.1.23:29452/join"), code = "http://192.168.1.23:29452/join")

        compose.onNodeWithText("On this Wi-Fi or hotspot: scan, or tap “Join a table”.").assertExists()
        compose.onNodeWithContentDescription("QR code for http://192.168.1.23:29452/join").performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(120.dp).assertHeightIsAtLeast(120.dp)
        compose.shoot("host-lobby-code")
    }

    @Test
    fun aHostWithNoPageToOpenHasNoCodeToShow() {
        host("Ann", addresses = listOf("192.168.1.23"))

        assertCopies("192.168.1.23")
        compose.onNodeWithContentDescription("QR code", substring = true).assertDoesNotExist()
        compose.onNodeWithText("scan, or tap", substring = true).assertDoesNotExist()
    }

    @Test
    fun howFriendsJoinIsShownUntilTheHostFoldsItAwayAndBack() {
        host("Ann", addresses = listOf("192.168.1.23"))

        compose.onNodeWithText("In the room").assertIsDisplayed()
        compose.onNodeWithText("How friends join").performClick()
        compose.onNodeWithText("In the room").assertDoesNotExist()
        compose.onNodeWithText("Elsewhere").assertDoesNotExist()

        compose.onNodeWithText("How friends join").performClick()
        compose.onNodeWithText("In the room").assertIsDisplayed()
        compose.onNodeWithText("Elsewhere").assertIsDisplayed()
    }

    @Test
    fun aHostAloneWithHowFriendsJoinFoldedSeesTheirWholeLobbyOnAPhoneWithoutScrolling() {
        hostOnAPhone("Ann")

        assertFitsFoldedWithoutScrolling()
    }

    @Test
    fun aHostWithAGuestAndHowFriendsJoinFoldedSeesTheirWholeLobbyOnAPhoneWithoutScrolling() {
        hostOnAPhone("Ann", "Bea")

        assertFitsFoldedWithoutScrolling()
    }

    private val hearts = Hearts.guide(Rules.DEFAULT)

    private fun hostOnAPhone(vararg players: String) = host(
        *players,
        addresses = listOf("http://192.168.1.23:29452/join"),
        code = "http://192.168.1.23:29452/join",
        game = Hearts,
        guide = hearts,
        phone = DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 891.dp)),
    )

    private fun assertFitsFoldedWithoutScrolling() {
        compose.onNodeWithText("How friends join").performClick()
        val scrolls = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()

        assertEquals(listOf(0f), scrolls.map { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }.distinct())
        compose.onNodeWithText("Keep score").assertIsDisplayed()
        compose.onNode(hasText(hearts.rules.last().label)).assertIsDisplayed()
        compose.onNodeWithText("Deal").assertIsDisplayed()
    }

    @Test
    fun aHostWithEnoughPlayersCanDealAndIsStillToldHowFriendsJoin() {
        host("Ann", "Bea")

        compose.onNodeWithText("War is for 2 to 8+ players. Friends join on their own phones.").assertExists()
        compose.onNodeWithText("Empty seat").assertDoesNotExist()
        compose.onNodeWithText("“Join a table”", substring = true).assertExists()
        compose.onNodeWithText("Deal").assertIsEnabled().performClick()

        assertEquals(1, dealt)
    }

    @Test
    fun aHostWhoseTableIsFullIsToldSoInsteadOfHowOthersJoin() {
        host("Ann", "Bea", "Cy", "Dee", addresses = listOf("192.168.1.23"), game = Kings)

        compose.onNodeWithText("The table is full.").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Not found", substring = true).assertDoesNotExist()
        compose.onNodeWithText("${Kings.name} is for", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Deal").assertIsEnabled()
    }

    @Test
    fun aHostOnNoNetworkIsToldNobodyCanJoinInsteadOfHow() {
        host("Ann", "Bea", addresses = listOf("192.168.1.23"), reachable = false)

        compose.onNodeWithText("This phone is not on Wi-Fi, so nobody nearby can join. Connect it to Wi-Fi or turn on its hotspot.").assertExists()
        compose.onNodeWithText("Send an invite").assertExists()
        compose.onNodeWithText("“Join a table”", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Not found", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("QR code", substring = true).assertDoesNotExist()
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

        compose.onNodeWithText("Send an invite").performScrollTo().performClick()

        assertEquals(listOf<String?>(null), invited)
    }

    @Test
    fun aHostSharesAnInviteAsNothingButItsCode() {
        host("Ann", invitation = Invitation.Open("gamenight:AbC"))

        compose.onNodeWithText("Share invite").performScrollTo().performClick()

        assertEquals("gamenight:AbC", sharedText())
    }

    @Test
    fun aHostWhoseRouterIsShutCanOpenItByHand() {
        host("Ann", invitation = Invitation.RouterShut(29453, "192.168.1.23"))

        compose.onNodeWithText("forward TCP port 29453 to 192.168.1.23", substring = true).assertExists()
        compose.onNodeWithText("Enter public address").performScrollTo().performClick()
        compose.onNodeWithTag(PUBLIC_ADDRESS_TAG).performTextInput("192.168.1.1")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("That is not a public address.").assertExists()

        compose.onNodeWithTag(PUBLIC_ADDRESS_TAG).performTextReplacement("203.0.113.7")
        compose.onNodeWithText("Done").performClick()

        assertEquals(listOf<String?>("203.0.113.7"), invited)
    }

    @Test
    fun whyARouterIsShutIsReadWholeBesideTheWaysToJoinInTheRoom() {
        val invitation = Invitation.RouterShut(29453, "192.168.1.23", relayDown = "free.pinggy.io: timeout")
        host("Ann", addresses = listOf("http://192.168.1.23:29452/join"), code = "http://192.168.1.23:29452/join", invitation = invitation, phone = DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 891.dp)))

        val top = { heading: String -> compose.onNodeWithText(heading).fetchSemanticsNode().positionInRoot.y }
        assertEquals(top("In the room"), top("Elsewhere"))

        val broken = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.layout }
            .filterNot { it.breaksBetweenWords }
            .map { it.layoutInput.text.text }
        assertEquals(emptyList<String>(), broken)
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
        compose.onNodeWithText("Try again").performScrollTo().performClick()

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
        guest(lobby("Ann", "Bea").copy(seat = null, watchers = listOf("Eve"), watching = 0))

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        compose.onNodeWithText("Sitting out").assertExists()
        compose.onNode(hasText("Eve") and hasText("You")).assert(isToggleable().not())
        compose.onNodeWithText("War takes 2 players, so you will watch.").assertExists()
        compose.onNodeWithText("Waiting for Ann to start").assertExists()
    }

    @Test
    fun aGuestTheHostHasSitOutIsToldSo() {
        guest(lobby("Ann", "Bea").copy(seat = null, watchers = listOf("Eve"), watching = 0, free = 1, out = setOf("Eve")))

        compose.onNodeWithText("You're sitting out War, so you will watch.").assertExists()
    }

    @Test
    fun aHostIsToldHowToSeatThoseWaitingAndUnchecksAGuestToSeatThem() {
        host("Ann", "Bea", "Cy", "Dan", watchers = listOf("Eve", "Fay"), game = Kings)

        compose.onNodeWithText("Sitting out").assertExists()
        compose.onNodeWithText("${Kings.name} takes 4 players. Uncheck someone to seat Eve and Fay, or change game.").assertExists()
        compose.onNodeWithText("The table is full.").assertDoesNotExist()
        compose.onNodeWithText("Fay").performScrollTo().assertIsOff().assertIsNotEnabled()

        compose.onNodeWithTag(playerTag(Seat(1))).assertIsOn().performClick()
        assertEquals(listOf("Bea" to Pick(sitsOut = true)), picked)
    }

    @Test
    fun aHostHasMorePlayThanAGameIsMeantFor() {
        val eight = Array(8) { "Player $it" }
        host(*eight, watchers = listOf("Eve"))

        compose.onNodeWithText("War is meant for up to 8 players. Allow more to seat Eve.").assertExists()
        compose.onNodeWithText("Allow up to $MOST_SEATED players").performScrollTo().assertIsOff().performClick()
        assertEquals(listOf(true), seatedMore)
    }

    @Test
    fun aHostHasNoMorePlayAgain() {
        host("Ann", "Bea", seatsMore = true)

        compose.onNodeWithText("War is for 2 to $MOST_SEATED players. Friends join on their own phones.").assertExists()
        compose.onNodeWithTag(SEAT_MORE_TAG).performScrollTo().assertIsOn().performClick()
        assertEquals(listOf(false), seatedMore)
    }

    @Test
    fun aGameWhosePiecesAreForSoManyOffersNoMore() {
        host("Ann", "Bea", game = Kings)

        compose.onNodeWithText("${Kings.name} is for 2 to 4 players. Friends join on their own phones.").assertExists()
        compose.onNodeWithTag(SEAT_MORE_TAG).assertDoesNotExist()
    }

    @Test
    fun aHostChecksAGuestWhoSitsOutWhileThereIsASeatAndUnchecksThemself() {
        host("Ann", "Bea", watchers = listOf("Cy"), out = setOf("Cy"))

        compose.onNodeWithText("Cy").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag(playerTag(Seat(0))).assertIsOn().performClick()
        assertEquals(listOf("Cy" to Pick(), "Ann" to Pick(sitsOut = true)), picked)
    }

    @Test
    fun aHostWhoSitsOutWithOneGuestIsNotAlone() {
        host("Bea", watchers = listOf("Ann"), out = setOf("Ann"))

        compose.onNodeWithText("Vote").performScrollTo().assertIsEnabled()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Closing it sends everyone home.").assertExists()
        assertEquals(0, left)
    }

    @Test
    fun aHostPicksTheTeamOfEachPlayerOrHasAnyoneSitOut() {
        host("Ann", "Bea", "Cy", "Dee", game = Euchre, picks = listOf(0, null, null, null))

        compose.onNodeWithTag(pickTag("Ann")).performScrollTo().assertTextContains("Team 1").performClick()
        compose.onNodeWithText("Team 2").performClick()

        compose.onNodeWithTag(pickTag("Bea")).performScrollTo().assertTextContains("Random").performClick()
        compose.onNodeWithText("Sit out").performClick()

        assertEquals(listOf("Ann" to Pick(team = 1), "Bea" to Pick(sitsOut = true)), picked)
    }

    @Test
    fun aHostCannotDealWhileMoreAreOnATeamThanItMayHave() {
        host("Ann", "Bea", "Cy", "Dee", game = Euchre, picks = listOf(0, 0, 0, null))

        compose.onNodeWithText("Team 1 can have only 2 players.").assertExists()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
    }

    @Test
    fun aGuestWhoSitsOutCanComeBackEvenOnceTheGameHasNoTeams() {
        val place = lobby("Ann", "Cy", "Dee").copy(seat = null, watchers = listOf("Bea"), watching = 0, out = setOf("Bea"), free = 1)
        guest(place)

        compose.onNodeWithText("Bea").performScrollTo().assertIsOff().performClick()

        assertEquals(listOf("Bea" to Pick()), picked)
    }

    @Test
    fun aGuestPicksTheirOwnTeamAndIsShownTheOthers() {
        val place = lobby("Ann", "Bea", "Cy", "Dee", seat = 1).copy(teams = teamsAcross(2, each = 2), picks = listOf(1, null, null, null))
        guest(place)

        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Team 2")
        compose.onNodeWithTag(pickTag("Ann")).assertDoesNotExist()
        compose.onNodeWithTag(pickTag("Bea")).performClick()
        compose.onNodeWithText("Team 1").performClick()

        assertEquals(listOf("Bea" to Pick(team = 0)), picked)
    }

    @Test
    fun aGuestWaitsForTheHostAndCannotDeal() {
        guest("Ann", "Bea")

        compose.onNodeWithText("Ann's table").assertExists()
        compose.onNodeWithText("Waiting for Ann to start").assertExists()
        compose.onNodeWithText("Deal").assertDoesNotExist()
    }

    @Test
    fun aGuestWithNoLineToItsHostIsToldItIsReconnectingAndCanLeave() {
        guest("Ann", "Bea", returning = true)

        compose.onNodeWithText("Reconnecting…").assertExists()
        compose.onNodeWithText("Waiting for Ann to start").assertDoesNotExist()
        compose.tap("Back")
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    @Test
    fun aHostCanReadHowItsGameIsPlayedByTheHouseRulesChosen() {
        host("Ann")
        compose.onNodeWithTag("war.jokers").performScrollTo().performClick()

        compose.onNodeWithText("How to play").performClick()
        compose.onNode(hasText("Jokers") and hasText("On") and hasAnyAncestor(isDialog())).assertExists()
        compose.closeOverAll()
        assertEquals(0, left)
    }

    @Test
    fun aGuestCanReadHowItsHostsGameIsPlayed() {
        guest("Ann", "Bea")

        compose.onNodeWithText("How to play").performClick()
        compose.inDialog("Turn a card.").assertExists()
        compose.inDialog("House rules at this table").assertExists()
        compose.onNode(hasText("Jokers") and hasText("On") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Rounds") and hasText("All") and hasAnyAncestor(isDialog())).assertExists()

        compose.closeOverAll()
        compose.inDialog("Turn a card.").assertDoesNotExist()
        assertEquals(0, left)
    }

    @Test
    fun aHostChangesAHouseRuleRightThere() {
        host("Ann")

        compose.onNodeWithTag("war.jokers").performScrollTo().assertIsOff().performClick()

        assertEquals(1, ruled)
    }

    @Test
    fun aHostChoosesWhatIsForMorePlayersBeforeTheyCome() {
        val choice = Avalon.evilOption.choices.first { Avalon.evilOption.limit(it, players = 5) != null }
        host("Ann", game = Avalon)

        compose.choose(Avalon.evilOption.key, choice)

        compose.onNodeWithTag(Avalon.evilOption.key).assertTextEquals(Avalon.evilOption.said(choice))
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

        compose.tap("Back")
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

        compose.tap("Back")
        compose.inDialog("Leave").performClick()

        assertEquals(1, left)
    }

    /** Games for two, for three or more and for either, the second with a vote. */
    private val ballot = listOf(
        Candidate("Chess", fewest = 2, most = 2),
        Candidate("Hearts", setOf(Seat(0)), fewest = 3, most = 6),
        Candidate("Golf", fewest = 2, most = 8),
        Candidate("Yahtzee", medium = PieceKind.DIE),
    )

    private fun shownOfTheBallot() = ballot.map { it.game }.filter { compose.shows(it) }

    @Test
    fun aGuestFiltersTheVoteByPlayersButSeesEveryGameWithVotes() {
        guest("Ann", "Bea", ballot = ballot)
        assertEquals(listOf("Chess", "Golf"), shownOfTheBallot())

        compose.filterBy("3")
        assertEquals(listOf("Hearts", "Golf"), shownOfTheBallot())
        compose.takeOff("3 players")
        assertEquals(listOf("Chess", "Hearts", "Golf"), shownOfTheBallot())

        compose.filterBy("2")
        compose.onNodeWithText("Voted").performClick()
        assertEquals(listOf("Hearts"), shownOfTheBallot())
    }

    @Test
    fun aVotesFilterGoesByThoseSeatedUntilAGuestChoosesAndAgainInTheNextVote() {
        var place by mutableStateOf(lobby("Ann", "Bea", seat = 1).copy(ballot = ballot))
        compose.show { GuestLobby(place, returning = false, favorites = emptySet(), onVote = { _, _ -> }, onPick = {}, onLeave = {}) }
        compose.onNodeWithText("2 players").assertExists()

        compose.filterBy("Easy")
        place = place.copy(players = listOf("Ann", "Bea", "Cy"))
        compose.onNodeWithText("3 players").assertExists()

        compose.filterBy("4")
        place = place.copy(players = listOf("Ann", "Bea"))
        compose.onNodeWithText("4 players").assertExists()

        place = place.copy(ballot = null)
        compose.waitForIdle()
        place = place.copy(ballot = ballot)
        compose.onNodeWithText("2 players").assertExists()
        compose.onNodeWithText("Easy").assertDoesNotExist()
    }

    @Test
    fun aVoteIsNarrowedByWhatItsGamesAreLikeWhereItsHostSays() {
        guest("Ann", "Bea", ballot = listOf(Candidate("Hearts", length = Length.LONG, difficulty = Difficulty.EASY), Candidate("Golf", length = Length.SHORT, difficulty = Difficulty.EASY), Candidate("War")))

        compose.filterBy("Short")

        compose.onNodeWithText("Golf").assertExists()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Hearts").assertDoesNotExist()
    }

    @Test
    fun aVoteWhoseFilterLeavesNothingSaysSoAndNotThatNobodyVoted() {
        guest("Ann", "Bea", ballot = listOf(Candidate("Hearts", length = Length.LONG, difficulty = Difficulty.EASY), Candidate("Yahtzee", medium = PieceKind.DIE, length = Length.LONG, difficulty = Difficulty.EASY)))
        compose.onNodeWithText("Dice").performClick()

        compose.filterBy("Short")
        compose.onNodeWithText("No games match.").assertExists()
        compose.onNodeWithText("No votes yet.").assertDoesNotExist()

        compose.takeOff("Short")
        compose.onNodeWithText("Yahtzee").assertIsDisplayed()
    }

    @Test
    fun aVoteListsTheGamesFewKnowApartUntilTheyHaveVotes() {
        guest("Ann", "Bea", ballot = listOf(Candidate("Hanabi", setOf(Seat(0)), isNiche = true), Candidate("Hearts"), Candidate("Yahtzee", medium = PieceKind.DIE)))
        compose.onNodeWithText("Extra games for nerds").assertExists()

        compose.onNodeWithText("Voted").performClick()
        compose.onNodeWithText("Hanabi").assertExists()
        compose.onNodeWithText("Extra games for nerds").assertIsNotDisplayed()
    }

    @Test
    fun aVoteIsOnTheGamesSearchedFor() {
        guest("Ann", "Bea", ballot = listOf(Candidate("Hearts"), Candidate("Golf")))

        compose.onNodeWithTag(SEARCH_TAG).performTextInput("gol")

        compose.onNodeWithText("Golf").assertExists()
        compose.onNodeWithText("Hearts").assertDoesNotExist()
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
        compose.show { GuestLobby(lobby("Ann", "Bea", seat = 1, standings = standings), returning = false, favorites = emptySet(), onVote = { _, _ -> }, onPick = {}, onLeave = {}) }
        compose.onNodeWithText("Tonight").assertDoesNotExist()

        standings = tonight

        compose.onNodeWithText("Tonight").assertExists()
        compose.onNodeWithContentDescription("Bea: 3 played, 2 won, 0 lost").assertExists()
        compose.onNodeWithContentDescription("Ann: 3 played, 1 won, 2 lost").assertExists()
        // Which is for the host to do
        compose.onNodeWithText("Clear").assertDoesNotExist()
    }

    @Test
    fun aHostGivesEveryoneMoreToPlayWithOnANightForMoney() {
        host("Ann", "Bea", standings = tonight, goal = Goal(Prize.MONEY, target = 220_000, buyIn = 5_000, start = 120_000))

        compose.onNodeWithText("Everyone starts with $120,000. A game costs $5,000", substring = true).assertExists()
        compose.onNodeWithText("First to $220,000 wins the night.", substring = true).assertExists()
        compose.onNodeWithText("Top up").performScrollTo().performClick()
        compose.onNodeWithText("$50,000 each").performClick()
        assertEquals(listOf(50_000), toppedUp)
    }

    @Test
    fun theTargetsOfANightGoUpWithEveryTopUp() {
        var picked: Goal? = null
        compose.show { GoalScreen(Goal(Prize.MONEY, target = 220_000, start = 120_000), onPlay = { picked = it }, onBack = {}) }

        compose.onNodeWithText("First to $220,000 wins the night.").assertExists()
        compose.onNodeWithText("$320k").performClick()
        compose.onNodeWithText("$5k").performClick()
        compose.onNodeWithText("Save").performClick()

        assertEquals(Goal(Prize.MONEY, target = 320_000, buyIn = 5_000, start = 120_000), picked)
    }

    @Test
    fun aNightForPlacesHasNothingToTopUp() {
        host("Ann", "Bea", standings = tonight, goal = Goal())

        compose.onNodeWithText("Change").assertExists()
        compose.onNodeWithText("Top up").assertDoesNotExist()
    }

    @Test
    fun aGameIsNotDealtToWhoeverCannotBuyIn() {
        host("Ann", "Bea", goal = Goal(Prize.MONEY), broke = listOf("Bea"))

        compose.onNodeWithText("Bea can't buy in. Top everyone up, or have them sit out.").assertExists()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
    }

    @Test
    fun aHostClearsHowTheNightStands() {
        host("Ann", "Bea", standings = tonight)

        compose.onNodeWithText("Clear").performScrollTo().performClick()

        assertEquals(1, cleared)
    }
}
