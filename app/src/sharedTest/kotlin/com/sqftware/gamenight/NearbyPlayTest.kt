package com.sqftware.gamenight

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.Neighborhood
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Parting
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.lobby.playerTag
import com.sqftware.gamenight.ui.visit.ADDRESS_TAG
import com.sqftware.gamenight.ui.visit.INVITE_TAG
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Play between phones nearby, from each side of the table and through everything that can go wrong on the way. */
@RunWith(AndroidJUnit4::class)
class NearbyPlayTest : PhonesNearby() {
    private fun GameNightModel.gathers() = does { (screen as Screen.Hosting).table.gather() }

    /** A few rounds of War, until the phone that is drawn, in [here], has a card to turn. */
    private fun playAWhile(here: Seat, other: GameNightModel) {
        var moves = 0

        compose.playUntil(over = { moves > 5 && compose.shows("Turn a card") }) { playsOn(here, other).also { if (it) moves++ } }
    }

    @Test
    fun aHostOpensATableDealsToItsGuestsAgainAndAgainAndClosesIt() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)

        hostByTouch()
        compose.onNodeWithText("Deal").assertIsNotEnabled()
        awaitText(ann.typed())
        assertEquals("War", theTable().sign?.game)
        shoot("host-lobby-alone")

        bea.joins()
        awaitText("Bea")
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextContains("Ann").assertTextContains("You")
        shoot("host-lobby-one-guest")
        compose.onNodeWithText("Deal").assertIsEnabled().performClick()
        awaitDescribed("Ann: Deck, 26 cards")

        playAWhile(here = Seat(0), other = bea)
        shoot("host-turn")
        compose.turnACard(Seat(0))
        shoot("host-table")
        compose.back()
        shoot("host-leave-game")
        tap("Keep playing")

        playToTheEnd(here = Seat(0), other = bea)
        compose.onNodeWithText("1st", substring = true).assertExists()
        shoot("host-game-over")
        tap("Past games")
        await("the game just played") { compose.shows(hasText("War") and hasText("1st")) }
        compose.closeOverAll()
        tap("Play again")
        await("a new deal") { !compose.shows("Game over") }

        compose.openAtTable("Past games")
        await("the game with Bea, who is at the table") { compose.shows(hasText("War") and hasText("1st")) && compose.shows(hasText("Bea") and isSelected()) }
        shoot("history-at-the-table")
        compose.closeOverAll()
        compose.onAllNodesWithContentDescription("Deck, 26 cards", substring = true).assertCountEquals(2)

        playToTheEnd(here = Seat(0), other = bea)
        tap("Back to the lobby")
        awaitText("Change game")
        compose.onNodeWithText("How friends join").assertExists()
        compose.onNodeWithText("In the room").assertDoesNotExist()
        fun standings() = bea.visit().place?.standings.orEmpty()
        await("Bea to hear how the night stands") { standings().map { it.tally.played } == listOf(2, 2) }
        val standings = standings()
        standings.forEach { (name, tally) -> awaitDescribed("$name: 2 played, ${tally.won} won, ${tally.lost} lost") }
        compose.onNodeWithContentDescription("${standings.last().player}: 2 played", substring = true).performScrollTo()
        shoot("host-lobby-standings")
        phone("Bartholomew Fitzgerald").joins()
        phone("Cy").joins()
        awaitText("Cy")
        shoot("host-lobby-full")
        tap("Deal")
        awaitDescribed("Ann: Deck, 13 cards")
        shoot("host-table-of-four")

        // Ended for everyone, and the table kept
        compose.back()
        tap("End game")
        awaitText("Change game")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextEquals("Bea")
        await("the cards put away on Bea's phone") { bea.link() == null }
        assertNull(bea.visit().parted)

        tap("Back")
        shoot("host-close-table")
        compose.inDialog("Close table").performClick()
        awaitDescribed("Your stats")
        await("Bea to be told the table closed") { bea.visit().parted == Parting.ENDED }
        assertEquals(emptyList<OpenTable>(), tables())

        // The game that was put away is not among them
        tap("Your stats")
        val anns = standings.single { it.player == "Ann" }.tally
        awaitDescribed("War: 2 played, ${anns.won} won, ${anns.lost} lost")
        shoot("stats")
        tap("Back")

        // Whoever comes to the next table is not shown how these did
        hostByTouch()
        awaitText("Change game")
        compose.onNodeWithText("Keep score").assertExists()
        compose.onNodeWithText("Clear").assertDoesNotExist()
    }

    @Test
    fun aGuestFindsATableIsDealtInPlaysToTheEndAndSeesTheTableClose() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)

        tap("Join a table")
        compose.onNodeWithText("Looking for tables nearby…").assertExists()
        shoot("find-looking")
        compose.mainClock.advanceTimeBy(10_000)
        shoot("find-nothing-yet")

        ann.hostsWar()
        openTable("Bartholomew Fitzgerald") { awaitCancellation() }
        awaitText("Ann's table")
        awaitText("Bartholomew Fitzgerald's table")
        shoot("find-tables")
        tap("Bartholomew Fitzgerald's table")
        shoot("joining")
        tap("Cancel")

        joinByTouch("Ann")
        awaitText("Waiting for Ann to start")
        compose.onNodeWithTag(playerTag(Seat(0))).assertTextEquals("Ann")
        compose.onNodeWithTag(playerTag(Seat(1))).assertTextContains("Bea").assertTextContains("You")
        compose.onNodeWithText("Deal").assertDoesNotExist()
        shoot("guest-lobby")
        tap("Back")
        shoot("guest-leave-lobby")
        tap("Stay")

        goOutOfRange()
        awaitText("Reconnecting…")
        shoot("guest-lobby-reconnecting")
        neighborhood.cannotReach = false
        awaitText("Waiting for Ann to start")

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        playAWhile(here = Seat(1), other = ann)
        compose.turnACard(Seat(1))
        shoot("guest-table")
        compose.back()
        shoot("guest-leave-game")
        tap("Keep playing")

        playToTheEnd(here = Seat(1), other = ann)
        compose.onNodeWithText("1st", substring = true).assertExists()
        compose.onNodeWithText("Play again").assertDoesNotExist()
        shoot("guest-game-over")

        ann.gathers()
        await("the lobby again") { !compose.shows("Game over") && compose.shows("Waiting for Ann to start") }

        ann.does { home() }
        awaitText("Ann closed the table.")
        shoot("parted-ended")
        tap("OK")
        compose.onNodeWithContentDescription("Your stats").assertExists()
    }

    @Test
    fun everyPhoneAtATablePlaysMusicButOnlyInSightAndIfItsPlayerWantsIt() {
        val ann = phone("Ann")
        val bea = phone("Bea")

        show(ann)
        assertFalse("music at home", music.isPlaying)
        hostByTouch()
        await("music at the table") { music.isPlaying }

        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertFalse("music out of sight", music.isPlaying)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        await("music back in sight") { music.isPlaying }

        val timesStarted = music.timesStarted
        ann.does { change(cues.copy(musicVolume = 0.2f)) }
        await("the music turned down") { music.volume == 0.2f }
        assertEquals("the same music goes on", timesStarted, music.timesStarted)
        ann.does { change(cues.copy(music = Mood.INTENSE)) }
        await("the music more intense") { music.playing == Mood.INTENSE }
        ann.does { change(cues.copy(music = null)) }
        await("the music off") { !music.isPlaying }

        show(bea)
        joinByTouch("Ann")
        awaitText("Waiting for Ann to start")
        await("music on a guest's phone") { music.isPlaying }
        bea.does { change(cues.copy(music = null)) }
        await("the guest's music off") { !music.isPlaying }
        bea.does { change(cues.copy(music = Mood.CALM)) }
        await("the guest's music on again") { music.isPlaying }

        ann.does { home() }
        awaitText("Ann closed the table.")
        await("no music without a table") { !music.isPlaying }
    }

    @Test
    fun aNewSoundVolumeIsHeardAsItIsChosen() {
        val ann = phone("Ann")
        show(ann)
        compose.waitForIdle()
        assertEquals("before", emptyList<Float>(), given.volumes)

        ann.does { change(cues.copy(soundVolume = 0.2f)) }
        compose.waitForIdle()
        ann.does { change(cues.copy(vibration = false)) }
        compose.waitForIdle()

        assertEquals("after", listOf(0.2f), given.volumes)
    }

    @Test
    fun aReminderAskedForDuringATurnComesInThatTurnWhateverElseIsChanged() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()
        ann.deals()
        await("Bea's card") { bea.turnsACard() }
        await("Ann's turn") { ann.showing()?.toAct == setOf(Seat(0)) }
        compose.waitForIdle()
        assertEquals("before", 1, given.felt.count { it == Cue.YOUR_TURN })

        compose.openAtTable("Settings")
        tap("20 sec")
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(10_000)
        ann.does { change(cues.copy(soundVolume = 0.2f)) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(10_500)

        assertEquals("after", 2, given.felt.count { it == Cue.YOUR_TURN })
    }

    @Test
    fun aPlayerWhosePhoneIsOnNoNetworkIsToldUntilItIsOnOne() {
        neighborhood.reachable.value = false
        show(phone("Ann"))

        tap("Join a table")
        awaitText("This phone is not on Wi-Fi.")
        neighborhood.reachable.value = true
        awaitText("Looking for tables nearby…")

        tap("Back")
        hostByTouch()
        neighborhood.reachable.value = false
        await("word that nobody nearby can join") { compose.shows(hasText("nobody nearby can join", substring = true)) }
        assertEquals("the table stays open", "War", theTable().sign?.game)
        neighborhood.reachable.value = true
        await("how to join again") { compose.shows(hasText("“Join a table”", substring = true)) }
    }

    @Test
    fun aTableIsReachedByTypingWhatItsHostsLobbySaysAndWhatWasTypedWrongIsThereToBePutRight() {
        val ann = phone("Ann")
        val address = compose.onNodeWithTag(ADDRESS_TAG)
        show(phone("Bea"))

        tap("Join a table")
        tap("Enter an address")
        address.performTextInput("192.168.1")
        shoot("find-address", KEYBOARD)
        tap("Join")
        compose.onNodeWithText("That is not an address", substring = true).assertExists()
        shoot("find-address-unread")

        address.performTextReplacement("10.0.0.9")
        tap("Join")
        awaitText("Could not reach the table at 10.0.0.9.")
        shoot("parted-unreachable-typed")
        tap("OK")

        ann.hostsWar()
        val typed = ann.typed()
        tap("Enter an address")
        address.assertTextContains("10.0.0.9")
        address.performTextReplacement(typed)
        tap("Join")

        // What nothing but the host's answer could have told it: whose table this is, and the game played there
        awaitText("Waiting for Ann to start")
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Ann's table").assertExists()

        // Not for the next search, which may be for another table
        tap("Back")
        compose.inDialog("Leave").performClick()
        tap("Join a table")
        tap("Enter an address")
        compose.onNodeWithText(typed).assertDoesNotExist()
    }

    @Test
    fun aGuestWhoComesDuringAGameWatchesItAndIsDealtIntoTheNext() {
        val ann = phone("Ann")
        val eve = phone("Eve")
        show(eve)
        ann.hostsWar()
        phone("Bea").joins()
        ann.deals()

        joinByTouch("Ann")
        awaitText("You're in the next game")
        compose.onNodeWithText("Watching").assertExists()

        ann.gathers()
        ann.deals()
        await("Eve's seat") { eve.link()?.seat == Seat(2) }
    }

    @Test
    fun aGuestTurnedAwayIsToldWhyAndIsBackAtTheTables() {
        val ann = phone("Ann")
        // Anyone else would wait for a seat, or watch
        show(phone("Dee"))
        ann.hosts(Kings)
        listOf("Bea", "Cy", "Dee").forEach { phone(it).joins() }
        // What a host says to a phone whose app is too old or too new for it, which two copies of one app never are
        openTable("Flo") { line -> line.send("""{"type":"parted","why":"OTHER_VERSION"}""") }

        fun assertTurnedAway(host: String, why: String, picture: String) {
            awaitText("$host's table")
            tap("$host's table")
            awaitText(why)
            shoot(picture)
            tap("OK")
            compose.onNodeWithText("Scan the host's code").assertExists()
        }

        tap("Join a table")
        assertTurnedAway("Ann", "Ann's table is full.", "parted-full")
        ann.deals()
        assertTurnedAway("Ann", "A game is under way at Ann's table.", "parted-under-way")
        assertTurnedAway("Flo", "This phone and Flo's have different versions of Game Night.", "parted-other-version")
        neighborhood.cannotReach = true
        assertTurnedAway("Ann", "Could not reach Ann's table.", "parted-unreachable")
    }

    /** Bea loses a seat mid-game as [lost] has it and gets it back as [found] has it, to see what Ann did meanwhile and play on. */
    private fun getsItsSeatBack(bea: GameNightModel = phone("Bea"), lost: () -> Unit, found: () -> Unit) {
        val ann = phone("Ann")
        show(bea)
        ann.hostsWar()
        joinByTouch("Ann")
        awaitText("Waiting for Ann to start")
        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        assertTrue(compose.turnACard(Seat(1)))
        awaitDescribed("Bea: Deck, 25 cards")

        lost()
        ann.turnsACard()
        found()

        awaitDescribed("Ann: Deck, 25 cards")
        compose.playUntil(over = { !compose.shows(hasContentDescription("Bea: Deck, 25 cards")) }) { playsOn(Seat(1), ann) }
    }

    @Test
    fun aGuestWhoseLineDropsMidGameStaysAtTheTableAndGetsItsSeatBackByItself() = getsItsSeatBack(
        lost = {
            goOutOfRange()
            awaitText("Reconnecting…")
            shoot("guest-reconnecting")
        },
        found = {
            neighborhood.cannotReach = false
            await("Bea to be back") { !compose.shows("Reconnecting…") }
        },
    )

    @Test
    fun aGuestWhoGaveUpReconnectingGetsItsSeatBackByRejoining() = getsItsSeatBack(
        // Too little to ask even once for a seat that is lost
        phone("Bea", patience = 1.seconds),
        lost = {
            goOutOfRange()
            awaitText("Lost the connection to Ann's table.")
            shoot("parted-lost")

            // Nor can it be asked for too soon, while the table still cannot be reached
            compose.onNodeWithText("Rejoin").assertIsNotEnabled()
        },
        found = {
            neighborhood.cannotReach = false
            rejoin("Rejoin")
        },
    )

    @Test
    fun aGuestWhoLeftAGameOnPurposeGetsItsSeatBackByFindingTheTableAgain() = getsItsSeatBack(
        lost = {
            compose.back()
            tap("Leave")
        },
        found = { joinByTouch("Ann") },
    )

    @Test
    fun aGuestWhoseAppWasKilledMidGameGetsItsSeatBackFromHome() {
        val seat = TestStore()
        val killed = phone("Bea", seat = seat)

        getsItsSeatBack(
            killed,
            lost = {
                show(phone("Bea", seat = seat))
                killed.viewModelScope.cancel()
                awaitText("Rejoin Ann's table")
                compose.onNodeWithText("Join Ann's table?").assertDoesNotExist()
                shoot("home-rejoin")
            },
            found = { rejoin("Rejoin Ann's table") },
        )
    }

    @Test
    fun aHostWhoseAppWasKilledMidGameGoesOnWithItFromHome() {
        val journals = TestJournals()
        val killed = phone("Ann", journals = journals)
        val bea = phone("Bea")
        show(killed)
        killed.hostsWar()
        bea.joins()
        killed.deals()
        awaitDescribed("Ann: Deck, 26 cards")
        assertTrue(compose.turnACard(Seat(0)))
        awaitDescribed("Ann: Deck, 25 cards")

        goOutOfRange()
        show(phone("Ann", journals = journals))
        killed.viewModelScope.cancel()
        awaitText("Resume War")
        shoot("home-resume")
        neighborhood.cannotReach = false
        tap("Resume War")

        awaitDescribed("Ann: Deck, 25 cards")
        awaitText("Bea is offline")
        bea.does { home() }
        bea.joins()
        await("Bea to be back") { !compose.shows("Bea is offline") }
        bea.turnsACard()
        compose.playUntil(over = { !compose.shows(hasContentDescription("Ann: Deck, 25 cards")) }) { playsOn(Seat(0), bea) }
    }

    @Test
    fun aPausedGameGoesOnFromTheLobbyWithAnyoneThereWithoutASeatInItWatching() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        val cy = phone("Cy")
        show(ann)
        hostByTouch()
        bea.joins()
        tap("Deal")
        assertTrue(compose.turnACard(Seat(0)))
        awaitDescribed("Ann: Deck, 25 cards")

        compose.openAtTable("Pause or end game")
        tap("Pause game")
        awaitText("With Bea")
        shoot("lobby-paused")
        await("the cards put away on Bea's phone") { bea.link() == null }

        cy.joins()
        awaitText("With Bea · Cy will watch")
        shoot("lobby-paused-watching")
        tap("Resume War")
        awaitDescribed("Ann: Deck, 25 cards")
        await("the cards back on Bea's phone") { bea.turnsACard() }
        await("Cy watching") { cy.link()?.let { it.seat == null } == true }
    }

    @Test
    fun aHostRestartsAGameForEveryone() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()
        tap("Deal")
        assertTrue(compose.turnACard(Seat(0)))
        awaitDescribed("Ann: Deck, 25 cards")
        val before = bea.link()

        compose.back()
        tap("Restart game")

        awaitDescribed("Ann: Deck, 26 cards")
        await("the new deal on Bea's phone") { bea.link().let { it != null && it !== before } }
        await("Bea to play on") { bea.turnsACard() }
        awaitDescribed("Bea: Deck, 25 cards")
    }

    @Test
    fun aLobbyOffersAGamePausedElsewhereOnlyOnceSomeoneWithASeatInItIsThere() {
        val ann = phone("Ann")
        show(ann)
        ann.hostsWar()
        phone("Dan").joins()
        ann.deals()
        ann.does { home() }
        awaitText("Resume War")

        hostByTouch()
        phone("Bea").joins()
        awaitText("Bea")
        compose.onNodeWithText("Resume War").assertDoesNotExist()

        phone("Dan").joins()
        awaitText("With Dan · Bea will watch")
    }

    @Test
    fun aGuestGoneFromAFullTableIsOfflineToEveryoneElseUntilItIsBack() {
        val ann = phone("Ann")
        val guests = listOf("Bea", "Cy", "Dee", "Eve").map { phone(it) }
        val (bea, _, dee) = guests
        val players = (listOf(ann) + guests).zip(sensiblePlayers(5))
        ann.hosts(Shithead)
        guests.forEach { it.joins() }
        ann.deals()
        guests.forEach { guest -> await("a game for ${guest.name}") { guest.link() != null } }

        // All choose their cards at once, and Dee is gone before choosing
        dee.does { home() }
        await("everyone else to choose") {
            players.forEach { (phone, player) -> if (phone !== dee) phone.plays(player) }
            ann.showing()?.toAct == setOf(Seat(3))
        }

        show(ann)
        awaitText("Dee is offline")
        compose.onNodeWithText("Pause or end game").assertExists()
        shoot("host-table-away")

        show(bea)
        awaitText("Dee is offline")
        shoot("guest-table-away")
        compose.tap("How to play")
        shoot("table-how-to-play")
        compose.closeOverAll()

        dee.joins()
        await("Dee to be back") { !compose.shows("Dee is offline") }
    }

    @Test
    fun theHouseRulesAHostChoseReachAGuestsLobbyAndTable() {
        val ann = phone("Ann")
        val chosen = hasText("Cards face down in a war") and hasText("1")
        show(phone("Bea"))
        ann.does {
            setUp(War, rules = Rules.DEFAULT.with(War.stakeOption, 1))
            host(screen as Screen.Setup)
        }
        joinByTouch("Ann")
        awaitText("Waiting for Ann to start")
        compose.onNode(chosen).assertExists()

        tap("How to play")
        compose.onNodeWithText("The tied players each lay a card face down", substring = true).assertExists()
        compose.onNode(chosen and hasAnyAncestor(isDialog())).assertExists()
        shoot("lobby-how-to-play")
        compose.closeOverAll()

        ann.deals()
        awaitDescribed("Bea: Deck, 26 cards")
        compose.tap("How to play")
        compose.onNode(chosen).assertExists()
    }

    @Test
    fun aTableOpenedNearbyIsOfferedAtHomeUntilThePlayerHasBeenThere() {
        val ann = phone("Ann")
        show(phone("Bea"))

        ann.hostsWar()
        awaitText("Join Ann's table?")
        shoot("home-table-opened")
        compose.inDialog("Join").performClick()
        awaitText("Waiting for Ann to start")

        tap("Back")
        compose.inDialog("Leave").performClick()
        awaitDescribed("Your stats")
        compose.waitForIdle()
        compose.onNodeWithText("Join Ann's table?").assertDoesNotExist()
    }

    @Test
    fun aTableWhoseOfferIsOnlyClosedGivesWayToAnotherAndIsOfferedAgainOnceThePlayerComesHome() {
        val bea = phone("Bea")
        show(bea)
        phone("Ann").hostsWar()
        awaitText("Join Ann's table?")
        compose.back()

        phone("Cy").hostsWar()
        awaitText("Join Cy's table?")
        bea.does {
            stats()
            home()
        }
        awaitText("Join Ann's table?")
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
        show(phone("Bea", neighborhood = watched))

        tap("Join a table")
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

        compose.onNodeWithContentDescription("Your stats").assertExists()
        compose.onNodeWithText("Pass this phone").assertDoesNotExist()
    }

    @Test
    fun aTableThatCannotBeOpenedLeavesTheHostOnSetupWithTheReason() {
        val ann = phone("Ann")
        show(ann)
        neighborhood.cannotOpen = true

        tap("War")
        tap("Host a game")

        awaitText("Could not open a table. Try again, or close Game Night and open it again.")
        shoot("setup-could-not-open")

        neighborhood.cannotOpen = false
        tap("Host a game")
        awaitText("Change game")
    }

    @Test
    fun aTableWithNoGameYetThatCannotBeOpenedLeavesTheHostAtHomeWithTheReason() {
        show(phone("Ann"))
        neighborhood.cannotOpen = true

        tap("Host a table")
        awaitText("Could not open a table. Try again, or close Game Night and open it again.")
        tap("OK")

        neighborhood.cannotOpen = false
        tap("Host a table")
        awaitText("Pick a game")
    }

    @Test
    fun refusingLocalNetworkAccessOpensNoTableAndLooksForNone() {
        val ann = phone("Ann")
        network.allowed = false
        show(ann)

        tap("War")
        tap("Host a game")
        awaitText("Allow nearby devices")
        compose.onNodeWithText("Open settings").assertExists()
        shoot("permission-refused")
        tap("Not now")
        compose.onNodeWithText("Allow nearby devices").assertDoesNotExist()
        assertEquals(emptyList<OpenTable>(), tables())

        val bea = phone("Bea")
        bea.hostsWar()
        val invite = bea.invites()
        tap("Back")
        tap("Join a table")
        awaitText("Game Night may not look for phones nearby, so tables nearby don't show up here.")
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("Bea's table").assertDoesNotExist()

        tap("Enter an address")
        compose.onNodeWithTag(ADDRESS_TAG).performTextInput(bea.typed())
        tap("Join")
        awaitText("Allow nearby devices")
        tap("Not now")

        tap("Paste an invite")
        compose.onNodeWithTag(INVITE_TAG).performTextInput(invite)
        tap("Join")
        awaitText("Waiting for Bea to start")
    }

    @Test
    fun aHostWhoRefusesNotificationsStillGetsATableAndIsNotAskedAgain() {
        notices.allowed = false
        show(phone("Ann"))
        assertEquals(0, notices.asked)

        hostByTouch()
        assertEquals(1, notices.asked)
        tap("Back")
        hostByTouch()
        assertEquals("asked again after a refusal", 1, notices.asked)
    }

    @Test
    fun aGuestIsAskedForNotificationsTooAndSitsDownHavingRefusedThem() {
        notices.allowed = false
        show(phone("Bea"))
        phone("Ann").hostsWar()

        joinByTouch("Ann")

        awaitText("Waiting for Ann to start")
        assertEquals(1, notices.asked)
    }
}
