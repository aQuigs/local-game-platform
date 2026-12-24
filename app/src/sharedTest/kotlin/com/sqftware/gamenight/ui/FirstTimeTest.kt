package com.sqftware.gamenight.ui

import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.awaitGone
import com.sqftware.gamenight.change
import com.sqftware.gamenight.closeOverAll
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.perfection.Perfection
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.platform.Guide
import com.sqftware.gamenight.platform.SeatLink
import com.sqftware.gamenight.platform.ShownOnce
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Feature
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.held
import com.sqftware.gamenight.ui.chat.ChatState
import com.sqftware.gamenight.ui.chat.Chatting
import com.sqftware.gamenight.ui.table.HandTable
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.table.WrittenLink
import com.sqftware.gamenight.ui.table.buttonTag
import com.sqftware.gamenight.ui.table.pieceTag
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a newcomer is told the first time this phone has it to tell, and never again. */
@RunWith(AndroidJUnit4::class)
class FirstTimeTest {
    @get:Rule
    val compose = createComposeRule()

    private val shown = ShownOnce(TestStore())
    private val table = HandTable(3)
    private val guide = Guide(listOf("Take no hearts.", "Follow suit."))

    private fun deal(moves: List<Move> = listOf(table.play(0))) = WrittenLink(table.me, table.view(hand = "3C 7H"), moves)

    private fun showOnce(screen: @Composable () -> Unit) = compose.show { ShowingOnce(shown::first, screen) }

    /** A game at the table, which is another each time [link] changes. */
    private var link: SeatLink by mutableStateOf(deal())

    /** A game of Hearts with the [link]'s seat. */
    private val hearts = @Composable { TableScreen(table.players, listOf(link), Role.Guest("Ann", onLeave = {}), "Hearts", guide) }

    private fun sit() = showOnce(hearts)

    /** Whether nothing on the tip that reads [text] can be touched, for a touch on it to go to the screen under it. */
    private fun letsTouchesThrough(text: String): Boolean {
        val window = (compose.onNodeWithText(text).fetchSemanticsNode().root as ViewRootForTest).view.rootView

        return compose.runOnIdle { (window.layoutParams as WindowManager.LayoutParams).flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0 }
    }

    @Test
    fun aGamesGoalPopsUpTheFirstTimeItIsPlayedHereWithTheWayToHowToPlay() {
        sit()

        compose.onNodeWithText("First time playing Hearts?").assertIsDisplayed()
        compose.onNodeWithText("Take no hearts.").assertIsDisplayed()
        compose.onNodeWithText("How to play").performClick()
        compose.onNodeWithText("Follow suit.").assertIsDisplayed()
        compose.closeOverAll()
        compose.onNodeWithText("First time playing Hearts?").assertDoesNotExist()

        compose.change { link = deal() }
        compose.onNodeWithText("First time playing Hearts?").assertDoesNotExist()
    }

    @Test
    fun aGamesGoalPopsUpAsTheGameStartsWhoeverGoesFirst() {
        link = deal(moves = emptyList())
        sit()

        compose.onNodeWithText("First time playing Hearts?").assertIsDisplayed()
    }

    private fun staysUntil(dismissed: () -> Unit) {
        sit()

        compose.mainClock.advanceTimeBy(10_000)
        compose.onNodeWithText("First time playing Hearts?").assertIsDisplayed()
        dismissed()
        compose.onNodeWithText("First time playing Hearts?").assertDoesNotExist()
        compose.onNodeWithText("Follow suit.").assertDoesNotExist()
    }

    @Test
    fun aGamesGoalStaysUntilItIsDismissed() = staysUntil { compose.onNodeWithContentDescription("Dismiss").performClick() }

    @Test
    fun aGamesGoalStaysUntilItIsSwipedAway() = staysUntil { compose.onNodeWithText("Take no hearts.").performTouchInput { swipeRight() } }

    @Test
    fun whyATryInARaceCameBackIsSaidOnlyInTheFirstGameOfItHere() {
        fun race() = Match.start(Perfection, players = 2, Rules.DEFAULT, seed = 1).hosted().onEach { it.play(Move.Say("Start"), seen = 0) }.first()
        fun timesSaidAfterAMiss(): Int {
            compose.makeByTouch(runBlocking { link.snapshots.first() }.run { moves.first { it !in raced } })
            compose.settle()

            return compose.onAllNodesWithText("That doesn't fit").fetchSemanticsNodes().size
        }

        link = race()
        showOnce { TableScreen(HandTable(2).players, listOf(link), Role.Guest("Bea", onLeave = {}), "Perfection", guide) }
        compose.onNodeWithContentDescription("Dismiss").performClick()
        // Beside the player's name, and at the hole
        assertEquals(2, timesSaidAfterAMiss())

        compose.change { link = race() }
        assertEquals(0, timesSaidAfterAMiss())
    }

    @Test
    fun aGamesGoalWaitsForTheChatToClose() {
        val chat = ChatState(Chat(MutableStateFlow(emptyList())) {}).apply { open() }
        showOnce { Chatting(chat, "Ann", content = hearts) }

        compose.onNodeWithText("First time playing Hearts?").assertDoesNotExist()
        compose.change { chat.open = null }
        compose.onNodeWithText("First time playing Hearts?").assertIsDisplayed()
    }

    @Test
    fun nothingPopsUpWhereReadingHowToPlayIsAMoveThoughTheGameHoldsAtFirst() {
        val dealt = deal(listOf(Move.Use(Feature.GUIDE)))
        val start = dealt.snapshots.value
        dealt.snapshots.value = start.held(Hold(awaiting = setOf(Seat(1))))
        link = dealt
        sit()

        compose.onNodeWithText("Take no hearts.").assertDoesNotExist()
        compose.change { dealt.snapshots.value = start }
        compose.onNodeWithText("Take no hearts.").assertDoesNotExist()
    }

    @Test
    fun nothingPopsUpForSomeoneOnlyWatching() {
        link = object : SeatLink by deal() {
            override val seat: Seat? = null
        }
        sit()

        compose.onNodeWithText("Take no hearts.").assertDoesNotExist()
    }

    @Test
    fun theFirstCardThatCanBeHeldSaysSoOnceTheGoalHasGoneUntilTheScreenIsTouched() {
        val dealt = deal()
        link = dealt
        sit()
        compose.settle()

        compose.onNodeWithText("Hold a card to see it large").assertDoesNotExist()
        compose.onNodeWithContentDescription("Dismiss").performClick()
        compose.onNodeWithText("Hold a card to see it large").assertIsDisplayed()
        assertTrue(letsTouchesThrough("Hold a card to see it large"))

        compose.onNodeWithTag(pieceTag(table.hand(), 0)).performClick()
        compose.onNodeWithText("Hold a card to see it large").assertDoesNotExist()
        compose.onNodeWithTag(buttonTag(table.play(0))).performClick()
        compose.runOnIdle { assertEquals(listOf(table.play(0)), dealt.played) }

        compose.change { link = deal() }
        compose.settle()
        compose.onNodeWithText("Hold a card to see it large").assertDoesNotExist()
    }

    @Test
    fun theFirstStarSaysWhatStarringIsForOnce() {
        var list by mutableIntStateOf(0)
        showOnce { key(list) { Page("Games") { GameList(Catalog, GameFilter(), onFilter = {}, emptySet(), GameCategory.CARDS, onCategory = {}, onPick = {}, onFavorite = { _, _ -> }) } } }

        compose.onNodeWithText("Star a game to add it to Favorites").assertIsDisplayed()
        assertTrue(letsTouchesThrough("Star a game to add it to Favorites"))
        compose.awaitGone("Star a game to add it to Favorites")

        list++
        compose.waitForIdle()
        compose.onNodeWithText("Star a game to add it to Favorites").assertDoesNotExist()
    }
}
