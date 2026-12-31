package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Gallows
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Written
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Letters called and words typed on the table's own keys, beside a sheet of paper. */
@RunWith(AndroidJUnit4::class)
class KeyboardTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val paper = PileView(PileId("paper"), "Paper", PileLayout.ROW, listOf(Gallows(6), Written("B_N_N_"), Written("E", isCrossed = true)), kind = PieceKind.PAPER)
    private val guess = Move.Write("Guess it", least = 3, most = 3, blanks = "B_N_N_")
    private val think = Move.Write("Use this word", least = 2, most = 24, spaced = true)
    private val played = mutableListOf<Move>()
    private var moves by mutableStateOf(emptyList<Move>())

    private fun show(vararg offered: Move, signs: String = "") {
        moves = offered.toList()
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp))) {
                GameTable(TableUi(TableView(listOf(paper), hasKeyboard = true, signs = signs), listOf(SeatUi(ann, "Ann", toAct = moves.isNotEmpty(), here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to moves)), onMove = { _, move -> played += move })
            }
        }
    }

    private fun key(key: Char) = compose.onNodeWithTag(keyTag(key))

    @Test
    fun aLetterIsCalledByItsKeyAndOneThatCannotBeHasADeadKey() {
        show(*"BANX".map { Move.Say("$it") }.toTypedArray())

        key('E').assertIsNotEnabled()
        key('X').performClick()
        assertEquals(listOf<Move>(Move.Say("X")), played)
    }

    @Test
    fun blanksAreFilledInAndOnlyAllOfThemCanBeSent() {
        show(guess)

        key('A').performClick()
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("BAN_N_")
        compose.onNodeWithText("Guess it").assertIsNotEnabled()

        compose.makeByTouch(guess.copy(text = "AAA"))
        assertEquals(listOf<Move>(guess.copy(text = "AAA")), played)
    }

    @Test
    fun aPhraseIsTypedWithSpacesAndLettersTakenBackAndIsGoneOnceSent() {
        show(think)

        "ICY".forEach { key(it).performClick() }
        compose.onNodeWithTag(keyTag('\b')).performClick()
        "E CREAM".forEach { key(it).performClick() }
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("ICE CREAM_")

        compose.onNodeWithText("Use this word").performClick()
        assertEquals(listOf<Move>(think.copy(text = "ICE CREAM")), played)
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("_")
    }

    @Test
    fun theLongestOfPuzzlesIsReadToItsEndInLargeText() {
        val puzzle = Move.Write("Solve it", least = 1, most = 1, blanks = "DON'T COUNT YOUR CHICKENS BEFORE THEY HATC_", text = "H")
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(288.dp, 100.dp)) then DeviceConfigurationOverride.FontScale(1.3f)) { TypedLine(puzzle) }
        }

        assertFalse(compose.onNodeWithTag(TYPED_TAG).fetchSemanticsNode().layout.hasVisualOverflow)
    }

    @Test
    fun signsHaveKeysOfTheirOwnWhereThereAreAny() {
        val signed = think.copy(signs = "1234567890^")
        show(signed, signs = signed.signs)

        "^ 66".forEach { key(it).performClick() }
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("🦇 66_")

        compose.onNodeWithText("Use this word").performClick()
        assertEquals(listOf<Move>(signed.copy(text = "^ 66")), played)
    }

    @Test
    fun aNumberIsTypedOnKeysForDigitsAlone() {
        val bid = Move.Write("Bid", least = 1, most = 5, signs = "0123456789", letters = false)
        show(bid, signs = bid.signs)

        listOf('A', ' ').forEach { key(it).assertDoesNotExist() }
        bid.signs.forEach { key(it).assertWidthIsAtLeast(44.dp) }

        "2500".forEach { key(it).performClick() }
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("2,500_")

        compose.onNodeWithText("Bid").performClick()
        assertEquals(listOf<Move>(bid.copy(text = "2500")), played)
    }

    @Test
    fun aSheetIsTouchedToDrawOnIt() {
        val write = Move.Say("Write A", at = listOf(paper.id))
        show(write)

        compose.onNodeWithTag(pileTag(paper.id)).performClick()
        assertEquals(listOf<Move>(write), played)
    }

    @Test
    fun theKeysAreThereWhileOthersPlay() {
        show()

        key('A').assertIsNotEnabled()
    }

    /** On a screen about as high as wide, as a car's. */
    @Test
    fun besideABoardTheKeysAreWideEnoughToHitAndLieOverIt() {
        val spaces = List(100) { PileView(PileId("space$it"), "", PileLayout.STACK, emptyList(), place = PilePlace.Cell(it % 10, it / 10, Shade.PLAIN)) }
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(612.dp, 640.dp))) {
                GameTable(TableUi(TableView(spaces, hasKeyboard = true), listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to listOf(think))), onMove = { _, move -> played += move })
            }
        }

        // The screen is drawn smaller than it is, to fit the phone's
        val scale = compose.onRoot().getUnclippedBoundsInRoot().width / 612.dp
        assertTrue("wide enough", key('Q').getUnclippedBoundsInRoot().width >= 23.5.dp * scale)
        assertTrue("over the board", key('Q').getUnclippedBoundsInRoot().left < compose.onNodeWithTag(pileTag(spaces.last().id)).getUnclippedBoundsInRoot().right)
        "QUA".forEach { key(it).performClick() }
        compose.onNodeWithTag(TYPED_TAG).assertTextEquals("QUA_")
    }
}
