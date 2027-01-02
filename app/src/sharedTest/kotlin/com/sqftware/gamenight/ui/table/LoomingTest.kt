package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.R
import com.sqftware.gamenight.change
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A pile that looms over its table, with the keys on the board at its foot. */
@RunWith(AndroidJUnit4::class)
class LoomingTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val tower = PileId("tower")
    private val keys = List(12) { PileView(PileId("key$it"), "", PileLayout.STACK, emptyList(), bare(it % 3 * 52, it / 3 * 50, 52, 50), kind = PieceKind.PANEL) }
    private val buy = key(0, "Buy")
    private val names = listOf("Curse Bea", "Curse Cy").map { Move.Say(it) }

    private var moves by mutableStateOf(emptyList<Move>())
    private var looms by mutableStateOf(true)
    private var isBeaAway by mutableStateOf(false)
    private var isWatching by mutableStateOf(false)
    private var holdup by mutableStateOf<Holdup?>(null)
    private var size by mutableStateOf(DpSize(360.dp, 640.dp))
    private val played = mutableListOf<Move>()

    private fun key(index: Int, word: String) = Move.Say(word, listOf(keys[index].id), token = Token(TokenSheet.TOWERKEYS.picture(index), "Printed"))

    private fun show(vararg offered: Move, animated: Boolean = false) {
        moves = offered.toList()
        compose.mainClock.autoAdvance = !animated
        compose.show { DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { Table(animated) } }
        compose.waitForIdle()
    }

    @Composable
    private fun Table(animated: Boolean) {
        val pile = PileView(tower, "Tower", PileLayout.STACK, listOf(Tower(isOut = looms)), if (looms) PilePlace.Looming else bare(75, 87, 50, 50), kind = PieceKind.PROP)
        val view = TableView(if (looms) keys + pile else listOf(pile), Notice("What was said"), facts = listOf(Fact("Round", "3")), board = if (looms) PrintedBoard.TOWERPAD else PrintedBoard.DARKTOWER)
        val seats = listOf(SeatUi(ann, "Ann", toAct = true, here = !isWatching), SeatUi(Seat(1), "Bea", toAct = isBeaAway, here = false, away = isBeaAway))

        val ui = TableUi(view, seats, if (isWatching) emptyMap() else mapOf(ann to moves), holdup = holdup, watching = "You're in the next game".takeIf { isWatching })

        GameTable(ui, { _, move -> played += move }, menu = listOf(MenuItem(R.string.leave) {}), watchers = listOf("Eve"), animated = animated)
    }

    private fun place(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    @Test
    fun nothingIsSeenBesideWhatLoomsButTheKeysAtItsFootTheMenuAndThatItIsWatched() {
        show(buy)

        for (window in listOf(DpSize(360.dp, 640.dp), DpSize(411.dp, 891.dp), DpSize(640.dp, 360.dp), DpSize(411.dp, 400.dp))) {
            compose.change { size = window }
            val (looming, key) = place(pileTag(tower)) to place(buttonTag(buy))

            assertEquals(emptyList<String>(), listOf("Ann", "Bea", "What was said", "Round 3").filter { compose.shows(it) })
            compose.onNodeWithContentDescription("Menu").assertExists()
            compose.onNodeWithContentDescription("1 person watching").assertExists()
            assertTrue("$looming beside $key", if (window.width > window.height) looming.right <= key.left else looming.bottom <= key.top)
            // Where the keys are on the tower's own base, they are as large as it, which on the smallest phone is a little less
            val least = if (window.height == 640.dp) 39.dp else 48.dp
            assertTrue("a finger finds $key", key.width >= least && key.height >= least)
        }
    }

    @Test
    fun theListOfWhoWatchesStaysOpenAsTheTowerLiesDownAndThePhoneIsTurned() {
        show(buy)
        compose.onNodeWithContentDescription("1 person watching").performClick()

        compose.change { looms = false }
        compose.onNodeWithText("Eve").assertExists()
        compose.change { size = DpSize(640.dp, 360.dp) }
        compose.onNodeWithText("Eve").assertExists()
    }

    @Test
    fun whatHasHappenedAndWhatAKeyDoesAreReadOut() {
        show(buy)

        assertTrue(compose.shows(hasContentDescription("What was said")))
        assertTrue(compose.shows(hasTestTag(buttonTag(buy)) and hasContentDescription("Buy") and hasClickAction()))
    }

    @Test
    fun aLitKeyIsPressedAndADarkOneDoesNothing() {
        show(buy)
        compose.onNodeWithTag(pileTag(keys[3].id)).performClick()
        assertEquals(emptyList<Move>(), played)

        compose.onNodeWithTag(buttonTag(buy)).performClick()
        assertEquals(listOf<Move>(buy), played)
    }

    @Test
    fun whatAKeyDoesIsPartOfItOverTheNextOneToo() {
        show(buy, key(3, "Haggle"))

        compose.onNodeWithTag(buttonTag(buy)).performTouchInput { click(bottomCenter + Offset(0f, 3.dp.toPx())) }
        assertEquals(listOf<Move>(buy), played)
    }

    @Test
    fun whoeverIsWaitedOnAndOfflineIsNamed() {
        show()
        assertFalse(compose.shows("Bea is offline"))

        compose.change { isBeaAway = true }
        assertTrue(compose.shows("Bea is offline"))
    }

    @Test
    fun whoeverWatchesIsToldSoAndHasTheWayOut() {
        var left = 0
        isWatching = true
        show()
        assertTrue(compose.shows("Watching"))

        compose.change { holdup = Holdup("Reconnecting", "Give up") { left++ } }
        assertTrue(compose.shows("Reconnecting"))
        compose.onNodeWithText("Give up").performClick()
        assertEquals(1, left)
    }

    @Test
    fun anOpenMenuStaysOpenAsTheTowerComesAndGoes() {
        show(animated = true)
        compose.onNodeWithContentDescription("Menu").performClick()

        for (up in listOf(false, true)) {
            compose.change { looms = up }
            compose.mainClock.advanceTimeBy(Tower.GETS_UP / 2L)
            assertTrue("halfway", compose.shows("Leave"))
            compose.mainClock.advanceTimeBy(Tower.GETS_UP.toLong())
            assertTrue("then", compose.shows("Leave"))
        }
    }

    @Test
    fun nothingMovesAsOtherKeysAreLitOrNamesComeBesideThem() {
        show(buy)
        fun places() = listOf(buttonTag(buy), pileTag(tower), pileTag(keys[5].id)).map(::place)
        val before = places()

        compose.change { moves = listOf(buy, key(3, "Haggle")) + names }
        assertEquals(before, places())
    }

    @Test
    fun whatHasNoKeyIsInAColumnBesideThem() {
        show(*names.toTypedArray())
        val (first, second) = names.map { place(buttonTag(it)) }

        assertTrue("$first over $second", first.left == second.left && first.bottom <= second.top)
        assertTrue("clear of the keys", keys.all { place(pileTag(it.id)).right <= first.left })
        compose.onNodeWithTag(buttonTag(names[1])).performClick()
        assertEquals(listOf<Move>(names[1]), played)
    }

    @Test
    fun whatAKeyDoesHangsFromItUnlessThatIsPrintedThere() {
        show()
        val box = compose.onNodeWithTag(pileTag(keys[3].id)).fetchSemanticsNode().boundsInRoot

        fun underTheKey(): List<Color> {
            val pixels = compose.pixels()

            return (box.left.toInt() until box.right.toInt()).map { x -> pixels[x, (box.top + box.height / 20).toInt()] }
        }
        val dark = underTheKey()

        compose.change { moves = listOf(key(0, "Printed")) }
        assertEquals(dark, underTheKey())
        compose.change { moves = listOf(buy) }
        assertNotEquals(dark, underTheKey())
    }

    @Test
    fun aKeyCanBePressedOnceTheTowerStands() {
        looms = false
        show(buy, animated = true)
        fun middle() = compose.pixels().let { pixels -> (0 until pixels.height step 8).map { pixels[pixels.width / 2, it] } }
        val lying = middle()

        compose.change { looms = true }
        compose.mainClock.advanceTimeBy(Tower.GETS_UP / 2L)
        val onItsWay = middle()
        compose.onNodeWithTag(buttonTag(buy)).assertDoesNotExist()

        compose.mainClock.advanceTimeBy(Tower.GETS_UP.toLong())
        compose.onNodeWithTag(buttonTag(buy)).performClick()
        assertEquals(listOf<Move>(buy), played)
        assertEquals("looks", 3, setOf(lying, onItsWay, middle()).size)
    }
}
