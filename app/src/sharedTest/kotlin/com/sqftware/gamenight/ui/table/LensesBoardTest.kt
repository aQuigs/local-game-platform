package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.change
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.LensTone
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LensesBoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val id = PileId("lenses")
    private val red = Move.Press(id, button = 1)
    private val start = Move.Press(id, button = Lenses.START)
    private val played = mutableListOf<Move>()
    private val sounded = mutableListOf<Pair<Heard, Boolean>>()
    private val toy get() = compose.onNodeWithTag(pileTag(id))
    private val redAt = Offset(0.8f, 0.2f)
    private var lenses by mutableStateOf(Lenses(on = 480, off = 90))

    private fun show(vararg moves: Move, isExample: Boolean = false) = compose.show {
        val held = { heard: Heard ->
            sounded += heard to true
            { sounded += heard to false }
        }

        CompositionLocalProvider(LocalHeld provides held) {
            val pile = PileView(id, "", PileLayout.STACK, listOf(lenses), kind = PieceKind.LENSES)

            GameTable(TableUi(TableView(listOf(pile), holdsTaps = false), listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to moves.toList()), isExample = isExample), onMove = { _, move -> played += move })
        }
    }

    /** Taps the toy at a point in widths of it from its corner. */
    private fun tap(x: Float, y: Float) = toy.performTouchInput {
        down(Offset(x, y) * width.toFloat())
        up()
    }

    private fun isLit(color: String) = compose.shows(hasStateDescription(color))

    @Test
    fun aPictureOfAGameHasTheLensLitThatWasPressedLast() {
        lenses = lenses.copy(presses = listOf(Lenses.Press(0, bea), Lenses.Press(1, bea)), pressed = 2)
        show(isExample = true)

        toy.assert(hasStateDescription("Red"))
        assertEquals(emptyList<Pair<Heard, Boolean>>(), sounded)
    }

    @Test
    fun aPressInAGameThatIsReplayedLightsWhoeverMadeIt() {
        show(isExample = true)

        lenses = lenses.copy(presses = listOf(Lenses.Press(1, ann)), pressed = 1)
        compose.waitUntil("the lens to light", 5_000) { isLit("Red") }
    }

    @Test
    fun aPressLightsAndSoundsItsLensFromWhenTheFingerComesDownUntilItIsUpAndIsSentAtOnce() {
        show(red, start)

        toy.performTouchInput { down(redAt * width.toFloat()) }
        assertEquals(listOf<Move>(red), played)
        assertEquals(listOf(LensTone.RED to true), sounded)
        toy.assert(hasStateDescription("Red"))

        toy.performTouchInput { up() }
        compose.waitUntil("the lens to go dark", 5_000) { !isLit("Red") }
        assertEquals(listOf(LensTone.RED to true, LensTone.RED to false), sounded)
    }

    @Test
    fun aTouchTakenAwayLetsGoOfItsLensAndASecondFingerOnItPressesNothing() {
        show(red, start)

        toy.performTouchInput {
            down(0, redAt * width.toFloat())
            down(1, redAt * width.toFloat())
            cancel()
        }
        compose.waitUntil("the lens to go dark", 5_000) { !isLit("Red") }
        assertEquals(listOf<Move>(red), played)
        assertEquals(listOf(LensTone.RED to true, LensTone.RED to false), sounded)
    }

    @Test
    fun theBuzzTakesTheSpeakerFromALensHeldDown() {
        show(red)

        toy.performTouchInput { down(redAt * width.toFloat()) }
        compose.change { lenses = lenses.copy(signals = listOf(1), on = 2_500, isBuzzing = true) }
        compose.waitUntil("the tone to stop", 5_000) { sounded.lastOrNull() == LensTone.RED to false }
        toy.assert(hasStateDescription("Red"))
    }

    @Test
    fun aLensNotOfferedDoesNothingAndStartIsPressedNearItsCap() {
        show(red, start)

        tap(0.2f, 0.8f)
        tap(0.5f, 0.5f)
        assertEquals(emptyList<Move>(), played)

        tap(0.53f, 0.6f)
        assertEquals(listOf<Move>(start), played)
        assertEquals(emptyList<Pair<Heard, Boolean>>(), sounded)
    }

    @Test
    fun twoQuickPressesOfALensElsewhereLightAndSoundTwiceWithADarkGapBetween() {
        show()
        compose.mainClock.autoAdvance = false

        compose.change { lenses = lenses.copy(presses = listOf(Lenses.Press(1, bea)), pressed = 1) }
        compose.mainClock.advanceTimeBy(300)
        assertTrue(isLit("Red"))

        compose.change { lenses = lenses.copy(presses = lenses.presses + Lenses.Press(1, bea), pressed = 2) }
        compose.mainClock.advanceTimeBy(50)
        assertFalse("dark between", isLit("Red"))
        assertEquals(listOf(LensTone.RED to true, LensTone.RED to false), sounded)

        compose.mainClock.advanceTimeBy(100)
        assertTrue(isLit("Red"))
        assertEquals(listOf(LensTone.RED to true, LensTone.RED to false, LensTone.RED to true), sounded)
    }
}
