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
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.CardMove
import com.sqftware.gamenight.cards.Die
import com.sqftware.gamenight.cards.PieceKind
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.Sheet
import com.sqftware.gamenight.cards.SheetLine
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.makeByTouch
import com.sqftware.gamenight.platform.seats
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.touchCard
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
    private val again = CardMove.Roll(dice, (0..4).toList())
    private val sixes = CardMove.Score("Sixes", 12)
    private val chance = CardMove.Score("Chance", 17)
    private val played = mutableListOf<CardMove>()
    private var moves by mutableStateOf(listOf(again, sixes, chance))
    private var faces by mutableStateOf(listOf(6, 1, 6, 2, 2))
    private var phone by mutableStateOf(DpSize(400.dp, 800.dp))

    private fun line(label: String, vararg marks: String) = SheetLine(label, marks.toList() + List(4) { "${it * 5}" })

    /** As many lines as Yahtzee has. */
    private val lines = listOf(line("Ones", "3", "4"), line("Sixes", "", "24"), line("Chance", "", "")) + (1..12).map { line("Line $it", "$it", "") }

    private fun show(players: Int = 2) = compose.show {
        val seats = seats(players).map { SeatUi(it, "Player ${it.index}", toAct = it.index == 0, here = it.index == 0) }
        val view = TableView(listOf(PileView(dice, "", PileLayout.ROW, faces.map(::Die), kind = PieceKind.DIE)), sheet = Sheet(lines))

        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(phone)) {
            // As far in as the rail around a whole screen of it
            CardTable(TableUi(view, seats, mapOf(seats.first().seat to moves)), onMove = { _, move -> played += move }, Modifier.padding(8.dp))
        }
    }

    private fun line(label: String) = compose.onNodeWithTag(lineTag(label))

    @Test
    fun theDiceThatAreNotKeptAreRolled() {
        show()
        compose.touchCard(dice, 0)
        compose.touchCard(dice, 2)
        compose.onNodeWithText("Roll").performClick()

        assertEquals(listOf(CardMove.Roll(dice, listOf(0, 2))), played)
    }

    @Test
    fun diceKeptFromOneRollAreKeptFromTheNext() {
        show()
        compose.touchCard(dice, 0)
        compose.touchCard(dice, 2)
        faces = listOf(6, 6, 6, 3, 4)
        compose.waitForIdle()
        compose.touchCard(dice, 1)
        compose.onNodeWithText("Roll").performClick()

        assertEquals(listOf(CardMove.Roll(dice, listOf(0, 1, 2))), played)
    }

    @Test
    fun withEveryDieKeptThereIsNothingToRoll() {
        show()
        repeat(5) { compose.touchCard(dice, it) }

        assertFalse(compose.shows("Roll"))
    }

    @Test
    fun aLineIsChosenFirstAndScoredOnByItsButton() {
        show()
        line("Sixes").assertIsNotSelected().assertContentDescriptionEquals("Sixes, Player 0 could score 12, Player 1 24").performClick()
        line("Sixes").assertIsSelected()
        assertEquals("nothing is scored by one touch", emptyList<CardMove>(), played)

        line("Chance").performClick()
        line("Sixes").assertIsNotSelected()
        compose.onNodeWithText("Score 17").performClick()
        assertEquals(listOf(chance), played)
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
        val all = listOf(CardMove.Roll(dice, listOf(1)), CardMove.Roll(dice), CardMove.Roll(dice, listOf(0, 4)), sixes, chance)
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
            val die = compose.onNodeWithTag(cardTag(dice, 4)).assertIsDisplayed().getUnclippedBoundsInRoot().height
            assertTrue("$size: lines of $height and dice of $die", height >= 18.dp && die >= 30.dp)
        }
    }
}
