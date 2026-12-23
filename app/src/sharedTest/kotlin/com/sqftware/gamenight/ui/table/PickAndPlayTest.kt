package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
    private val played = mutableListOf<Pair<Seat, Move>>()
    private var view by mutableStateOf(table.view(hand = "3C 7H 7S 9D"))
    private var moves by mutableStateOf(emptyList<Move>())

    /** A hand too long to fit, and its positions in the order it is laid in. */
    private val long = table.view(hand = HandTable.many(22))
    private val leftToRight = long.piles.first { it.id == table.hand() }.pieces.map { it as Card }.let { hand -> hand.indices.sortedWith(compareBy({ hand[it].rank }, { hand[it].suit })) }

    /** Either seven, both of them, or the nine: the three beats nothing. */
    private val aboveTheSix = listOf(table.play(1), table.play(2), table.play(1, 2), table.play(3))

    private var gold = Color.Unspecified
    private var face = Color.Unspecified

    private fun show(
        offered: List<Move>,
        shown: TableView = view,
        toAct: Set<Seat> = setOf(ann),
        phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() },
    ) {
        view = shown
        moves = offered

        compose.setContent {
            GameNightTheme {
                gold = LocalTableColors.current.playable
                face = LocalTableColors.current.cardFace
                val seats = table.players.map { SeatUi(it.seat, it.name, toAct = it.seat in toAct, here = it.seat == ann) }

                DeviceConfigurationOverride(phone) {
                    GameTable(TableUi(view, seats, mapOf(ann to moves)), onMove = { seat, move -> played += seat to move })
                }
            }
        }
    }

    // Unmerged, since the cards of a pile none can be picked from are read out as one with it
    private fun card(position: Int, pile: PileId = table.hand()) = compose.onNodeWithTag(pieceTag(pile, position), useUnmergedTree = true)

    private fun cardsIn(pile: PileId): Int = (0 until 52).count { compose.onAllNodesWithTag(pieceTag(pile, it), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    /** The color of the screen halfway down the card at [position], so far from its left edge. */
    private fun colorBeside(position: Int, fromItsLeft: Dp): Color {
        val bounds = card(position).fetchSemanticsNode().boundsInRoot

        return colorAt(bounds.left + with(compose.density) { fromItsLeft.toPx() }, bounds.center.y)
    }

    private fun colorAt(x: Float, y: Float): Color = compose.pixels()[x.roundToInt(), y.roundToInt()]

    /** Whether the card at [position] in hand shows enough to be told and touched, rather than lying packed among others. */
    private fun isSpread(position: Int): Boolean {
        val next = leftToRight.getOrNull(leftToRight.indexOf(position) + 1) ?: return true
        val node = card(position).fetchSemanticsNode()

        return card(next).fetchSemanticsNode().positionInRoot.x - node.positionInRoot.x > node.size.width * 0.3f
    }

    /** Touches the sliver of it that shows however tightly it is packed. */
    private fun touchItsEdge(position: Int) {
        card(position).performTouchInput { click(Offset(2.dp.toPx(), centerY)) }
        compose.waitForIdle()
    }

    /** The row a hand too long to fit is scrolled in. */
    private fun row() = compose.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag(pieceTag(table.hand(), 0))), useUnmergedTree = true)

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
    fun whatHasBeenPlayedIsNoLongerPickedEvenWhereItStays() {
        show(aboveTheSix)

        card(1).performClick()
        compose.onNodeWithText("Play to pile").performClick()
        card(1).assertIsOn()

        view = view.copy(notice = Notice("plays", ann))
        card(1).assertIsOff()
        card(1).performClick()
        card(1).assertIsOn()

        compose.onNodeWithText("Play to pile").performClick()
        card(1).performClick()
        view = view.copy(notice = null)
        card(1).assertIsOn()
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
    fun touchingACardThatCannotJoinThePickPicksItInstead() {
        show(aboveTheSix)

        card(1).performClick()
        card(2).performClick()
        card(3).performClick()

        card(1).assertIsOff()
        card(2).assertIsOff()
        compose.onNodeWithText("Play to pile").performClick()
        assertEquals(listOf(ann to table.play(3)), played)
    }

    @Test
    fun aCardThatCannotBePlayedIsDimmedAndCannotBeTouched() {
        show(aboveTheSix)

        card(0).assertHasNoClickAction()
        assertNotEquals(face, colorBeside(0, fromItsLeft = 3.dp))
        (1..3).forEach { assertEquals(face, colorBeside(it, fromItsLeft = 3.dp)) }
    }

    @Test
    fun noCardIsDimmedOutOfTurn() {
        show(emptyList(), toAct = setOf(bea))

        (0..3).forEach { assertEquals(face, colorBeside(it, fromItsLeft = 3.dp)) }
    }

    @Test
    fun theRingOfAPickedCardLiesOutsideIt() {
        show(aboveTheSix)
        card(1).performClick()

        assertEquals(gold, colorBeside(1, fromItsLeft = (-2).dp))
        assertNotEquals(gold, colorBeside(1, fromItsLeft = 2.dp))
    }

    @Test
    fun aTableThatHidesMovesRingsACardOnlyOnceItIsPicked() {
        show(listOf(table.play(0, 1, 2, 3).copy(most = 1)))
        assertEquals(gold, colorBeside(0, fromItsLeft = (-1).dp))

        view = view.copy(hidesMoves = true)
        assertNotEquals(gold, colorBeside(0, fromItsLeft = (-1).dp))

        card(0).performClick()
        assertEquals(gold, colorBeside(0, fromItsLeft = (-2).dp))
    }

    @Test
    fun aCardThatCanBePickedSaysSoAndSaysWhenItIs() {
        show(aboveTheSix)
        fun says(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

        card(1).assert(says("Can be picked"))
        card(0).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))

        card(1).performClick()
        card(1).assert(says("Picked"))
        card(2).assert(says("Can be picked"))
    }

    @Test
    fun thePileAPickGoesToIsTouchedToPlayIt() {
        show(aboveTheSix)
        compose.onNodeWithTag(pileTag(table.pile)).assertHasNoClickAction()

        card(1).performClick()
        compose.onNodeWithTag(pileTag(table.pile)).performClick()

        assertEquals(listOf(ann to table.play(1)), played)
    }

    @Test
    fun aHeapIsTouchedByACardThatSticksOutOfIt() {
        show(listOf(table.take), table.view(hand = "3C 7H", pile = "4C 5C 6C"))

        compose.onNodeWithTag(pileTag(table.pile)).performTouchInput { click(Offset(width * 1.2f, height * 0.1f)) }

        assertEquals(listOf<Pair<Seat, Move>>(ann to table.take), played)
    }

    @Test
    fun aPileThatMayBeTakenIsTouchedToTakeIt() {
        show(listOf(table.take))

        compose.onNodeWithTag(pileTag(table.pile)).performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to table.take), played)
    }

    @Test
    fun theFirstCardsToLeavePlayDoNotMoveTheRest() {
        show(aboveTheSix, table.view(hand = "3C 7H 7S 9D", burned = 0))
        val before = card(1).fetchSemanticsNode().boundsInRoot

        view = table.view(hand = "3C 7H 7S 9D", burned = 10)
        compose.onNodeWithText("Burned: 10").assertExists()

        assertEquals(before, card(1).fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun theHandIsLargeEnoughToTouchOnASmallPhone() = assertTheHandIsLargeEnough(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 700.dp)))

    @Test
    fun theHandIsLargeEnoughToTouchOnASmallPhoneInLargeTextUnderALongNotice() = assertTheHandIsLargeEnough(
        DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 700.dp)) then DeviceConfigurationOverride.FontScale(2f),
        table.view(hand = "3C 7H 7S 9D", notice = Notice("Pick 3 cards to lay face up")),
    )

    @Test
    fun theHandIsLargeEnoughToTouchInLargeText() = assertTheHandIsLargeEnough(DeviceConfigurationOverride.ForcedSize(DpSize(411.dp, 830.dp)) then DeviceConfigurationOverride.FontScale(2f))

    /** On a [phone] given as what is left of its screen beside its system bars. */
    private fun assertTheHandIsLargeEnough(phone: DeviceConfigurationOverride, shown: TableView = view) {
        show(aboveTheSix, shown, phone = phone)
        val node = card(1).fetchSemanticsNode()
        val width = node.size.width / node.layoutInfo.density.density

        assertTrue("a card in hand is $width dp wide", width >= 48)
    }

    @Test
    fun onceTheHandIsGoneTheCardsOnTheTableMoveDownToWhereItWas() {
        show(emptyList())
        val before = card(0, table.up()).fetchSemanticsNode().boundsInRoot

        view = table.view(hand = "")
        val after = card(0, table.up()).fetchSemanticsNode().boundsInRoot

        assertTrue("lower", after.top > before.top)
        assertTrue("and larger", after.width > before.width)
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
        compose.onNodeWithText("Pick cards").assertExists()

        card(0).performClick()
        card(4).performClick()
        compose.onNodeWithText("Lay face up").assertDoesNotExist()

        card(2).performClick()
        // One card too many is not to be touched, though it is no less playable than those that were
        card(5).assertHasNoClickAction()
        assertEquals(face, colorBeside(5, fromItsLeft = 3.dp))
        compose.onNodeWithText("Pick cards").assertDoesNotExist()
        compose.onNodeWithText("Lay face up").performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to Move.Play(table.hand(), listOf(0, 2, 4), table.up())), played)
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
    fun cardsLaidOutGoOntoThePlaceTheyLieOverByTouchToo() {
        show(table.laying(count = 1, of = 4), table.view(hand = "3C 7H 7S 9D", up = ""))

        card(2).performClick()
        compose.onNodeWithTag(pileTag(table.up())).performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to Move.Play(table.hand(), listOf(2), table.up())), played)
    }

    @Test
    fun aPileToTakeHasAControlThatNamesIt() {
        show(listOf(table.take))

        compose.onNodeWithText("Pick cards").assertDoesNotExist()
        compose.onNodeWithText("Take pile").performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to table.take), played)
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

        compose.onNodeWithText("Pick cards").assertDoesNotExist()
        compose.onNodeWithText("Waiting on Bea").assertExists()
        (0..3).forEach { card(it).assertHasNoClickAction() }
    }

    @Test
    fun aSeatTheTableDoesNotWaitOnIsOfferedItsMoveByTheWordForItAndToldWhoseTurnItIs() {
        val slap = table.take.copy(word = "Slap")
        show(listOf(slap), toAct = setOf(bea))

        compose.onNodeWithText("Your turn").assertDoesNotExist()
        compose.onNodeWithText("Waiting on Bea").assertExists()
        compose.onNodeWithText("Slap").performClick()
        assertEquals(listOf(ann to slap), played)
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
        val far = leftToRight.last()
        show(leftToRight.map { table.play(it) }, long)

        compose.makeByTouch(table.play(far))

        assertEquals(listOf(ann to table.play(far)), played)
        // Wholly in view, to the pixel: a row that ended short of its last card could never show all of it
        val row = row().fetchSemanticsNode().boundsInRoot
        val shown = card(far).fetchSemanticsNode()
        assertTrue("the card ends at ${shown.positionInRoot.x + shown.size.width}, the row at ${row.right}", shown.positionInRoot.x + shown.size.width <= row.right)
    }

    @Test
    fun aTurnWhosePlayableCardsAreAllOutOfViewBringsTheFirstOfThemIntoIt() {
        val (first, second) = leftToRight.takeLast(2)
        show(emptyList(), long, toAct = setOf(bea))
        assertFalse(isSpread(first))

        moves = listOf(table.play(first), table.play(second))
        compose.waitForIdle()

        assertTrue(isSpread(first))
    }

    @Test
    fun aRowThatShowsACardThatCanBePlayedIsNotScrolled() {
        show(emptyList(), long, toAct = setOf(bea))
        row().performSemanticsAction(SemanticsActions.ScrollBy) { it(with(compose.density) { 300.dp.toPx() }, 0f) }
        compose.waitForIdle()

        val packed = leftToRight.first()
        val seen = leftToRight.first { isSpread(it) }
        assertNotEquals(packed, seen)
        val before = card(seen).fetchSemanticsNode().positionInRoot

        // The first of them is the one that would be brought out
        moves = listOf(table.play(packed), table.play(seen))
        compose.waitForIdle()

        assertEquals(before, card(seen).fetchSemanticsNode().positionInRoot)
    }

    @Test
    fun aPlayerWhoScrollsAwayFromTheCardsThatCanBePlayedIsNotScrolledBack() {
        val far = leftToRight[20]
        show(listOf(table.play(far)), long)
        compose.waitForIdle()
        assertTrue(isSpread(far))

        row().performTouchInput { swipeRight() }
        assertFalse(isSpread(far))

        // As when another seat plays, which changes nothing this one may do
        view = long.copy(piles = long.piles.map { if (it.id == table.pile) it.copy(pieces = cards("KC")) else it })
        compose.waitForIdle()
        assertFalse(isSpread(far))
    }

    @Test
    fun aHandTooLongToFitPacksItsCardsAtTheSideThatMoreLieOnAndNoneLeavesTheScreen() {
        show(emptyList(), long, toAct = setOf(bea))
        val (first, second) = leftToRight
        val nextToLast = leftToRight[20]

        assertTrue(isSpread(first) && isSpread(second))
        assertFalse(isSpread(nextToLast))

        row().performTouchInput { repeat(3) { swipeLeft() } }
        compose.waitForIdle()
        assertFalse(isSpread(first))
        assertTrue(isSpread(nextToLast))

        leftToRight.forEach { card(it).assertIsDisplayed() }
    }

    @Test
    fun aHandOfElevenIsAllSpreadOnASmallPhoneInCardsThatTakeLessHeight() {
        fun hand() = compose.onNodeWithTag(pileTag(table.hand())).fetchSemanticsNode().size.height
        show(emptyList(), phone = DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 700.dp)))
        val short = hand()

        view = table.view(hand = HandTable.many(11))

        compose.onAllNodes(hasScrollAction(), useUnmergedTree = true).assertCountEquals(0)
        assertTrue("${hand()} of $short", hand() < short)
    }

    @Test
    fun aTouchOnAPackedCardBringsItOutAndPicksNothing() {
        val last = leftToRight.last()
        val packed = leftToRight[16]
        show(leftToRight.map { table.play(it) }, long)

        // All of it shows, though it lies with those packed
        touchItsEdge(last)
        card(last).assertIsOn()
        assertFalse(isSpread(packed))

        touchItsEdge(packed)
        assertTrue(isSpread(packed))
        card(packed).assertIsOff()
        card(last).assertIsOn()

        touchItsEdge(packed)
        card(packed).assertIsOn()
    }

    @Test
    fun aPackedCardThatCannotBePlayedIsBroughtOutByATouchToo() {
        show(emptyList(), long, toAct = setOf(bea))
        val packed = leftToRight[16]
        assertFalse(isSpread(packed))

        touchItsEdge(packed)

        assertTrue(isSpread(packed))
    }

    @Test
    fun theHandLiesAlongTheBottomUnderWhatItsPlayerCanDo() {
        show(listOf(table.take))
        val hand = card(0).fetchSemanticsNode().boundsInRoot

        assertTrue(compose.onNodeWithText("Take pile").fetchSemanticsNode().boundsInRoot.bottom <= hand.top)
        assertTrue(compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom - hand.bottom < hand.height / 4)
    }

    @Test
    fun cardsNobodyOwnsStayInTheOrderTheGameLaidThem() {
        val run = PileId("run")
        show(emptyList(), table.view(hand = "3C").let { it.copy(piles = it.piles + PileView(run, "Run", PileLayout.SPREAD, cards("9D 3C KS 7H"))) })

        assertEquals(listOf(0, 1, 2, 3), (0..3).sortedBy { card(it, run).fetchSemanticsNode().boundsInRoot.left })
    }

    @Test
    fun anotherSeatsLongRowOfBacksIsAFewBacksAndACount() {
        show(emptyList(), table.view(hand = "3C", down = 5, others = { Holding(hand = 13, up = "KD 3S 8H", down = 2) }))

        assertEquals(10, cardsIn(table.hand(bea)))
        compose.onNodeWithTag(pileTag(table.hand(bea))).assertTextEquals("13")
        assertEquals(2, cardsIn(table.down(bea)))
        // Cards on the table are each drawn, however many there are
        assertEquals(5, cardsIn(table.down()))
    }

    @Test
    fun theTopOfAStackCanBePickedOffIt() {
        val top = 19
        val draw = Move.Play(table.deck, listOf(top), table.hand())
        show(listOf(draw))

        card(top, table.deck).performClick()
        compose.onNodeWithText("Play").performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to draw), played)
    }

    @Test
    fun cardsNobodyOwnsArePickedFromHoweverManyLieFaceDown() {
        val market = PileId("market")
        val laidOut = table.view(hand = "3C").let { it.copy(piles = it.piles + PileView(market, "Market", PileLayout.SPREAD, List(5) { null })) }
        val buy = Move.Play(market, listOf(4), table.hand())
        show(listOf(buy), laidOut)

        assertEquals(5, cardsIn(market))
        card(4, market).performClick()
        compose.onNodeWithText("Play").performClick()

        assertEquals(listOf<Pair<Seat, Move>>(ann to buy), played)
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
