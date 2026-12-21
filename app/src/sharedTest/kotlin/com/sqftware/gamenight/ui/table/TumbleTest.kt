package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RouletteWheel
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Dice on their way to rest, with the clock stopped while they are. */
@RunWith(AndroidJUnit4::class)
class TumbleTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private var view by mutableStateOf(dice(null, times = 0))

    private fun dice(face: Int?, times: Int) = TableView(listOf(PileView(PileId("dice", ann), "", PileLayout.ROW, listOf(face?.let(::Die)), kind = PieceKind.DIE, rolls = listOf(times))))

    private fun show(animated: Boolean = true) {
        compose.mainClock.autoAdvance = false
        compose.show { GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = false, here = true)), emptyMap()), onMove = { _, _ -> }, animated = animated) }
        compose.mainClock.advanceTimeBy(100)
    }

    private fun roll(face: Int, times: Int) {
        compose.runOnUiThread { view = dice(face, times) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
    }

    /** Whether the die shows the [face] it was rolled to, which it says only then. */
    private fun rests(face: Int) = compose.onAllNodesWithContentDescription("Die showing $face", useUnmergedTree = true).fetchSemanticsNodes().size == 1

    private fun assertTumblesTo(face: Int) {
        assertFalse("at first", rests(face))

        compose.mainClock.advanceTimeBy(1_000)
        assertTrue("in the end", rests(face))
    }

    @Test
    fun theFirstRollOfAGameTumbles() {
        show()
        roll(4, times = 1)

        assertTumblesTo(4)
    }

    @Test
    fun aRollDuringAGameTumbles() {
        view = dice(4, times = 1)
        show()
        assertTrue("a game come back to", rests(4))

        roll(6, times = 2)
        assertTumblesTo(6)
    }

    @Test
    fun aRollSetsOffWhenItsSoundDoes() {
        lateinit var sounds: CoroutineScope
        var tumble: Tumble? = null
        var heard = false
        compose.mainClock.autoAdvance = false
        compose.show {
            sounds = rememberCoroutineScope()
            CompositionLocalProvider(LocalFlight provides rememberFlight(view, animated = true)) { tumble = rememberTumble(view.piles.single(), 0) }
        }
        compose.mainClock.advanceTimeBy(100)

        compose.runOnUiThread {
            view = dice(4, times = 1)
            sounds.launch {
                awaitMotion()
                heard = true
            }
        }
        compose.waitForIdle()
        while (!heard) compose.mainClock.advanceTimeByFrame()
        assertEquals("not yet", 1f, tumble?.left?.value)

        compose.mainClock.advanceTimeByFrame()
        assertTrue("in the next frame", checkNotNull(tumble).left.value < 1f)
    }

    @Test
    fun nothingTumblesForAPlayerWhoWantsNoAnimations() {
        show(animated = false)
        roll(4, times = 1)

        assertTrue(rests(4))
    }

    @Test
    fun withoutAnimationsAPropStillTakesItsTimeToTellWhereItComesTo() {
        val wheel = RouletteWheel()
        var turn by mutableStateOf(0)
        var tumble: Tumble? = null
        compose.mainClock.autoAdvance = false
        compose.show {
            val pile = PileView(PileId("wheel"), "", PileLayout.STACK, listOf(wheel), kind = PieceKind.PROP, rolls = listOf(turn))
            CompositionLocalProvider(LocalFlight provides rememberFlight(TableView(listOf(pile)), animated = false)) { tumble = rememberTumble(pile, 0) }
        }
        compose.mainClock.advanceTimeBy(100)
        assertNull("one come back to", tumble)

        compose.runOnUiThread { turn = 1 }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(wheel.millis - 100L)
        assertEquals(1f, tumble?.left?.value)

        compose.mainClock.advanceTimeBy(200)
        assertEquals(0f, tumble?.left?.value)
    }
}
