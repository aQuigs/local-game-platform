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

    @Test
    fun aTapAwayFromEveryStickPicksNone() {
        show()

        touch { click(Offset(width / 2f, height - 2f)) }
        compose.onNodeWithText("Pull").assertDoesNotExist()
    }
}
