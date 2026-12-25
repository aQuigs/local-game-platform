package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Yard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class YardTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bea = Seat(1)
    private val id = PileId("yard")
    private val hard = Move.Press(id)
    private val soft = hard.copy(isHard = false)
    private fun view(racer: Yard.Racer, other: Yard.Racer) = TableView(
        listOf(PileView(id, "4 balls in the yard", PileLayout.STACK, listOf(Yard(listOf(racer, other), listOf(Dye.RED, Dye.ORANGE, Dye.YELLOW, Dye.BLUE, Dye.PURPLE).mapIndexed { at, dye -> Yard.Ball(dye, at * 35 - 70, 380, 30) })), kind = PieceKind.YARD)),
        holdsTaps = false,
    )
    private val played = mutableListOf<Move>()
    private val heard = mutableListOf<Heard>()

    private fun show(vararg moves: Move, racer: Yard.Racer = Yard.Racer(), other: Yard.Racer = Yard.Racer(6, isComingBack = true, presses = 42), names: List<String> = listOf("Ann", "Bea")) = compose.show {
        CompositionLocalProvider(LocalHeard provides { heard += it }) {
            GameTable(TableUi(view(racer, other), listOf(SeatUi(ann, names[0], toAct = true, here = true), SeatUi(bea, names[1], toAct = true, here = false)), mapOf(ann to moves.toList())), onMove = { _, move -> played += move })
        }
    }

    /** Taps the yard [at] a point in widths of it from its corner. */
    private fun tap(at: Offset) = compose.onNodeWithTag(pileTag(id)).performTouchInput {
        down(at * width.toFloat())
        up()
    }

    @Test
    fun aFingerPressesItsOwnButtonAloneAndOnlyOnceEveryFingerBeforeIsUp() {
        show(hard)

        tap(Offset(0.5f, 0.3f))
        tap(buttonAt(1))
        assertEquals(emptyList<Move>(), played)

        val yard = compose.onNodeWithTag(pileTag(id))
        yard.performTouchInput { down(0, buttonAt(0) * width.toFloat()) }
        yard.performTouchInput { down(1, (buttonAt(0) + Offset(0.05f, 0f)) * width.toFloat()) }
        yard.performTouchInput { up(0) }
        yard.performTouchInput { down(0, buttonAt(0) * width.toFloat()) }
        assertEquals("the button held down all along", listOf<Move>(hard), played)

        yard.performTouchInput {
            up(0)
            up(1)
        }
        tap(buttonAt(0))
        assertEquals(listOf<Move>(hard, hard), played)
    }

    @Test
    fun aTapNearTheMiddleOfItsOwnButtonPressesItHard() {
        show(hard)

        tap(buttonAt(0))
        tap(buttonAt(0) + Offset(0.07f, 0f))
        tap(buttonAt(0) + Offset(0.09f, 0f))
        tap(buttonAt(0) + Offset(0.14f, 0f))

        assertEquals(listOf<Move>(hard, hard, soft), played)
    }

    @Test
    fun aPressIsHeardAsItIsMadeButFlipsItsRacerOverAtTheBowlOnlyIfHard() {
        show(hard, racer = Yard.Racer(Yard.STEPS - 1, presses = Yard.STEPS - 1))

        repeat(2) { tap(buttonAt(0) + Offset(0.09f, 0f)) }
        assertEquals("soft up to the bowl and at it", listOf<Heard>(Cue.PRESS, Cue.PRESS), heard)

        tap(buttonAt(0))
        assertEquals("and then hard", listOf<Heard>(Cue.PRESS, Cue.PRESS, Cue.PRESS, Cue.FLIP), heard)
    }

    @Test
    fun eachRacerHasItsPlayersNameBehindIt() {
        show(hard, racer = Yard.Racer(6, presses = 6))

        val tags = listOf(0, 1).map { compose.onNodeWithTag(racerTag(it)) }
        tags.zip(listOf("Ann", "Bea")).forEach { (tag, name) -> tag.onChild().assertTextEquals(name) }

        val (up, back) = tags.map { it.getUnclippedBoundsInRoot() }
        assertTrue("on its own track", up.right < back.left)
        assertTrue("below one going up, and above one as far up that is coming back", up.top > back.bottom)
    }

    @Test
    fun theNamesOfTwoAbreastInTheBowlWhereTheTracksAllButMeetDoNotCoverEachOther() {
        val there = Yard.Racer(Yard.STEPS, presses = Yard.STEPS)
        show(hard, racer = there, other = there, names = listOf("Bartholomew", "Maximiliana"))

        val (left, right) = listOf(0, 1).map { compose.onNodeWithTag(racerTag(it)).getUnclippedBoundsInRoot() }
        assertTrue("$left and $right", left.right <= right.left)
    }

    @Test
    fun theYardSaysWhatIsLeftInItAndPressesHardForThoseWhoCannotSeeIt() {
        show(hard)

        compose.onNodeWithContentDescription("4 balls in the yard").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<Move>(hard), played)
    }

    @Test
    fun aTouchDoesNothingWhileThereIsNothingToDo() {
        show()
        compose.onNodeWithTag(pileTag(id)).performTouchInput { down(center) }

        assertEquals(emptyList<Move>(), played)
        assertEquals(emptyList<Heard>(), heard)
    }
}
