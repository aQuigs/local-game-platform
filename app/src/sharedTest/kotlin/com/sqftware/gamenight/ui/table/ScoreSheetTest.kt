package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Sheet
import com.sqftware.gamenight.table.SheetLine
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.touchPiece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Dice rolled and scored by touch, at a table that is told only what is written on its sheet and which moves are legal. */
@RunWith(AndroidJUnit4::class)
class ScoreSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val dice = PileId("dice")
    private val again = Move.Roll(dice, (0..4).toList())
    private val sixes = Move.Score("Sixes", 12)
    private val chance = Move.Score("Chance", 17)
    private val played = mutableListOf<Move>()
    private var moves by mutableStateOf(listOf(again, sixes, chance))
    private var faces by mutableStateOf(listOf(6, 1, 6, 2, 2))
    private var phone by mutableStateOf(DpSize(400.dp, 800.dp))

    private fun line(label: String, vararg marks: String) = SheetLine(label, marks.toList() + List(4) { "${it * 5}" })

    /** As many lines as a sheet of thirteen boxes and its totals has. */
    private val lines = listOf(line("Ones", "3", "4"), line("Sixes", "", "24"), line("Chance", "", "")) + (1..12).map { line("Line $it", "$it", "") }

    private fun show(players: Int = 2) = compose.show {
        val seats = seats(players).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = it.index == 0) }
        val view = TableView(listOf(PileView(dice, "", PileLayout.ROW, faces.map(::Die), kind = PieceKind.DIE)), sheet = Sheet(lines))

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            // As far in as the rail around a whole screen of it
            GameTable(TableUi(view, seats, mapOf(seats.first().seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
        }
    }

    private fun line(label: String) = compose.onNodeWithTag(lineTag(label))

    @Test
    fun theDiceThatAreNotKeptAreRolled() {
        show()
        compose.touchPiece(dice, 0)
        compose.touchPiece(dice, 2)
        compose.onNodeWithText("Roll").performClick()

        assertEquals(listOf(Move.Roll(dice, listOf(0, 2))), played)
    }

    @Test
    fun diceKeptFromOneRollAreKeptFromTheNext() {
        show()
        compose.touchPiece(dice, 0)
        compose.touchPiece(dice, 2)
        faces = listOf(6, 6, 6, 3, 4)
        compose.waitForIdle()
        compose.touchPiece(dice, 1)
        compose.onNodeWithText("Roll").performClick()

        assertEquals(listOf(Move.Roll(dice, listOf(0, 1, 2))), played)
    }

    @Test
    fun withEveryDieKeptThereIsNothingToRoll() {
        show()
        repeat(5) { compose.touchPiece(dice, it) }

        assertFalse(compose.shows("Roll"))
    }

    @Test
    fun aLineIsChosenFirstAndScoredOnByItsButton() {
        show()
        line("Sixes").assertIsNotSelected().assertContentDescriptionEquals("Sixes, Player 0 could score 12, Player 1 24").performClick()
        line("Sixes").assertIsSelected()
        assertEquals("nothing is scored by one touch", emptyList<Move>(), played)

        line("Chance").performClick()
        line("Sixes").assertIsNotSelected()
        compose.onNodeWithText("Score 17").performClick()
        assertEquals(listOf(chance), played)
    }

    @Test
    fun aLineIsChosenBesideColumnsThatScrollToo() {
        show(players = 12)
        line("Sixes").performClick()
        line("Sixes").assertIsSelected()
    }

    @Test
    fun aLineChosenIsLetGoOfByAnotherTouchAndByARoll() {
        show()
        repeat(2) { line("Sixes").performClick() }
        line("Sixes").assertIsNotSelected()

        line("Sixes").performClick()
        compose.onNodeWithText("Roll").performClick()
        line("Sixes").assertIsNotSelected()
    }

    @Test
    fun onlyLinesThatCanBeScoredOnCanBeChosen() {
        show()
        val touched = { label: String -> compose.shows(hasTestTag(lineTag(label)) and hasClickAction()) }
        assertEquals(listOf(false, true, true), listOf("Ones", "Sixes", "Chance").map(touched))

        moves = emptyList()
        compose.waitForIdle()
        assertFalse(touched("Sixes"))
    }

    @Test
    fun everyMoveCanBeMadeByTouch() {
        show()
        val all = listOf(Move.Roll(dice, listOf(1)), Move.Roll(dice), Move.Roll(dice, listOf(0, 4)), sixes, chance)
        all.forEach(compose::makeByTouch)

        assertEquals(all, played)
    }

    @Test
    fun theWholeSheetAndAllTheDiceAreOnScreenOnAnyPhoneHoweverManyPlay() {
        show(players = 6)

        for (size in listOf(DpSize(360.dp, 640.dp), DpSize(411.dp, 914.dp), DpSize(740.dp, 360.dp), DpSize(1280.dp, 752.dp))) {
            phone = size
            compose.waitForIdle()
            lines.forEach { line(it.label).assertIsDisplayed() }

            val height = line("Sixes").getUnclippedBoundsInRoot().height
            val die = compose.onNodeWithTag(pieceTag(dice, 4)).assertIsDisplayed().getUnclippedBoundsInRoot().height
            assertTrue("$size: lines of $height and dice of $die", height >= 18.dp && die >= 30.dp)
        }
    }

    @Test
    fun aCrowdsColumnsScrollBesideTheLinesToWhoeverIsUp() {
        val crowd = seats(40)
        val sheet = Sheet(listOf(SheetLine("Sixes", crowd.map { "${it.index + 100}" })))
        var up by mutableStateOf(crowd.first())
        compose.show { ScoreSheet(sheet, crowd.map { SeatUi(it, "Player ${it.index}", toAct = it == up, here = it.index == 0) }, lookedAt = up) }

        fun name(index: Int) = compose.onNodeWithTag(columnTag(crowd[index]), useUnmergedTree = true)

        name(0).assertIsDisplayed()
        name(39).assertIsNotDisplayed()

        up = crowd.last()
        compose.waitUntil(timeoutMillis = 5_000) { name(39).isDisplayed() }
        name(0).assertIsNotDisplayed()
        line("Sixes").assertIsDisplayed()
    }

    @Test
    fun aTouchInANotebookMarksAPlaceWithNothingWrittenThere() {
        val (ann, bea) = seats(2)
        val sheet = Sheet(listOf(SheetLine("Weapons", emptyList(), sum = true), SheetLine("Rope", listOf("✓", ""))))
        val pencil = Pencil()
        compose.show { ScoreSheet(sheet, listOf(ann, bea).map { SeatUi(it, "Player", toAct = false, here = it == ann) }, pencil = pencil) }

        val marks = List(3) {
            compose.onNodeWithTag(markTag("Rope", bea)).performClick()
            pencil["Rope", bea]
        }
        assertEquals(listOf("✗", "✓", ""), marks)
        assertFalse(compose.shows(hasTestTag(markTag("Rope", ann))) || compose.shows(hasTestTag(markTag("Weapons", bea))))
    }
}
