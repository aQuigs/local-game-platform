package com.sqftware.gamenight.ui.table

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.tap
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A hand that everyone sees but its own player, as in Hanabi. */
@RunWith(AndroidJUnit4::class)
class UnseenHandTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val hand = PileId("hand", ann)
    private val tags = mapOf(0 to Tag("R3", Dye.RED), 2 to Tag("1"))
    private val view = TableView(listOf(PileView(hand, "Hand", PileLayout.SPREAD, List(3) { null }, tags = tags)))
    private val link = WrittenLink(ann, view, (0..2).flatMap { listOf(Move.PointAt(hand, it, "Discard"), Move.PointAt(hand, it, "Play")) })

    private fun play() {
        compose.show { TableScreen(HandTable(players = 2).players, listOf(link), Role.Guest("Bea") {}, orders = HandOrders(TestStore())) }
        compose.settle()
    }

    @Test
    fun whatItsPlayerWasToldIsOnItsCards() {
        play()

        for ((position, tag) in tags) compose.onNodeWithTag(tagTag(hand, position), useUnmergedTree = true).assertTextEquals(tag.text)
        compose.onNodeWithTag(tagTag(hand, 1), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun itsPlayerPicksACardByWhereItLiesAndSaysWhatToDoWithIt() {
        play()
        compose.onNodeWithTag(pieceTag(hand, 2), useUnmergedTree = true).performClick()
        compose.tap("Discard")

        assertEquals(listOf(Move.PointAt(hand, 2, "Discard")), link.played)
    }

    @Test
    fun thereIsNoSortingWhatNobodyHereSees() {
        play()

        for (order in listOf("suit", "rank")) compose.onNode(hasContentDescription("Sort by $order")).assertDoesNotExist()
    }
}
