package com.sqftware.gamenight.ui.table

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * On the JVM alone, where a phone's density can be had. At 2.75 every margin and gap rounds up by half a pixel, so seven of the narrowest
 * words fit across 355dp in Dp, but a row lays out only six, and a page given lines for seven would need more lines than it has.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w355dp-h640dp-440dpi")
class WordPagesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun noPageHoldsMoreLinesOfWordsThanItHasRoomForWhereEachGapRoundsUp() {
        val four = HandTable(4)
        val seats = four.players.map { SeatUi(it.seat, it.name, toAct = it.seat == four.me, here = it.seat == four.me) }
        val says = List(40) { Move.Say("${it + 1}") }
        compose.show { GameTable(TableUi(four.view(hand = "3C 4D 5H", up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) }), seats, mapOf(four.me to says)), onMove = { _, _ -> }) }
        val pages = compose.onNodeWithTag(WORD_PAGES).fetchSemanticsNode().boundsInRoot
        val seen = mutableSetOf<Move>()

        repeat(says.size) {
            val shown = says.flatMap { say -> compose.onAllNodesWithTag(buttonTag(say)).fetchSemanticsNodes().map { say to it.boundsInRoot }.filter { (_, at) -> at.center.x in pages.left..pages.right } }
            for ((say, at) in shown) {
                assertTrue("$say on its page", at.top >= pages.top && at.bottom <= pages.bottom)
                assertEquals("$say whole", shown.first().second.height, at.height, 0.5f)
            }
            seen += shown.map { it.first }
            compose.onNodeWithTag(WORD_PAGES).performTouchInput { swipeLeft() }
        }

        assertEquals(says.toSet(), seen)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-420dpi")
    fun sidewaysWordsThatDoNotFitLieInPagesBesideAHandOfFullSize() {
        val eight = HandTable(8)
        val seats = eight.players.map { SeatUi(it.seat, it.name, toAct = it.seat == eight.me, here = it.seat == eight.me) }
        val says = List(16) { Move.Say("Word number ${it + 1}") }
        // With nothing before the near seat but its hand, as in Mao
        val view = eight.view(hand = "3C 4D 5H 6S 7C 8D", up = "", down = 0, others = { Holding(hand = 7, up = "", down = 0) }).run { copy(piles = piles.filter { it.id != eight.up() && it.id != eight.down() }) }
        compose.show { GameTable(TableUi(view, seats, mapOf(eight.me to says)), onMove = { _, _ -> }, Modifier.testTag("table")) }
        val pages = compose.onNodeWithTag(WORD_PAGES).fetchSemanticsNode().boundsInRoot
        val seen = mutableSetOf<Move>()

        repeat(says.size) {
            seen += says.filter { say -> compose.onAllNodesWithTag(buttonTag(say)).fetchSemanticsNodes().any { pages.contains(it.boundsInRoot.center) } }
            compose.onNodeWithTag(WORD_PAGES).performTouchInput { swipeLeft() }
        }
        val card = compose.onNodeWithTag(pieceTag(eight.hand(), 0), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        assertEquals(says.toSet(), seen)
        assertTrue("the hand above the foot: ${card.bottom}", card.bottom <= compose.onNodeWithTag("table").fetchSemanticsNode().boundsInRoot.bottom)
    }
}
