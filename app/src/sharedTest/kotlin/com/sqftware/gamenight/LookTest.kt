package com.sqftware.gamenight

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.Felt
import com.sqftware.gamenight.ui.theme.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LookTest : PhonesNearby() {
    private fun choose(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    private fun assertOn(felt: Felt) {
        // Down the edge of the screen, where nothing is laid on the cloth
        val cloth = compose.pixels().run { List(height) { get(0, it) } }

        assertTrue("the cloth has no nap", cloth.distinct().size > 10)
        for (channel in listOf(Color::red, Color::green, Color::blue)) {
            assertEquals(channel(felt.cloth).toDouble(), cloth.map(channel).average(), 0.05)
        }
    }

    @Test
    fun aLookIsChosenFromHomeAndWornAtOnce() {
        val ann = phone("Ann")
        show(ann)
        shoot("look-home")

        tap("Look")
        compose.onNodeWithText("Green").assertIsSelected()
        compose.onNodeWithText("Lattice").assertIsSelected()
        shoot("look-green-lattice")

        choose("Burgundy")
        choose("Stripes")
        compose.onNodeWithText("Green").assertIsNotSelected()
        compose.onNodeWithText("Burgundy").assertIsSelected()
        compose.onNodeWithText("Stripes").assertIsSelected()
        assertEquals(Look(Felt.BURGUNDY, CardBack.STRIPES), ann.look)
        assertOn(Felt.BURGUNDY)
        shoot("look-burgundy-stripes")

        compose.back()
        tap("War")
        tap("Deal")
        compose.turnACard(Seat(0))
        assertOn(Felt.BURGUNDY)
        shoot("table-burgundy-stripes")
    }

    @Test
    fun aGuestSeesTheHostsLookUntilItLeaves() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        ann.does { wear(Look(Felt.BLUE, CardBack.DOTS)) }
        bea.does { wear(Look(Felt.BURGUNDY, CardBack.STRIPES)) }
        ann.hostsWar()
        show(bea)

        joinByTouch("Ann")
        awaitText("Waiting for Ann to deal")
        assertOn(Felt.BLUE)
        shoot("look-hosts-lobby")

        ann.deals()
        await("the table") { bea.link() != null && !compose.shows("Waiting for Ann to deal") }
        assertOn(Felt.BLUE)
        shoot("look-hosts-table")

        ann.does { home() }
        awaitText("Ann closed the table.")
        tap("OK")
        assertOn(Felt.BURGUNDY)
    }
}
