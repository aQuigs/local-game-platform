package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Bid
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Dice, and bids on them made by touch, at a table that is told only what lies where and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class BidTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val players = listOf(Player(ann, "Ann"), Player(bea, "Bea"))
    private val liar = Move.Say("Liar!")
    private val played = mutableListOf<Move>()
    private var moves by mutableStateOf(emptyList<Move>())
    private var phone by mutableStateOf(DpSize(400.dp, 800.dp))

    /** Dice by their faces, or null where they are not seen. */
    private fun dice(seat: Seat, vararg faces: Int?) = PileView(PileId("dice", seat), "", PileLayout.ROW, faces.map { it?.let(::Die) }, kind = PieceKind.DIE)

    private val bid = PileView(PileId("bid"), "Bid", PileLayout.STACK, List(2) { Die(4) }, kind = PieceKind.DIE)
    // As the game says how many dice are in play: a seat's row keeps its foot where it is under a line of small print
    private val annsView = TableView(listOf(dice(ann, 2, 5, 5), dice(bea, null, null), bid), facts = listOf(Fact("Dice in play:", "5")))
    private val beasView = TableView(listOf(dice(ann, null, null, null), dice(bea, 3, 6), bid))

    private fun bidding(count: Int, face: Int) = Move.Say("Bid $count of $face", bid = Bid(count, face))

    /** What can be said to two 4s, of five dice whose 1s are wild. */
    private val overTwoFours = listOf(liar) + (2..5).flatMap { count -> (2..6).map { bidding(count, it) } }.drop(3)

    private fun show(offered: List<Move> = overTwoFours) {
        moves = offered
        compose.show {
            val seats = players.map { SeatUi(it.seat, it.name, toAct = it.seat == ann, here = it.seat == ann) }

            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
                GameTable(TableUi(annsView, seats, mapOf(ann to moves)), onMove = { _, move -> played += move })
            }
        }
    }

    private fun step(described: String) = compose.onNodeWithContentDescription(described)

    private fun face(face: Int) = compose.onNodeWithTag(bidTag(Bid(1, face)))

    /** A die at a seat, which is read out only if its face is seen. */
    private fun die(seat: Seat, position: Int) = compose.onNodeWithTag(pieceTag(PileId("dice", seat), position), useUnmergedTree = true)

    private val unseen = SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription)

    @Test
    fun aTurnStartsFromTheLowestBidAndOnlyTheBidChosenHasAButton() {
        show()

        face(5).assertIsSelected()
        step("Fewer").assertIsNotEnabled()
        compose.onNodeWithText("Bid 2 of 5").assertExists()
        compose.onNodeWithText("Bid 2 of 6").assertDoesNotExist()

        compose.onNodeWithText("Liar!").performClick()
        assertEquals(listOf(liar), played)
    }

    @Test
    fun aBidIsChosenByItsCountAndItsFaceAndMadeByItsButton() {
        show()

        step("More").performClick()
        face(6).performClick()
        compose.onNodeWithText("Bid 3 of 6").performClick()

        assertEquals(listOf(bidding(3, 6)), played)
    }

    @Test
    fun aFaceTooLowForSoFewDiceIsBidWithTheFewestItCanBe() {
        show()

        face(2).performClick()
        face(2).assertIsSelected()
        step("Fewer").assertIsNotEnabled()
        compose.onNodeWithText("Bid 3 of 2").assertExists()

        repeat(2) { step("More").performClick() }
        step("More").assertIsNotEnabled()
        compose.onNodeWithText("Bid 5 of 2").assertExists()
    }

    @Test
    fun aTurnStartsFromTheLowestBidWhateverWasChosenTheTurnBefore() {
        show()
        face(6).performClick()

        moves = emptyList()
        compose.waitForIdle()
        step("More").assertDoesNotExist()

        moves = overTwoFours
        compose.waitForIdle()
        face(5).assertIsSelected()
    }

    @Test
    fun aBidChosenIsStillChosenOnceThePhoneIsTurnedOnItsSide() {
        show()
        face(6).performClick()

        phone = DpSize(800.dp, 360.dp)
        compose.waitForIdle()
        face(6).assertIsSelected()
    }

    @Test
    fun theFacesAreWideEnoughToTouchBesideATableWithLittleRoom() {
        show()

        for ((window, touched) in mapOf(DpSize(640.dp, 360.dp) to 6, DpSize(460.dp, 400.dp) to 3)) {
            phone = window
            compose.waitForIdle()

            assertTrue("$window", (2..6).all { face(it).getUnclippedBoundsInRoot().width >= 32.dp })
            face(touched).performClick()
            face(touched).assertIsSelected()
        }
    }

    @Test
    fun aWholeBidIsMadeAsAPlayerWould() {
        show()
        compose.makeByTouch(bidding(4, 3))

        assertEquals(listOf(bidding(4, 3)), played)
    }

    @Test
    fun aBidOfNothingButACountIsChosenByThatAlone() {
        val tricks = (1..13).map { Move.Say("Bid $it", bid = Bid(it)) }
        show(listOf(Move.Say("Bid nil")) + tricks)

        compose.onNodeWithTag(bidTag(Bid(1))).assertDoesNotExist()
        compose.makeByTouch(tricks[2])
        assertEquals(listOf(tricks[2]), played)
    }

    @Test
    fun diceAreReadOutByHowManyThereAreAndTheFacesThatShow() {
        show(emptyList())

        compose.onNodeWithContentDescription("Ann: 3 dice").assertExists()
        compose.onNodeWithContentDescription("Bea: 2 dice").assertExists()
        compose.onNodeWithContentDescription("Bid, 2 dice").assertExists()
        compose.onNodeWithText("2 ×", useUnmergedTree = true).assertExists()
        die(ann, 0).assertContentDescriptionEquals("Die showing 2")
        die(bea, 0).assert(unseen)
    }

    @Test
    fun onAPhonePassedAroundDiceAreSeenAndBidOnOnlyWhileTheirPlayerLooksAndABidChosenLastsTheTurn() {
        compose.show { TableScreen(players, listOf(WrittenLink(ann, annsView, overTwoFours)), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {}), onlookers = listOf(WrittenLink(bea, beasView))) }
        compose.settle()
        die(ann, 1).assert(unseen)
        step("More").assertDoesNotExist()

        step("Show hand").performClick()
        compose.settle()
        die(ann, 1).assertContentDescriptionEquals("Die showing 5")
        face(6).performClick()

        step("Hide hand").performClick()
        step("More").assertDoesNotExist()
        step("Show hand").performClick()
        face(6).assertIsSelected()
    }
}
