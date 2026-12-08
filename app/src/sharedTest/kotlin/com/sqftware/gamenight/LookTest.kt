package com.sqftware.gamenight

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.cards.Notice
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.platform.Outcome
import com.sqftware.gamenight.platform.Seat
import com.sqftware.gamenight.ui.Wording
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.Felt
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.Look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LookTest : PhonesNearby() {
    private fun choose(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    /** At the edge of the screen, where nothing is laid on it. */
    private fun cloth() = compose.pixels().run { get(0, height / 2) }

    @Test
    fun aLookIsChosenFromHomeAndWornAtOnce() {
        val ann = phone("Ann")
        show(ann)
        shoot("look-home")

        tap("Look")
        compose.onNodeWithText("Green").assertIsSelected()
        compose.onNodeWithText("Lattice").assertIsSelected()
        compose.onNodeWithText("Storybook").assertIsSelected()
        shoot("look-green-lattice")

        choose("Burgundy")
        choose("Stripes")
        choose("Traditional")
        compose.onNodeWithText("Green").assertIsNotSelected()
        compose.onNodeWithText("Burgundy").assertIsSelected()
        compose.onNodeWithText("Stripes").assertIsSelected()
        compose.onNodeWithText("Traditional").assertIsSelected()
        assertEquals(Look(Felt.BURGUNDY, CardBack.STRIPES, FaceStyle.TRADITIONAL), ann.look)
        assertEquals(Felt.BURGUNDY.cloth, cloth())
        shoot("look-burgundy-stripes")

        compose.back()
        tap("War")
        tap("Deal")
        compose.turnACard(Seat(0))
        assertEquals(Felt.BURGUNDY.cloth, cloth())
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
        assertEquals(Felt.BLUE.cloth, cloth())
        shoot("look-hosts-lobby")

        ann.deals()
        await("the table") { bea.link() != null && !compose.shows("Waiting for Ann to deal") }
        assertEquals(Felt.BLUE.cloth, cloth())
        shoot("look-hosts-table")

        ann.does { home() }
        awaitText("Ann closed the table.")
        tap("OK")
        assertEquals(Felt.BURGUNDY.cloth, cloth())
    }

    @Test
    fun aCensoredPhoneSaysPoopheadWhateverItsHostSays() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(bea)

        tap("Look")
        compose.onNodeWithTag("censored").performScrollTo().assertIsOff().performClick().assertIsOn()
        shoot("look-censored")
        compose.back()
        compose.onNodeWithText("Liar").performScrollTo()
        compose.onNodeWithText("BS").assertDoesNotExist()
        compose.onNodeWithText("Poophead").performScrollTo()
        assertNoSwearing()
        shoot("home-censored")

        tap("Poophead")
        tap("How to play")
        compose.onNodeWithText("is the Poophead", substring = true).assertExists()
        assertNoSwearing()
        tap("Close")
        compose.back()

        ann.hosts(Shithead)
        assertEquals("Shithead", theTable().sign?.game)
        tap("Join a table nearby")
        awaitText("Poophead")
        assertNoSwearing()
        tap("Ann's table")
        awaitText("Waiting for Ann to deal")
        assertNoSwearing()
    }

    @Test
    fun aCensoredPhoneNamesAPoopheadAtTheEnd() {
        val seats = listOf(Seat(0), Seat(1))
        val players = listOf(Player(seats[0], "Ann"), Player(seats[1], "Bea"))
        val over = stillTable(seats[0], seats, Outcome(seats.map { setOf(it) }), Notice("is the Shithead", seats[1]))

        compose.runOnUiThread {
            compose.activity.setContent {
                GameNightTheme(wording = Wording(censored = true)) { TableScreen(players, listOf(over), Role.OnePhone(onPlayAgain = {}, onLeave = {})) }
            }
        }

        awaitText("Game over")
        assertTrue(compose.shows("Bea is the Poophead"))
        assertNoSwearing()
        shoot("over-censored")
    }

    private fun assertNoSwearing() = compose.onAllNodes(hasText("shithead", substring = true, ignoreCase = true)).assertCountEquals(0)
}
