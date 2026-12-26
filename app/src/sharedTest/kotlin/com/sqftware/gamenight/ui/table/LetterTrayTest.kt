package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Written
import com.sqftware.gamenight.table.letterDice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LetterTrayTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val write = Move.Write("Write it", least = 3, most = 17)
    private val tray = PileView(PileId("tray"), "Tray", PileLayout.ROW, letterDice("STAR EINE QTSG XZVU"), kind = PieceKind.LETTER_DIE)
    private val played = mutableListOf<Move>()

    private fun show(piles: List<PileView> = listOf(tray), moves: List<Move> = listOf(write), phone: DeviceConfigurationOverride = DeviceConfigurationOverride { it() }) = compose.show {
        DeviceConfigurationOverride(phone) {
            GameTable(TableUi(TableView(piles), listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = true, here = false)), mapOf(ann to moves)), onMove = { _, move -> played += move })
        }
    }

    /** With so many words on Ann's list, each of which can be taken off, on a small phone. */
    private fun showList(count: Int) {
        val paper = PileView(PileId("paper"), "Words", PileLayout.ROW, List(count) { Written("WORD".take(3 + it % 2) + ('A' + it)) }, kind = PieceKind.PAPER)

        show(listOf(tray, paper), List(count, ::remove) + write + Move.Say("I'm done"), DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 560.dp)))
    }

    private fun remove(at: Int) = Move.PointAt(PileId("paper"), at, "Remove")

    private fun word(at: Int) = compose.onNodeWithTag(pieceTag(PileId("paper"), at))

    private fun lit() = (0 until 16).filter { die(it).fetchSemanticsNode().config[SemanticsProperties.Selected] }

    private fun die(index: Int) = compose.onNodeWithTag(pieceTag(tray.id, index))

    private fun drag(vararg dice: Int) = compose.onNodeWithTag(pileTag(tray.id)).performTouchInput {
        // Past a rim that is as wide as 0.3 of them
        fun at(die: Int) = Offset(die % 4 + 0.8f, die / 4 + 0.8f) * (width / 4.6f)

        down(at(dice.first()))
        dice.drop(1).forEach { moveTo(at(it)) }
        up()
    }

    private fun assertTyped(text: String) = compose.onNodeWithTag(TYPED_TAG).assertTextEquals(text)

    @Test
    fun aWordIsTouchedLetterByLetterAndThenWritten() {
        show()

        listOf(8, 5, 9).forEach { die(it).performClick() }
        assertTyped("QUIT_")
        compose.onNodeWithText("Write it").performClick()

        assertEquals(listOf<Move>(write.copy(text = "QUIT")), played)
        assertTyped("_")
    }

    @Test
    fun theLastLetterIsTouchedAgainToTakeItBack() {
        show()

        listOf(0, 1, 2, 2).forEach { die(it).performClick() }
        assertTyped("ST_")
        compose.onNodeWithText("Write it").assertIsNotEnabled()
    }

    @Test
    fun aDragAcrossTheLettersWritesAWord() {
        show()

        drag(0, 1, 2, 3)
        assertEquals(listOf<Move>(write.copy(text = "STAR")), played)
    }

    @Test
    fun aDragLeavesOutWhatWasTouchedBeforeIt() {
        show()

        die(0).performClick()
        drag(0, 1, 2, 3)
        assertEquals(listOf<Move>(write.copy(text = "STAR")), played)
    }

    @Test
    fun aDragOverTooFewLettersIsForgotten() {
        show()

        drag(0, 1)
        assertTyped("_")
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aDragThatSkipsALetterGoesOnFromTheLastItTouched() {
        show()

        drag(0, 2, 1, 2)
        assertEquals(listOf<Move>(write.copy(text = "STA")), played)
    }

    @Test
    fun aWordOnTheListIsPickedAndThenRemoved() {
        showList(count = 26)
        compose.onNodeWithText("Remove").assertDoesNotExist()

        word(3).performClick()
        word(25).performClick()
        word(25).assertIsOn()
        assertEquals(emptyList<Move>(), played)

        compose.onNodeWithText("Remove").performClick()
        assertEquals(listOf<Move>(remove(25)), played)
    }

    @Test
    fun theOtherButtonsStayWhereTheyAreAsAWordIsPicked() {
        showList(count = 3)
        fun places() = listOf("I'm done", "Write it").map { compose.onNodeWithText(it).getUnclippedBoundsInRoot() }
        val before = places()

        word(1).performClick()
        assertEquals(before, places())
    }

    @Test
    fun aWordTheTableShowsIsLitUntilTheNext() {
        var word by mutableStateOf("STAR")
        compose.show { GameTable(TableUi(TableView(listOf(tray.copy(tally = word))), listOf(SeatUi(ann, "Ann", toAct = false, here = true)), emptyMap()), onMove = { _, _ -> }) }
        assertEquals(listOf(0, 1, 2, 3), lit())

        word = "GEN"
        compose.waitForIdle()
        assertEquals(listOf(6, 7, 11), lit())

        word = "BLORT"
        compose.waitForIdle()
        assertEquals(emptyList<Int>(), lit())
    }
}
