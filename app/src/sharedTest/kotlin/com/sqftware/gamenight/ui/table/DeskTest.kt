package com.sqftware.gamenight.ui.table

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Desk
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
class DeskTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val bob = Seat(1)
    private val id = PileId("desk")
    private val played = mutableListOf<Pair<Seat, Move.Flick>>()

    private val lying = Desk(ann, Desk.Football(500, 2000, 32))
    private val standing = Desk(ann, Desk.Football(0, 4000, 385), isGoal = true)

    private fun show(desk: Desk, here: List<Seat>) = compose.show {
        val view = TableView(listOf(PileView(id, "Desk", PileLayout.STACK, listOf(desk), kind = PieceKind.DESK)), holdsTaps = false)
        val seats = listOf(ann to "Ann", bob to "Bob").map { (seat, name) -> SeatUi(seat, name, toAct = seat == desk.near, here = seat in here) }

        GameTable(TableUi(view, seats, if (desk.near in here) mapOf(desk.near to listOf(Move.Flick(id))) else emptyMap()), onMove = { seat, move -> played += seat to move as Move.Flick })
    }

    private fun touch(act: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag(pileTag(id)).performTouchInput(act)

    /** Goes from the ball of a [desk] as it is seen, so many of the picture's thousandths in a tenth of a second. */
    private fun flick(desk: Desk, right: Float, down: Float) = touch {
        val from = desk.ballAt() * (width / 1000f)

        swipe(from, from + Offset(right, down) * (width / 1000f), durationMillis = 100)
    }

    private fun assertFlicked(seat: Seat, aside: Int, ahead: Int) {
        val (by, move) = played.single()

        assertEquals(seat, by)
        assertEquals("$move", aside.toFloat(), move.aside.toFloat(), 400f)
        assertEquals("$move", ahead.toFloat(), move.ahead.toFloat(), 400f)
    }

    @Test
    fun aSwipeFromTheBallFlicksItAsFastAsTheFingerWent() {
        show(lying, listOf(ann))
        flick(lying, right = 60f, down = -200f)

        assertFlicked(ann, aside = 600, ahead = 2000)
    }

    @Test
    fun aKickIsFlickedInTheSameWay() {
        show(standing, listOf(ann))
        flick(standing, right = 0f, down = -200f)

        assertFlicked(ann, aside = 0, ahead = 2000)
    }

    @Test
    fun onePhoneHasBothFlickAwayFromThemselves() {
        val desk = lying.copy(near = bob)
        show(desk, listOf(ann, bob))
        flick(desk.across(), right = -60f, down = 200f)

        assertFlicked(bob, aside = 600, ahead = 2000)
    }

    @Test
    fun oneAcrossThePhoneKicksAwayFromThemselvesToo() {
        show(standing.copy(near = bob), listOf(ann, bob))
        // It is drawn upside down for them
        touch {
            val from = bottomRight - standing.ballAt() * (width / 1000f)

            swipe(from, from + Offset(-60f, 200f) * (width / 1000f), durationMillis = 100)
        }

        assertFlicked(bob, aside = 600, ahead = 2000)
    }

    @Test
    fun aFingerThatStopsBeforeItLiftsFlicksNothing() {
        show(lying, listOf(ann))
        touch {
            val from = lying.ballAt() * (width / 1000f)

            down(from)
            for (step in 1..5) moveTo(from - Offset(0f, 40f * step) * (width / 1000f))
            advanceEventTime(300)
            up()
        }

        assertTrue("$played", played.isEmpty())
    }

    @Test
    fun nothingElseFlicksIt() {
        show(lying, listOf(ann))

        // A touch, a swipe toward its player, and one far from the ball
        touch { click(lying.ballAt() * (width / 1000f)) }
        flick(lying, right = 0f, down = 200f)
        touch { swipe(topLeft, topLeft + Offset(0f, height / 4f), durationMillis = 100) }
        touch { swipe(Offset(width * 0.1f, height * 0.3f), Offset(width * 0.1f, 0f), durationMillis = 100) }

        assertTrue("$played", played.isEmpty())
    }

    @Test
    fun aPlayerWhoseTurnItIsNotCannotFlick() {
        show(lying, listOf(bob))
        flick(lying.across(), right = 0f, down = -200f)

        assertTrue("$played", played.isEmpty())
    }
}
