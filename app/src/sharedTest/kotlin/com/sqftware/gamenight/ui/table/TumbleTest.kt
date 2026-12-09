package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.Die
import com.sqftware.gamenight.cards.PieceKind
import com.sqftware.gamenight.cards.PileId
import com.sqftware.gamenight.cards.PileLayout
import com.sqftware.gamenight.cards.PileView
import com.sqftware.gamenight.cards.TableView
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.show
import org.junit.Assert.assertFalse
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
    private var view by mutableStateOf(dice(4, times = 1))

    private fun dice(face: Int, times: Int) = TableView(listOf(PileView(PileId("dice", ann), "", PileLayout.ROW, listOf(Die(face)), kind = PieceKind.DIE, rolls = listOf(times))))

    private fun show(isDeal: Boolean, animated: Boolean = true) {
        compose.mainClock.autoAdvance = false
        compose.show { CardTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = false, here = true)), emptyMap(), isDeal = isDeal), onMove = { _, _ -> }, animated = animated) }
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
        show(isDeal = true)

        assertTumblesTo(4)
    }

    @Test
    fun aRollDuringAGameTumbles() {
        show(isDeal = false)
        assertTrue("a game come back to", rests(4))

        compose.runOnUiThread { view = dice(6, times = 2) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)
        assertTumblesTo(6)
    }

    @Test
    fun nothingTumblesForAPlayerWhoWantsNoAnimations() {
        show(isDeal = true, animated = false)

        assertTrue(rests(4))
    }
}
