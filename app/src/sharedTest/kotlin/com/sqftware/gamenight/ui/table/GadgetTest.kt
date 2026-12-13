package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Handled
import com.sqftware.gamenight.platform.Handling
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Control
import com.sqftware.gamenight.table.Gadget
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GadgetTest {
    @get:Rule
    val compose = createComposeRule()

    private val ann = Seat(0)
    private val id = PileId("gadget")
    private val gadget = Gadget(
        listOf(
            Gadget.Part(Control.PRESS, "Press", 200, 400, 300, 300),
            Gadget.Part(Control.TWIST, "Twist", 400, 100, 300, 300),
            Gadget.Part(Control.PULL, "Pull", 200, 800, 300, 150),
            Gadget.Part(Control.FLICK, "Flick", 100, 100, 100, 250),
            Gadget.Part(Control.SHAKE, "Shake", 0, 0, 800, 1000),
        ),
    )
    private val played = mutableListOf<Move>()

    private val handled = MutableSharedFlow<Handled>(extraBufferCapacity = 2)

    private fun show() = compose.show {
        val view = TableView(listOf(PileView(id, "Gadget", PileLayout.STACK, listOf(gadget), kind = PieceKind.GADGET)), holdsTaps = false)

        CompositionLocalProvider(LocalHandling provides Handling { handled }) {
            GameTable(TableUi(view, listOf(SeatUi(ann, "Ann", toAct = true, here = true)), mapOf(ann to gadget.parts.map { Move.Say(it.word) })), onMove = { _, move -> played += move })
        }
    }

    /** From one place to another, in thousandths of the gadget's height. */
    private fun TouchInjectionScope.drag(vararg through: Pair<Int, Int>) {
        val places = through.map { (x, y) -> Offset(x.toFloat(), y.toFloat()) * (height / 1000f) }

        down(places.first())
        places.drop(1).forEach { moveTo(it) }
        up()
    }

    private fun drag(vararg through: Pair<Int, Int>) = compose.onNodeWithTag(pileTag(id)).performTouchInput { drag(*through) }

    private fun assertUsed(vararg words: String) = assertEquals(words.map { Move.Say(it) }, played)

    @Test
    fun eachPartIsUsedInItsOwnWay() {
        show()

        drag(350 to 550)
        drag(550 to 120, 680 to 250)
        drag(350 to 850, 350 to 940)
        drag(150 to 120, 220 to 120)
        assertUsed("Press", "Twist", "Pull", "Flick")
    }

    @Test
    fun aPartThatIsNotMovedFarEnoughIsNotUsed() {
        show()

        drag(550 to 120, 600 to 125)
        drag(350 to 850, 350 to 900)
        drag(150 to 120, 150 to 150)
        assertUsed()
    }

    @Test
    fun oneTouchUsesAPartOnce() {
        show()

        drag(350 to 850, 350 to 940, 350 to 850, 350 to 940)
        assertUsed("Pull")
    }

    @Test
    fun theWholeDeviceIsTwistedAndShaken() {
        show()
        compose.waitUntil { handled.subscriptionCount.value > 0 }

        handled.tryEmit(Handled.TWISTED)
        compose.waitUntil { played.size == 1 }
        handled.tryEmit(Handled.SHAKEN)
        compose.waitUntil { played.size == 2 }
        assertUsed("Twist", "Shake")
    }

    @Test
    fun onlyAShakeHasAButton() {
        show()

        compose.onNodeWithText("Press").assertDoesNotExist()
        compose.onNodeWithText("Shake").performClick()
        assertUsed("Shake")
    }
}
