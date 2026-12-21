package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.bare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TowerTest {
    @get:Rule
    val compose = createComposeRule()

    private val id = PileId("tower")
    private val space = PileView(PileId("space"), "Space", PileLayout.SPREAD, emptyList(), bare(90, 180, 10, 10), kind = PieceKind.TOKEN)

    /** Without one that is out, it lies on the board. */
    private var tower by mutableStateOf<Tower?>(null)
    private var said by mutableStateOf("What was said")
    private var shown = 0

    private fun show(tower: Tower?, animated: Boolean = false) {
        this.tower = tower
        compose.mainClock.autoAdvance = !animated
        compose.show {
            val (piece, place) = this.tower?.let { it.copy(isOut = true) to PilePlace.Looming } ?: (Tower() to bare(75, 87, 50, 50))
            val pile = PileView(id, "Tower", PileLayout.STACK, listOf(piece), place, kind = PieceKind.PROP, rolls = listOf(shown))

            GameTable(TableUi(TableView(listOf(pile, space), Notice(said), board = if (this.tower == null) PrintedBoard.DARKTOWER else PrintedBoard.TOWERPAD), listOf(SeatUi(Seat(0), "Ann", toAct = true, here = true)), emptyMap()), onMove = { _, _ -> }, animated = animated)
        }
        wait()
    }

    private fun turnTo(next: Tower?) {
        compose.runOnUiThread {
            shown++
            tower = next
        }
        wait()
    }

    private fun wait(millis: Int = 50) {
        compose.waitForIdle()
        if (!compose.mainClock.autoAdvance) compose.mainClock.advanceTimeBy(millis.toLong())
    }

    /** What is seen down the middle of the window, over so much of its width. */
    private fun window(): List<List<Color>> {
        val box = compose.onNodeWithTag(pileTag(id)).fetchSemanticsNode().boundsInRoot
        val pixels = compose.pixels()

        return (2..97).map { y -> (-10..10).map { x -> pixels[(box.center.x + box.height * x / 200).toInt(), (box.top + box.height * y / 100).toInt()] } }
    }

    @Test
    fun aPictureIsLitInItsOwnPlaceWithItsDigitsInRedOverIt() {
        show(Tower(3))
        val dark = window().map { row -> row.map { it.luminance() } }

        val middles = listOf(TowerPicture.GOLD_KEY, TowerPicture.SILVER_KEY, TowerPicture.BRASS_KEY).map { picture ->
            turnTo(Tower(3, picture = picture))
            val light = window().mapIndexed { y, row -> row.mapIndexed { x, color -> (color.luminance() - dark[y][x]).coerceAtLeast(0f) }.sum() }

            light.withIndex().sumOf { (y, lit) -> (y * lit).toDouble() } / light.sum()
        }
        assertEquals(middles.sorted(), middles)
        assertTrue("$middles", middles.zipWithNext().all { (one, next) -> next - one > 10 })

        fun isRed() = window().map { row -> row.any { it.red > 0.9f && it.green in 0.15f..0.35f && it.blue < 0.25f } }
        assertTrue("with no digits", isRed().none { it })
        turnTo(Tower(0, digits = "88"))
        assertTrue("not over the pictures", isRed().run { any { it } && indexOfLast { it } < middles[0] })
    }

    @Test
    fun itsFilmIsSeenToPassByAndThenItIsDark() {
        show(Tower(1), animated = true)
        val dark = window()

        for (from in listOf("in its place", "on its board")) {
            if (from == "on its board") turnTo(null)
            turnTo(Tower(1, 4))
            assertNotEquals("as it turns, $from before", dark, window())

            wait(1_400)
            assertEquals("in the end", dark, window())
        }
    }

    @Test
    fun itTurnsOnToTheSameEndWhenSomethingElseIsSaid() {
        show(Tower(1), animated = true)
        val dark = window()

        turnTo(Tower(1, 4))
        wait(200)
        compose.runOnUiThread { said = "Ann retreats" }
        wait()
        assertNotEquals("as it turns on", dark, window())

        wait(1_150)
        assertEquals("no later than without that", dark, window())
    }

    @Test
    fun itIsWhereItEndsOnceItWouldHaveTurnedWithoutAnimations() {
        show(Tower(1))
        val dark = window()

        turnTo(Tower(1, 4))
        compose.mainClock.advanceTimeBy(1_400)
        assertEquals(dark, window())
    }

    @Test
    fun digitsThatFlashAreGoneEveryOtherMoment() {
        show(Tower(0, digits = "88"), animated = true)
        val lit = window()

        turnTo(Tower(0, digits = "88", isFlashing = true))
        val looks = List(10) {
            wait(60)
            window() == lit
        }
        assertTrue("$looks", true in looks && false in looks)
    }
}
