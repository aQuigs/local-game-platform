package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Monkey
import com.sqftware.gamenight.table.Monkeys.Pose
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

@RunWith(AndroidJUnit4::class)
class MonkeysTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val pile = PileId("toy")
    private val hold = Move.Hold(pile)
    private val letGo = hold.copy(isHeld = false)
    private val played = mutableListOf<Move.Hold>()

    /** With so many on the chain, one under the other from the hand, and the others lying. */
    private fun toy(hanging: Int) = Monkeys(
        List(Monkeys.ALL) { if (it < hanging) Monkey(1000, 1500 - it * Monkeys.fine(Monkeys.REACH), pose = Pose.HANGING) else Monkey(300 + it * 120, 300) },
        Monkeys.Hand(1000, 1700).takeIf { hanging > 0 },
    )

    private var toy by mutableStateOf(toy(0))
    private var isOffered by mutableStateOf(true)
    private val board get() = compose.onNodeWithTag(pileTag(pile))

    private fun show() = compose.show {
        val view = TableView(listOf(PileView(pile, "Monkeys", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)), holdsTaps = false)

        GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), if (isOffered) mapOf(ann to listOf(hold)) else emptyMap()), onMove = { _, move -> played += move as Move.Hold })
    }

    private fun press(x: Int, y: Int) = board.performTouchInput { down(heldAt(hold.copy(x = x, y = y), visibleSize.toSize())) }

    private fun after(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    /** That the last hold sent is under a finger that pressed there while nothing hung, now that so many do. */
    private fun assertLastSent(x: Int, y: Int, hanging: Int = 0) {
        val size = board.fetchSemanticsNode().size.toSize()
        val (pressed, sent) = heldAt(hold.copy(x = x, y = y), size) to heldAt(played.last(), size, hanging)

        assertEquals("$played", true, played.last().isHeld)
        assertEquals("$played", pressed.x, sent.x, 3f)
        assertEquals("$played", pressed.y, sent.y, 3f)
    }

    @Test
    fun aFingerHoldsWhereItIsUntilItLiftsWhichLetsGo() {
        show()
        press(400, 300)
        after(200)
        assertLastSent(400, 300)

        board.performTouchInput { moveTo(heldAt(hold.copy(x = 1200, y = 2000), visibleSize.toSize())) }
        after(200)
        assertLastSent(1200, 2000)

        board.performTouchInput { up() }
        after(200)
        assertEquals(letGo, played.last())
    }

    @Test
    fun aLongerChainBringsMoreInSightUnderAFingerThatKeepsStill() {
        show()
        press(1200, 1400)
        after(200)
        compose.change { toy = toy(Monkeys.ALL) }
        after(ZOOM_MILLIS + 200L)
        assertLastSent(1200, 1400, hanging = Monkeys.ALL)
        assertTrue("$played", played.last().y > 1500)

        // As much until the chain is put down, however few are left of it
        compose.change { toy = toy(2) }
        after(ZOOM_MILLIS + 200L)
        assertLastSent(1200, 1400, hanging = Monkeys.ALL)
    }

    @Test
    fun aHoldIsLetGoAsItIsFirstOfferedAndSentTwiceMoreForOneLostOnTheWay() {
        show()
        after(200)
        assertEquals(listOf(letGo), played)

        press(1000, 1000)
        after(3000)
        assertEquals(3, played.count { it.isHeld })
    }

    @Test
    fun aFingerStillDownGoesOnHoldingAfterAPauseAndOneThatLiftedInItLetsGo() {
        toy = toy(1)
        show()
        press(1000, 1700)
        after(200)
        compose.change { isOffered = false }
        after(500)
        compose.change { isOffered = true }
        after(200)
        assertLastSent(1000, 1700)
        assertEquals("but for when it was first offered", 1, played.count { !it.isHeld })

        compose.change { isOffered = false }
        board.performTouchInput { up() }
        after(200)
        compose.change { isOffered = true }
        after(200)
        assertEquals(letGo, played.last())
    }

    @Test
    fun aPressHoldsNothingOnceItsChainIsPutDown() {
        toy = toy(1)
        show()
        press(1000, 1700)
        after(200)
        compose.change {
            isOffered = false
            toy = toy(0)
        }
        after(200)
        compose.change { isOffered = true }
        after(200)

        assertEquals(letGo, played.last())
    }

    @Test
    fun nothingHoldsWhileItIsNotOffered() {
        isOffered = false
        show()
        press(1000, 1000)
        after(500)

        assertEquals(emptyList<Move.Hold>(), played)
    }
}
