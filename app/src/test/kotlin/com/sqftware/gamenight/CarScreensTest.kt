package com.sqftware.gamenight

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.tictactoe3d.TicTacToe3D
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.ui.table.pileTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** On what cars' screens come to once all is drawn larger: most are 800x480dp, about as low as a small phone on its side, and some about as high as wide. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w640dp-h384dp-land-200dpi")
class CarScreensTest : PhonesNearby() {
    @Test
    fun homeShowsGamesBeforeItIsScrolled() {
        show(phone("Ann"))

        compose.onNodeWithText("BS", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theWayToWatchAnExampleIsOnOneLine() {
        show(phone("Ann"))
        compose.tap("War")
        compose.tap("How to play")

        assertEquals(1, compose.onNodeWithText("Watch an example", useUnmergedTree = true).fetchSemanticsNode().layout.lineCount)
    }

    @Test
    @Config(qualifiers = "w612dp-h640dp-port-172dpi")
    fun aBoardFillsAScreenAboutAsHighAsWideBesideItsSeats() {
        show(phone("Ann"))
        compose.tap("Board")
        compose.tap("3D Tic-Tac-Toe")
        compose.tap("4D")
        compose.tap("Pass this phone")
        compose.tap("Start")

        val spaces = TicTacToe3D.run { view(start(2, Rules.DEFAULT.with(fourthOption, true), 0), Seat(0)) }.piles.filter { it.place is PilePlace.Cell }
        val board = spaces.map { compose.onNodeWithTag(pileTag(it.id)).getUnclippedBoundsInRoot() }

        assertTrue("half as wide as the screen", board.maxOf { it.right } - board.minOf { it.left } > 306.dp)
        assertFalse("a name has room", compose.onNodeWithText("Player 1", useUnmergedTree = true).fetchSemanticsNode().layout.isLineEllipsized(0))
    }

    /** At this density a gap between games is a part of a pixel more than a whole number of them. */
    @Test
    @Config(qualifiers = "w579dp-h600dp-port-288dpi")
    fun everyColumnOfGamesIsFilled() {
        show(phone("Ann"))
        val first = Catalog.filter { it.category == GameCategory.CARDS && !it.isNiche }.sortedBy { it.name.lowercase() }.take(5)

        assertEquals(1, first.map { compose.onNodeWithText(it.name, useUnmergedTree = true).getUnclippedBoundsInRoot().top }.distinct().size)
    }
}
