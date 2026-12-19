package com.sqftware.gamenight.ui.table

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Monkeys
import com.sqftware.gamenight.table.Monkeys.Monkey
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Vector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    /** All of them lying in two rows, and where an arm of each is. */
    private val table = Monkeys(List(Monkeys.ALL) { Monkey(40_000 + 24_000 * (it % 6), 30_000 + 30_000 * (it / 6)) })
    private val arms = table.monkeys.map { it.hooks[0] }

    /** What the host shows, which is what it is told where it [answers], and what it has been told and this phone's player has heard. */
    private var toy by mutableStateOf(table)
    private var isOffered by mutableStateOf(true)
    private var isTurned by mutableStateOf(false)
    private var answers = true
    private val told = mutableListOf<Monkeys>()
    private val heard = mutableListOf<Heard>()
    private val board get() = compose.onNodeWithTag(pileTag(pile))

    private fun view(toy: Monkeys) = TableView(listOf(PileView(pile, "Monkeys", PileLayout.STACK, listOf(toy), kind = PieceKind.MONKEYS)), holdsTaps = false)

    /**
     * The table stays as it was dealt, and only the newest snapshot has what the host shows, as the app has a pile that moves many times a
     * second. The clock is the test's from then on: a toy in hand is never still, so the screen is never idle.
     */
    private fun show() {
        val newest = derivedStateOf<Snapshot?> { Snapshot(0, view(toy), emptyList(), 0, setOf(ann), null) }

        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }) {
                // As wide and low as a phone on its side, the seat played here is beside the table
                GameTable(TableUi(view(table), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), if (isOffered) mapOf(ann to listOf(hold)) else emptyMap(), newest = newest), modifier = if (isTurned) Modifier.size(400.dp, 300.dp) else Modifier, onMove = { _, move ->
                    told += (move as Move.Hold).held as Monkeys
                    if (answers) toy = told.last()
                })
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun press(at: Vector) = board.performTouchInput { down(feltAt(at, visibleSize.toSize())) }

    private fun lift() = board.performTouchInput { up() }

    private fun after(millis: Long) = compose.mainClock.advanceTimeBy(millis)

    /** Changes what the board is drawn from, which it then is before anything else happens. */
    private fun change(to: () -> Unit) {
        compose.change(to)
        after(50)
    }

    /** Whether a monkey is on the chain, and whether it still lies on the felt. */
    private fun Monkey.hooked() = isOfChain to (floor != null)

    @Test
    fun aPressPicksUpTheMonkeyUnderItAndTheHandComesAfterTheFinger() {
        val over = Vector(120.0, 150.0)

        show()
        press(arms[0])
        after(300)
        assertEquals(true to true, told.last().monkeys[0].hooked())

        board.performTouchInput { moveTo(feltAt(over, visibleSize.toSize())) }
        after(700)
        val hand = checkNotNull(told.last().hand).at
        assertEquals("$hand", over.x, hand.x, 1.0)
        assertEquals("$hand", over.y, hand.y, 1.0)
        assertEquals(true to false, told.last().monkeys[0].hooked())
    }

    @Test
    fun aFingerThatLiftsLetsGoWhichIsHeardHereAtOnceAndNothingMoreIsToldOfIt() {
        show()
        press(arms[0])
        after(300)
        lift()
        after(1000)
        val all = told.size

        assertEquals(0, told.last().kept)
        assertTrue(told.last().isAtRest)
        assertEquals(listOf<Heard>(Cue.MONKEY_LANDED), heard)

        after(3000)
        assertEquals(all, told.size)
    }

    @Test
    fun whatTheHostDoesNotShowIsToldAgainEverySecond() {
        answers = false
        show()
        press(arms[0])
        after(300)
        lift()
        after(500)
        val last = told.last()
        val all = told.size

        // A tick comes twice where the machine is late with one
        after(3000)
        assertTrue("${told.size - all} more", told.size - all in 2..6)
        assertEquals(setOf(last), told.drop(all).toSet())
    }

    @Test
    fun noFingerPicksUpAnotherUntilTheGameHasClearedWhatTheChainKept() {
        show()
        press(arms[0])
        after(300)
        lift()
        after(500)
        val down = told.last()

        press(arms[5])
        after(300)
        lift()
        assertEquals(down, told.last())

        // As the game makes of it for the next turn, on a screen that never saw its host end this one
        change { toy = down.copy(kept = null) }
        press(arms[5])
        after(300)
        assertEquals(true to true, told.last().monkeys[5].hooked())
    }

    @Test
    fun aChainIsLetGoWhereItsHolderHasItThoughTheTableIsLaidOutAnewAndStaysInTheAirForItsHost() {
        answers = false
        show()
        press(arms[0])
        after(100)
        board.performTouchInput { moveTo(feltAt(Vector(120.0, 150.0), visibleSize.toSize())) }
        after(700)
        assertNotNull(told.last().hand)

        change { isTurned = true }
        lift()
        after(1500)
        assertEquals("not from what its host showed last, where it lies", listOf(0, null, false to true), told.last().run { listOf(kept, hand, monkeys[0].hooked()) })
        assertEquals(emptyList<Heard>(), heard)
    }

    @Test
    fun aFingerStillDownGoesOnHoldingAfterAPauseAndOneThatLiftedInItLetsGo() {
        val over = Vector(120.0, 150.0)

        show()
        press(arms[0])
        after(500)
        change { isOffered = false }
        val paused = told.size
        board.performTouchInput { moveTo(feltAt(over, visibleSize.toSize())) }
        after(500)
        assertEquals("while it is not offered", paused, told.size)

        change { isOffered = true }
        after(700)
        assertEquals("once it is again", over.y, checkNotNull(told.last().hand).at.y, 1.0)
        assertNull(told.last().kept)

        change { isOffered = false }
        lift()
        after(200)
        change { isOffered = true }
        after(500)
        assertEquals(0, told.last().kept)
    }

    @Test
    fun nothingHoldsWhileItIsNotOfferedAndNothingIsToldOfAToyThatLiesStill() {
        isOffered = false
        show()
        press(arms[0])
        after(500)
        lift()
        change { isOffered = true }
        after(1500)
        assertEquals(emptyList<Monkeys>(), told)

        // Offered by now, as a press shows
        press(arms[0])
        after(300)
        assertEquals(true to true, told.last().monkeys[0].hooked())
    }
}
