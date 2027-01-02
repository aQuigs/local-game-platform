package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.awaitGone
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.MOST_WATCHERS
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.isHand
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.Chatting
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A table as someone at it without a seat sees it, and as the players are told of them. */
@RunWith(AndroidJUnit4::class)
class WatchingTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(4)
    private val guest = Role.Guest("Ann", watching = "You're in the next game", onLeave = {})

    /** What a watcher is sent: the first seat's view, with every hand face down, and no moves. */
    private fun watched(view: TableView, toAct: Set<Seat> = emptySet(), outcome: Outcome? = null): SeatLink {
        val faceDown = view.copy(piles = view.piles.map { if (it.isHand) it.copy(pieces = it.pieces.map { null }) else it })

        return object : SeatLink by WrittenLink(Seat(0), faceDown, toAct = toAct, outcome = outcome) {
            override val seat: Seat? = null
        }
    }

    private fun watch(link: SeatLink) = compose.show { TableScreen(table.players, listOf(link), guest) }

    private val isButton = SemanticsMatcher("a move's button") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("button:") == true }

    @Test
    fun aWatcherSeesTheTableFromTheFirstSeatWithNothingToDo() {
        watch(watched(table.view(hand = "3C 4D 9H"), toAct = setOf(Seat(0))))

        compose.onNodeWithText("Watching").assertIsDisplayed()
        compose.onNodeWithText("You're in the next game").assertIsDisplayed()
        compose.onNodeWithText("Your turn").assertDoesNotExist()
        compose.onNodeWithText("Waiting on", substring = true).assertDoesNotExist()
        assertFalse(compose.shows(isButton))

        val near = compose.onNodeWithTag(pileTag(table.hand(Seat(0)))).assertHasNoClickAction().fetchSemanticsNode().boundsInRoot
        val far = compose.onNodeWithTag(pileTag(table.hand(Seat(2)))).fetchSemanticsNode().boundsInRoot
        assertTrue("the first hand lies at the foot", near.top > far.bottom)
    }

    @Test
    fun aHostWhoWatchesIsToldThatThePlayerNearestThemIsOfflineAndCanPutTheGameAway() {
        val players = table.players.map { it.copy(away = it.seat == Seat(0)) }
        val host = Role.Host(onInvite = {}, onPlayAgain = {}, onPause = {}, onEnd = {}, onVote = {}, onGoOn = {}, watching = "You're sitting out")
        compose.show { TableScreen(players, listOf(watched(table.view(hand = "3C 4D 9H"), toAct = setOf(Seat(0)))), host) }

        compose.onNodeWithText("Ann is offline").assertIsDisplayed()
        compose.onNodeWithText("Offline").assertIsDisplayed()
        compose.onNodeWithText("Pause or end game").assertIsDisplayed()
    }

    @Test
    fun aWatcherIsToldAtTheEndWhetherTheyAreInTheNextGameAndCanPutTheResultAside() {
        watch(watched(table.view(hand = "3C"), outcome = wonBy(setOf(Seat(1)), players = 4)))
        compose.mainClock.advanceTimeBy(1_500)

        val next = compose.onNodeWithText("You're in the next game").fetchSemanticsNode().boundsInRoot
        val waiting = compose.onNodeWithText("Waiting for Ann to start").fetchSemanticsNode().boundsInRoot
        assertTrue("told above whom they wait for", next.bottom <= waiting.top)

        compose.onNodeWithText("See the table").performClick()
        compose.onNodeWithText("Game over").assertDoesNotExist()
        compose.onNodeWithText("Watching").assertIsDisplayed()
        compose.onNodeWithText("Show the result").performClick()
        compose.onNodeWithText("Game over").assertExists()
    }

    @Test
    fun aGameWhoseSeatsEachLookAtTheirOwnScreenShowsAWatcherOnlyWhoseTurnItIs() {
        watch(watched(TableView(emptyList()), toAct = setOf(Seat(1))))

        compose.onNodeWithText("Everyone is looking at their own screen").assertIsDisplayed()
        compose.onNodeWithText("Bea").assertIsDisplayed()
        compose.onNodeWithText("Watching").assertIsDisplayed()
    }

    private fun playWatchedBy(watchers: List<String>) = compose.show { TableScreen(table.players, listOf(WrittenLink(Seat(1), table.view(hand = "3C"))), Role.Guest("Ann", onLeave = {}), watchers = watchers) }

    @Test
    fun playersSeeHowManyWatchAndATouchShowsWho() {
        playWatchedBy(listOf("Eve", "Finn"))
        compose.onNodeWithText("Eve").assertDoesNotExist()

        compose.onNodeWithContentDescription("2 people watching").assertIsDisplayed().performClick()
        compose.onNodeWithText("Eve").assertIsDisplayed()
        compose.onNodeWithText("Finn").assertIsDisplayed()
    }

    @Test
    fun theLastOfAsManyAsMayWatchIsAScrollAway() {
        playWatchedBy(List(MOST_WATCHERS) { "Friend ${it + 1}" })

        compose.onNodeWithContentDescription("$MOST_WATCHERS people watching").performClick()
        compose.onNodeWithText("Friend $MOST_WATCHERS").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aGameThatNobodyWatchesSaysNothingOfIt() {
        playWatchedBy(emptyList())

        compose.onNodeWithContentDescription("watching", substring = true).assertDoesNotExist()
    }

    @Test
    fun playersAreToldOnceOfEachOneWhoComesToWatchButNotOfThoseAlreadyWatching() {
        var watchers by mutableStateOf(listOf("Dan"))
        val chat = ChatState(Chat(MutableStateFlow(emptyList())) {})
        compose.show { Chatting(chat, me = "Fay", watchers = watchers) {} }
        compose.onNodeWithText("Dan is watching").assertDoesNotExist()

        watchers = listOf("Dan", "Eve", "Fay")
        compose.onNodeWithText("Eve is watching").assertIsDisplayed()
        compose.awaitGone("Eve is watching")
        compose.onNodeWithText("Fay is watching").assertDoesNotExist()

        watchers = listOf("Dan")
        compose.waitForIdle()
        watchers = listOf("Dan", "Eve")
        compose.waitForIdle()
        compose.onNodeWithText("Eve is watching").assertDoesNotExist()
    }
}
