package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Stick.Hole
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tube
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TubeTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("tube")
    private val aside = PileId("pulled")
    private val pulls = listOf(1, 2).map { Move.Play(id, listOf(it), aside, word = "Pull") }
    private val played = mutableListOf<Move>()

    /** One from left to right and one from front to back, as long as nobody has turned the tube. */
    private val sticks = listOf(Stick(Hole(20, 0), Hole(0, 0), Dye.RED), Stick(Hole(30, 4), Hole(10, 4), Dye.YELLOW))
    private val view = TableView(
        listOf(
            PileView(id, "1 marble left", PileLayout.STACK, listOf(Tube(listOf(Tube.Ball(0, 0, 500)), listOf(ann, null, Seat(1), null), Dye.BLUE)) + sticks, kind = PieceKind.TUBE),
            PileView(aside, "Sticks pulled", PileLayout.ASIDE, emptyList(), kind = PieceKind.TUBE),
        ),
        holdsTaps = false,
    )

    private fun show() = compose.show {
        GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true), SeatUi(Seat(1), "Bea", toAct = false, here = false)), mapOf(ann to pulls)), onMove = { _, move -> played += move })
    }

    private fun touch(act: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag(pileTag(id)).performTouchInput(act)

    /** Where a [stick] is out of the tube on the side of its first hole, once that has been [turned] from how it starts. */
    private fun TouchInjectionScope.end(stick: Stick, turned: Float = 0f): Offset {
        val end = stick.from.run { Aloft(x.toFloat() * 1.8f, y.toFloat() * 1.8f, z.toFloat()) }.turned(TURNED + turned)

        return (end.seen - inPicture(Offset.Zero, width)) / (inPicture(Offset(1f, 0f), width) - inPicture(Offset.Zero, width)).x
    }

    private fun pull() = compose.onNodeWithText("Pull").performClick()

    @Test
    fun aTapPicksTheNearestStickAndAnotherInsteadUntilThePull() {
        show()

        touch { click(end(sticks[0])) }
        touch { click(end(sticks[1])) }
        assertEquals(emptyList<Move>(), played)
        pull()

        assertEquals(listOf<Move>(pulls[1]), played)
    }

    @Test
    fun aDragTurnsTheTubeAndPicksNothing() {
        show()

        // About a quarter of the way around
        touch { swipe(centerLeft, centerLeft + Offset(width / 3f + viewConfiguration.touchSlop, 0f), durationMillis = 400) }
        compose.onNodeWithText("Pull").assertDoesNotExist()

        touch { click(end(sticks[0], turned = turn(width / 3f, width))) }
        pull()
        assertEquals(listOf<Move>(pulls[0]), played)
    }

    /** Which way a [stick] points out of the tube at its first hole. */
    private fun TouchInjectionScope.out(stick: Stick) = (end(stick) - end(stick.run { copy(from = to, to = from) })).run { this / getDistance() }

    /** So many times as [far] outward from the end of a [stick] as pulls it, or inward where less than none. */
    private fun TouchInjectionScope.slide(stick: Stick, far: Float) = swipe(end(stick), end(stick) + out(stick) * (far * SlidOut.toPx()), durationMillis = 400)

    @Test
    fun theStickPickedIsPulledByASlideOutward() {
        show()
        touch { click(end(sticks[0])) }

        touch { slide(sticks[0], 0.9f) }
        assertEquals("too short", emptyList<Move>(), played)
        compose.onNodeWithText("Pull").assertExists()

        touch { slide(sticks[0], 1.5f) }
        assertEquals(listOf<Move>(pulls[0]), played)
    }

    @Test
    fun eitherEndOfTheStickSlidesOut() {
        show()
        touch { click(end(sticks[0])) }

        touch { slide(sticks[0].run { copy(from = to, to = from) }, 1.5f) }
        assertEquals(listOf<Move>(pulls[0]), played)
    }

    @Test
    fun aSlideInwardOrOnAStickThatIsNotPickedPullsNone() {
        show()

        touch { slide(sticks[0], 1.5f) }
        compose.onNodeWithText("Pull").assertDoesNotExist()
        assertEquals("not picked", emptyList<Move>(), played)
    }

    @Test
    fun aSlideInwardTurnsTheTube() {
        show()
        touch { click(end(sticks[0])) }

        touch { slide(sticks[0], -1.5f) }
        assertEquals(emptyList<Move>(), played)
        compose.onNodeWithText("Pull").assertExists()
    }

    @Test
    fun aDragThatTurnedTheTubePullsNoStickOnItsWayBack() {
        show()
        touch { click(end(sticks[0])) }

        touch {
            val from = end(sticks[0])
            down(from)
            for (far in listOf(-2f, -4f, -2f, 0f, 2f, 4f)) moveTo(from + out(sticks[0]) * (far * SlidOut.toPx()))
            up()
        }
        assertEquals(emptyList<Move>(), played)
    }

    @Test
    fun aTapAwayFromEveryStickPicksNone() {
        show()

        touch { click(Offset(width / 2f, height - 2f)) }
        compose.onNodeWithText("Pull").assertDoesNotExist()
    }
}
