package com.sqftware.gamenight

import androidx.activity.compose.setContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.shithead.Shithead
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.wonBy
import com.sqftware.gamenight.ui.Wording
import com.sqftware.gamenight.ui.table.Player
import com.sqftware.gamenight.ui.table.Role
import com.sqftware.gamenight.ui.table.TableScreen
import com.sqftware.gamenight.ui.theme.BlockSet
import com.sqftware.gamenight.ui.theme.CardBack
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.DominoSet
import com.sqftware.gamenight.ui.theme.FaceStyle
import com.sqftware.gamenight.ui.theme.Felt
import com.sqftware.gamenight.ui.theme.GameNightTheme
import com.sqftware.gamenight.ui.theme.Look
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LookTest : PhonesNearby() {
    private fun choose(title: String) = compose.onNodeWithText(title).performScrollTo().performClick()

    private fun assertOn(felt: Felt) {
        // Just inside the rail, where nothing is laid on the cloth
        val x = with(compose.density) { 9.dp.roundToPx() }
        val cloth = compose.pixels().run { List(height) { get(x, it) } }

        // By its hue, since how light it is depends on where the light falls
        fun hue(colors: List<Color>): List<Double> {
            val sums = listOf(Color::red, Color::green, Color::blue).map { channel -> colors.sumOf { channel(it).toDouble() } }

            return sums.map { it / sums.sum() }
        }

        val seen = hue(cloth)
        assertEquals(felt, Felt.entries.minBy { hue(listOf(it.cloth)).zip(seen).sumOf { (a, b) -> abs(a - b) } })
    }

    @Test
    fun aLookIsChosenFromHomeAndWornAtOnce() {
        val ann = phone("Ann")
        show(ann)
        shoot("look-home")

        tap("Look")
        compose.onNodeWithText("Green").assertIsSelected()
        compose.onNodeWithText("Lattice").assertIsSelected()
        compose.onNodeWithText("Storybook").assertIsSelected()
        compose.onNodeWithText("Ivory").assertIsSelected()
        compose.onNodeWithText("Colors").assertIsSelected()
        compose.onNodeWithText("White and black").assertIsSelected()
        shoot("look-green-lattice")

        choose("Burgundy")
        choose("Stripes")
        choose("Traditional")
        choose("Ruby")
        choose("Amber")
        choose("Maple and walnut")
        choose("Cat's eye")
        choose("Lagoon")
        choose("Walnut and brass")
        compose.onNodeWithText("Green").assertIsNotSelected()
        compose.onNodeWithText("Burgundy").assertIsSelected()
        compose.onNodeWithText("Stripes").assertIsSelected()
        compose.onNodeWithText("Traditional").assertIsSelected()
        compose.onNodeWithText("Ruby").assertIsSelected()
        compose.onNodeWithText("Amber").assertIsSelected()
        compose.onNodeWithText("Maple and walnut").assertIsSelected()
        compose.onNodeWithText("Cat's eye").assertIsSelected()
        compose.onNodeWithText("Lagoon").assertIsSelected()
        compose.onNodeWithText("Walnut and brass").assertIsSelected()
        assertEquals(Look(Felt.BURGUNDY, CardBack.STRIPES, FaceStyle.TRADITIONAL, DiceSet.RUBY, DominoSet.AMBER, BlockSet.MAPLE, marbles = MarbleMake.CATS_EYE, pool = PoolMake.LAGOON, pockets = PocketMake.WALNUT), ann.look)
        assertOn(Felt.BURGUNDY)
        shoot("look-burgundy-stripes")

        compose.back()
        tap("War")
        compose.dealHere()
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
        awaitText("Waiting for Ann to start")
        assertOn(Felt.BLUE)
        shoot("look-hosts-lobby")

        ann.deals()
        await("the table") { bea.link() != null && !compose.shows("Waiting for Ann to start") }
        assertOn(Felt.BLUE)
        shoot("look-hosts-table")

        ann.does { home() }
        awaitText("Ann closed the table.")
        tap("OK")
        assertOn(Felt.BURGUNDY)
    }

    @Test
    fun aLookTheHostChoosesInTheMiddleOfAGameReachesItsGuests() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        // Whose cards are not those there is a look for
        hostByTouch("Uno")
        bea.joins()
        ann.deals()
        await("the table") { bea.link() != null && compose.shows(hasContentDescription("Menu")) }
        val link = bea.link()

        compose.openAtTable("Look")
        shoot("table-look")
        choose("Burgundy")
        tap("Back")
        assertOn(Felt.BURGUNDY)
        shoot("table-look-changed")

        await("the look to reach Bea") { bea.visit().place?.look == Look(Felt.BURGUNDY).written }
        assertSame("the same game", link, bea.link())

        show(bea)
        assertOn(Felt.BURGUNDY)
        compose.onNodeWithContentDescription("Menu").performClick()
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("Look").assertDoesNotExist()
        shoot("guest-table-menu")
    }

    @Test
    fun settingsAreChangedInTheLobbyWhereALookReachesItsGuests() {
        val ann = phone("Ann")
        val bea = phone("Bea")
        show(ann)
        hostByTouch()
        bea.joins()

        tap("Settings")
        compose.onNodeWithTag("sound").performClick().assertIsOff()
        compose.closeOverAll()
        assertFalse("sounds", ann.cues.sound)

        tap("Look")
        choose("Burgundy")
        compose.closeOverAll()
        awaitText("Change game")
        assertOn(Felt.BURGUNDY)
        await("the look to reach Bea") { bea.visit().place?.look == Look(Felt.BURGUNDY).written }

        show(bea)
        compose.onNodeWithContentDescription("Look").assertDoesNotExist()
        tap("Settings")
        compose.onNodeWithTag("sound").assertIsOn()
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
        compose.closeOverAll()
        compose.back()

        ann.hosts(Shithead)
        assertEquals("Shithead", theTable().sign?.game)
        tap("Join a table")
        awaitText("Poophead")
        assertNoSwearing()
        tap("Ann's table")
        awaitText("Waiting for Ann to start")
        assertNoSwearing()
    }

    @Test
    fun aCensoredPhoneNamesAPoopheadAtTheEnd() {
        val seats = listOf(Seat(0), Seat(1))
        val players = listOf(Player(seats[0], "Ann"), Player(seats[1], "Bea"))
        val over = stillTable(seats[0], seats, wonBy(setOf(seats[0])), Notice("is the Shithead", seats[1]))

        compose.runOnUiThread {
            compose.activity.setContent {
                GameNightTheme(wording = Wording(censored = true)) { TableScreen(players, listOf(over), Role.OnePhone(onPlayAgain = {}, onPause = {}, onEnd = {})) }
            }
        }

        awaitText("Game over")
        assertTrue(compose.shows("Bea is the Poophead"))
        assertNoSwearing()
        shoot("over-censored")
    }

    private fun assertNoSwearing() = compose.onAllNodes(hasText("shithead", substring = true, ignoreCase = true)).assertCountEquals(0)
}
