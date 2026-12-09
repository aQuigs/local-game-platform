package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.CardPlace
import com.sqftware.gamenight.cards.Direction
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PilePlace
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cards on their way from where they lay, with the clock stopped while they are. */
@RunWith(AndroidJUnit4::class)
class FlightTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private var view by mutableStateOf(table.view(hand = "3C 7H KS"))
    private var moves by mutableStateOf(emptyList<CardMove>())
    private val made = mutableListOf<CardMove>()

    /** The 7, once it has been played. */
    private val landing = CardPlace(table.pile, 3)
    private val flying = hasTestTag(flightTag(landing))

    private fun show(animated: Boolean = true, direction: LayoutDirection = LayoutDirection.Ltr) {
        compose.show {
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                CardTable(TableUi(view, table.players.map { SeatUi(it.seat, it.name, toAct = false, here = it.seat == table.me) }, mapOf(table.me to moves)), onMove = { _, move -> made += move }, animated = animated)
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun playTheSeven() {
        compose.runOnUiThread {
            view = table.view(hand = "3C KS", pile = "9C 5H 6C 7H")
            moves = listOf(table.take)
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.y

    @Test
    fun aPlayedCardIsBetweenItsTwoPlacesUntilItLands() {
        show()
        val from = top(cardTag(table.hand(), 1))

        playTheSeven()
        val midway = top(flightTag(landing))
        val to = top(cardTag(landing.pile, landing.position))
        assertTrue("from $from to $to by $midway", midway < from - 1 && midway > to + 1)

        compose.mainClock.advanceTimeBy(400)
        assertFalse(compose.shows(flying))
    }

    @Test
    fun aCardDrawnToALongHandLandsAsLargeAsTheHandNowIs() {
        fun width(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width
        val drawn = CardPlace(table.hand(), 10)
        view = table.view(HandTable.many(10))
        show()
        val before = width(cardTag(drawn.pile, 0))

        compose.runOnUiThread { view = table.view(HandTable.many(11), deck = 19) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(190)
        val hand = width(cardTag(drawn.pile, 0))

        assertTrue("the hand went from $before to $hand", hand < before)
        assertEquals(hand, width(flightTag(drawn)), hand / 20)
    }

    @Test
    fun aCardLandsTurnedAsItsPileIs() {
        val beside = PileId("beside")
        fun TableView.with(card: String) = copy(piles = piles + PileView(beside, "", PileLayout.ROW, cards(card), PilePlace.Around(table.deck, Direction.RIGHT)))
        view = view.with("")
        show()

        compose.runOnUiThread { view = table.view(hand = "3C KS").with("7H") }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(190)
        val landing = CardPlace(beside, 0)
        val (flying, lying) = listOf(flightTag(landing), cardTag(beside, 0)).map { compose.onNodeWithTag(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }

        assertTrue("$lying", lying.width > lying.height)
        assertEquals(lying.width, flying.width, lying.width / 10)
        assertEquals(lying.height, flying.height, lying.height / 10)
    }

    @Test
    fun aCardFliesBetweenTheSamePlacesWhereTextRunsFromTheRight() {
        show(direction = LayoutDirection.Rtl)
        fun x(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center.x
        val from = x(cardTag(table.hand(), 1))

        playTheSeven()
        val midway = x(flightTag(landing))
        val to = x(cardTag(landing.pile, landing.position))

        assertTrue("from $from to $to by $midway", midway in minOf(from, to) - 1..maxOf(from, to) + 1)
    }

    @Test
    fun aMoveIsMadeWhileACardIsStillOnItsWay() {
        show()
        playTheSeven()
        assertTrue(compose.shows(flying))

        compose.onNodeWithTag(pileTag(table.pile)).performClick()
        compose.mainClock.advanceTimeByFrame()

        assertEquals(listOf<CardMove>(table.take), made)
    }

    @Test
    fun nothingFliesOnADeviceWithItsAnimationsOff() {
        show(animated = false)
        playTheSeven()

        assertFalse(compose.shows(flying))
    }
}
