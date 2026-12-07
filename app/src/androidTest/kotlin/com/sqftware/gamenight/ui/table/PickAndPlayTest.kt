package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Picking cards and playing them by touch, at a table that is told only what lies where and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class PickAndPlayTest {
    @get:Rule
    val compose = createComposeRule()

    private val table = HandTable(players = 2)
    private val ann = table.me
    private val bea = Seat(1)
    private val played = mutableListOf<Pair<Seat, CardMove>>()
    private var view by mutableStateOf(table.view(hand = "3C 7H 7S 9D"))

    /** Either seven, both of them, or the nine: the three beats nothing. */
    private val aboveTheSix = listOf(table.play(1), table.play(2), table.play(1, 2), table.play(3))

    private fun show(moves: List<CardMove>, shown: TableView = view, toAct: Set<Seat> = setOf(ann)) {
        view = shown

        compose.setContent {
            GameNightTheme {
                val seats = table.players.map { SeatUi(it.seat, it.name, toAct = it.seat in toAct, here = it.seat == ann) }

                CardTable(TableUi(view, seats, mapOf(ann to moves)), onMove = { seat, move -> played += seat to move })
            }
        }
    }

    private fun card(position: Int, pile: PileId = table.hand()) = compose.onNodeWithTag(cardTag(pile, position))

    private fun backsIn(pile: PileId) = compose.onAllNodes(hasContentDescription("Face-down card") and hasAnyAncestor(hasTestTag(pileTag(pile))))

    @Test
    fun aCardIsPickedByTouchingItAndPlayedByTheControlThatNamesWhereItGoes() {
        show(aboveTheSix)
        compose.onNodeWithText("Play to pile").assertDoesNotExist()

        card(1).performClick()
        card(1).assertIsOn()
        compose.onNodeWithText("Play to pile").performClick()

        assertEquals(listOf(ann to table.play(1)), played)
    }

    @Test
    fun severalCardsOfOnePlayArePickedTogether() {
        show(aboveTheSix)

        card(2).performClick()
        card(1).performClick()
        compose.onNodeWithText("Play to pile").performClick()

        assertEquals(listOf(ann to table.play(1, 2)), played)
    }

    @Test
    fun onlyACardThatCanJoinThePickCanBeTouched() {
        show(aboveTheSix)
        card(0).assertHasNoClickAction()
        card(3).assertIsOff()

        card(1).performClick()

        card(3).assertHasNoClickAction()
        card(2).assertIsOff()
    }

    @Test
    fun aPickedCardIsPutBackByTouchingItAgain() {
        show(aboveTheSix)

        card(1).performClick()
        card(1).performClick()

        card(1).assertIsOff()
        compose.onNodeWithText("Play to pile").assertDoesNotExist()
        card(3).assertIsOff()
    }

    @Test
    fun nothingCanBePlayedUntilThePickIsAWholePlay() {
        show(table.laying(count = 3, of = 6), table.view(hand = "3C 7H 7S 9D KC 2H", up = ""))
        compose.onNodeWithText("Pick cards to play").assertExists()

        card(0).performClick()
        card(4).performClick()
        compose.onNodeWithText("Play to face up").assertDoesNotExist()

        card(2).performClick()
        compose.onNodeWithText("Pick cards to play").assertDoesNotExist()
        card(5).assertHasNoClickAction()
        compose.onNodeWithText("Play to face up").performClick()

        assertEquals(listOf<Pair<Seat, CardMove>>(ann to CardMove.Play(table.hand(), listOf(0, 2, 4), table.up())), played)
    }

    @Test
    fun aCardNobodySeesIsPickedAndPlayedLikeAnyOther() {
        val blind = (0..2).map { table.play(it, from = table.down()) }
        show(blind, table.view(hand = "", up = ""))

        card(1, table.down()).performClick()
        compose.onNodeWithText("Play to pile").performClick()

        assertEquals(listOf(ann to blind[1]), played)
    }

    @Test
    fun aPileToTakeHasAControlThatNamesIt() {
        show(listOf(table.take))

        compose.onNodeWithText("Pick cards to play").assertDoesNotExist()
        compose.onNodeWithText("Take pile").performClick()

        assertEquals(listOf<Pair<Seat, CardMove>>(ann to table.take), played)
    }

    @Test
    fun aPickIsDroppedWhenItsCardsChangeUnderItAndKeptWhileOnlyTheRestOfTheTableDoes() {
        show(aboveTheSix)
        card(1).performClick()

        view = table.view(hand = "3C 7H 7S 9D", pile = "9C 5H")
        card(1).assertIsOn()

        view = table.view(hand = "3C 7H 7S 9D 5S")
        card(1).assertIsOff()
        compose.onNodeWithText("Play to pile").assertDoesNotExist()
    }

    @Test
    fun aSeatWithNothingToDoIsOfferedNothingAndToldWhoTheTableWaitsOn() {
        show(emptyList(), toAct = setOf(bea))

        compose.onNodeWithText("Pick cards to play").assertDoesNotExist()
        compose.onNodeWithText("Waiting on Bea").assertExists()
        (0..3).forEach { card(it).assertHasNoClickAction() }
    }

    @Test
    fun aSeatToActIsNotToldTheTableWaitsOnOthersEvenBeforeItCanTouchWhatItIsOffered() {
        // As in the moment after a deal at which every seat chooses at once: to act, with nothing yet to touch
        show(emptyList(), toAct = setOf(ann, bea))

        compose.onNodeWithText("Waiting on", substring = true).assertDoesNotExist()
    }

    @Test
    fun aHandIsLaidInRankOrderWhileItsCardsKeepThePositionsMovesName() {
        show(listOf(table.play(1)), table.view(hand = "9D 3C KS 7H"))
        val leftToRight = (0..3).sortedBy { card(it).fetchSemanticsNode().boundsInRoot.left }

        // The 3, the 7, the 9, the king
        assertEquals(listOf(1, 3, 0, 2), leftToRight)

        card(1).performClick()
        compose.onNodeWithText("Play to pile").performClick()
        assertEquals(listOf(ann to table.play(1)), played)
    }

    @Test
    fun theFarCardOfAHandTooLongForTheScreenIsScrolledToAndPlayed() {
        val long = table.view(hand = HandTable.many(22))
        val hand = long.piles.first { it.id == table.hand() }.cards.map { checkNotNull(it) }
        val far = hand.indices.maxWith(compareBy({ hand[it].rank }, { hand[it].suit }))
        show(hand.indices.map { table.play(it) }, long)

        compose.makeByTouch(table.play(far), long)

        assertEquals(listOf(ann to table.play(far)), played)
        // Wholly in view, to the pixel: a row that ended short of its last card could never show all of it
        val row = compose.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag(cardTag(table.hand(), far)))).fetchSemanticsNode().boundsInRoot
        val shown = card(far).fetchSemanticsNode()
        assertTrue("the card ends at ${shown.positionInRoot.x + shown.size.width}, the row at ${row.right}", shown.positionInRoot.x + shown.size.width <= row.right)
    }

    @Test
    fun cardsNobodyOwnsStayInTheOrderTheGameLaidThem() {
        val run = PileId("run")
        show(emptyList(), table.view(hand = "3C").let { it.copy(piles = it.piles + PileView(run, "Run", PileLayout.SPREAD, cards("9D 3C KS 7H"))) })

        assertEquals(listOf(0, 1, 2, 3), (0..3).sortedBy { card(it, run).fetchSemanticsNode().boundsInRoot.left })
    }

    @Test
    fun anotherSeatsLongRowOfBacksIsAFewBacksAndACount() {
        show(emptyList(), table.view(hand = "3C", down = 5, others = { Holding(hand = 9, up = "KD 3S 8H", down = 2) }))

        backsIn(table.hand(bea)).assertCountEquals(3)
        compose.onNode(hasText("9") and hasAnyAncestor(hasTestTag(pileTag(table.hand(bea))))).assertExists()
        // Two are few enough to draw as they are
        backsIn(table.down(bea)).assertCountEquals(2)
        // This seat's own are each drawn however many there are, since it is to pick from them, though not now
        backsIn(table.down()).assertCountEquals(5)
    }

    @Test
    fun theTopOfAStackCanBePickedOffIt() {
        val top = 19
        val draw = CardMove.Play(table.deck, listOf(top), table.hand())
        show(listOf(draw))

        card(top, table.deck).performClick()
        compose.onNodeWithText("Play to hand").performClick()

        assertEquals(listOf<Pair<Seat, CardMove>>(ann to draw), played)
    }

    @Test
    fun cardsNobodyOwnsArePickedFromHoweverManyLieFaceDown() {
        val market = PileId("market")
        val laidOut = table.view(hand = "3C").let { it.copy(piles = it.piles + PileView(market, "Market", PileLayout.SPREAD, List(5) { null })) }
        val buy = CardMove.Play(market, listOf(4), table.hand())
        show(listOf(buy), laidOut)

        backsIn(market).assertCountEquals(5)
        card(4, market).performClick()
        compose.onNodeWithText("Play to hand").performClick()

        assertEquals(listOf<Pair<Seat, CardMove>>(ann to buy), played)
    }

    @Test
    fun aSecondTouchBeforeTheTableIsDrawnAgainStillAddsToTheFirst() {
        show(aboveTheSix)
        compose.mainClock.autoAdvance = false

        card(1).performClick()
        card(2).performClick()
        compose.mainClock.autoAdvance = true

        card(1).assertIsOn()
        card(2).assertIsOn()
    }
}
