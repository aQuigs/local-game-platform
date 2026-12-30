package com.sqftware.gamenight.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.boundsOf
import com.sqftware.gamenight.change
import com.sqftware.gamenight.keyboard
import com.sqftware.gamenight.platform.Chat
import com.sqftware.gamenight.platform.Confidence
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.tap
import com.sqftware.gamenight.ui.table.HandTable
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.table.WrittenLink
import com.sqftware.gamenight.ui.table.pileTag
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Ann and Bea, whose game has them talk in private for a while, at a table with Cy. */
@RunWith(AndroidJUnit4::class)
class ConfidingTest {
    @get:Rule
    val compose = createComposeRule()

    private val bea = Seat(1)
    private val table = HandTable(players = 3)
    private val link = WrittenLink(table.me, table.view("KS 7D"))
    private val said = mutableListOf<String>()
    private var heard = emptyList<Confidence>()
    private var typedOn by mutableIntStateOf(0)
    private val chat = ChatState(Chat(MutableStateFlow(emptyList())) { said += it })

    @Before
    fun seeTheTable() {
        compose.show {
            DeviceConfigurationOverride(keyboard(typedOn)) {
                Chatting(chat, "Ann") { TableScreen(table.players, listOf(link), Role.Guest("Bea", onLeave = {}), "War") }
            }
        }
        assertFalse(compose.shows("Talk to Bea"))
        confides(setOf(bea))
    }

    private fun confides(others: Set<Seat>) = compose.change {
        link.snapshots.value = link.snapshots.value.run { copy(version = version + 1, view = view.copy(confides = others)) }
        link.confidences.value = heard.takeIf { others.isNotEmpty() }
    }

    private fun hears(text: String) = compose.change {
        heard = heard + Confidence(heard.size + 1, bea, text)
        link.confidences.value = heard
    }

    private fun type(text: String) = compose.onNodeWithTag(REMARK_TAG).performTextInput(text)

    private fun isOpen() = compose.shows(hasTestTag(REMARK_TAG))

    @Test
    fun whatIsTypedForOneIsKeptApartFromWhatIsForEveryone() {
        compose.tap("Talk to Bea")
        compose.onNodeWithText("Bea only").assertIsSelected()
        compose.onNodeWithText("Message Bea only").assertExists()
        type("Psst")

        compose.onNodeWithText("Everyone").performClick()
        compose.onNodeWithText("Message everyone").assertExists()
        type("Hi all")
        compose.tap("Send")

        compose.onNodeWithText("Bea only").performClick()
        compose.onNodeWithText("Psst").assertExists()
        compose.tap("Send")

        assertEquals(listOf("Hi all") to listOf("Psst" to setOf(bea)), said to link.confided)
    }

    @Test
    fun aSwipeTurnsToTheOtherTabAndSoDoesATapOnIt() {
        hears("Knees")
        compose.tap("Talk to Bea")

        type("Which")
        compose.onNodeWithText("Knees").performTouchInput { swipeLeft(startX = 250.dp.toPx(), endX = 0f) }
        compose.onNodeWithText("Everyone").assertIsSelected()
        type("Hi all")
        compose.tap("Send")
        assertEquals(listOf("Hi all"), said)

        compose.onNodeWithText("Bea only").performClick()
        compose.onNodeWithText("Knees").assertIsDisplayed()
        compose.onNodeWithText("Bea only").assertIsSelected()
        compose.onNodeWithText("Which").assertIsDisplayed()
    }

    @Test
    fun aTabTappedStaysOpenAsItComesIntoView() {
        compose.tap("Talk to Bea")
        compose.waitForIdle()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Everyone").performClick()
        repeat(60) {
            compose.mainClock.advanceTimeByFrame()
            assertEquals("frame $it", chat.everyone, chat.open)
        }
    }

    @Test
    fun aTapGoesBackToATabWhileASwipeStillLeavesIt() {
        hears("Knees")
        compose.tap("Talk to Bea")

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Knees").performTouchInput { swipeLeft(startX = 250.dp.toPx(), endX = 0f) }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Bea only").performClick()
        compose.mainClock.autoAdvance = true

        compose.onNodeWithText("Bea only").assertIsSelected()
        compose.onNodeWithText("Knees").assertIsDisplayed()
    }

    @Test
    fun aSwipeUnderWayAsWhatIsPrivateEndsLeavesTheChatClosed() {
        hears("Knees")
        compose.tap("Talk to Bea")

        compose.onNodeWithText("Knees").performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(-20.dp.toPx(), 0f)) }
        }
        confides(emptySet())
        compose.waitForIdle()
        assertFalse(isOpen())
    }

    @Test
    fun theTabThatIsOpenStaysOpenAsThePrivateOneComesAndGoes() {
        confides(emptySet())
        compose.tap("Chat")

        confides(setOf(bea))
        compose.waitForIdle()
        compose.onNodeWithText("Everyone").assertIsSelected()
        compose.onNodeWithText("Message everyone").assertIsDisplayed()

        confides(emptySet())
        compose.waitForIdle()
        compose.onNodeWithText("Message everyone").assertIsDisplayed()
    }

    @Test
    fun theSheetClosesWithWhatIsPrivateAndNeverOffersItToEveryone() {
        hears("What have you got?")
        compose.tap("Talk to Bea")
        type("Three kings")

        confides(emptySet())
        assertFalse(isOpen())
        assertFalse(compose.shows("Talk to Bea"))

        compose.tap("Chat")
        compose.onNodeWithText("Message everyone").assertExists()
        assertFalse(compose.shows("Everyone") || compose.shows("Three kings"))

        confides(setOf(bea))
        compose.onNodeWithText("Everyone").assertIsSelected()
        compose.onNodeWithText("Bea only").performClick()
        compose.onNodeWithText("What have you got?").assertExists()
        assertFalse(compose.shows("Three kings"))
        assertEquals(emptyList<Any>(), said + link.confided)
    }

    @Test
    fun whatTheOtherSaysPopsUpAsForYouAlone() {
        hears("Knees")
        compose.waitUntil { compose.shows("Bea, to you only") }

        compose.tap("Knees")
        compose.onNodeWithText("Bea only").assertIsSelected()
    }

    @Test
    fun whatIsSaidAfterARemarkThatWasSwipedAwayPopsUpInItsPlace() {
        hears("Knees")
        compose.onNodeWithText("Knees").performTouchInput { swipeLeft() }
        assertFalse(compose.shows("Knees") || isOpen())

        hears("Or ears?")
        compose.onNodeWithText("Or ears?").assertIsDisplayed()
    }

    /** What pops up may be missed, or wait behind what a newcomer is told of the game. */
    @Test
    fun theWayToTalkTellsOfWhatIsUnread() {
        fun told() = compose.onNodeWithText("Talk to Bea").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

        assertNull(told())
        hears("Knees")
        hears("Or ears?")
        assertEquals("2 unread", told())

        compose.tap("Talk to Bea")
        assertNull(told())
    }

    @Test
    fun aKeyboardCoversTheTableUnlessWhatIsOnItIsTalkedAbout() {
        fun hand() = compose.boundsOf(pileTag(table.hand()))

        confides(emptySet())
        val before = hand()
        compose.change { typedOn = 300 }
        assertEquals(before, hand())

        confides(setOf(bea))
        assertTrue("$before to ${hand()}", hand().bottom <= before.bottom - 250)
    }
}
