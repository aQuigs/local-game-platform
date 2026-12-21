package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.games.pictionary.Pictionary
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.shows
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.WordCard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PadTest {
    @get:Rule
    val compose = createComposeRule()

    // The first draws for the third, with the others on the other team
    private val links = Match.start(Pictionary, players = 4, Rules.DEFAULT, seed = 0).hosted()
    private val artist = links[0]
    private var seen = Drawing()

    /** At the seat of one of them once they draw, or before, with what another sees drawn kept in [seen]. */
    private fun sit(seat: Int, isDrawing: Boolean = true) {
        artist.play(Pictionary.takeCard, seen = 0)
        if (isDrawing) artist.play(Pictionary.start, seen = 1)

        compose.show {
            val drawings by links[1].drawings.collectAsState(emptyMap())
            seen = drawings[0] ?: Drawing()

            TableScreen(HandTable(4).players, listOf(links[seat]), Role.Guest("Ann", onLeave = {}))
        }
        compose.settle()
    }

    private fun line(from: Float, to: Float) {
        compose.onNodeWithTag(pileTag(Pictionary.pad(checkNotNull(artist.seat)))).performTouchInput {
            down(percentOffset(from, 0.5f))
            moveTo(percentOffset(to, 0.5f))
            up()
        }
        compose.settle()
    }

    private fun press(button: String) {
        compose.onNodeWithContentDescription(button).performClick()
        compose.settle()
    }

    @Test
    fun everyoneSeesWhatAFingerDraws() {
        sit(0)

        line(0.25f, 0.75f)
        line(0.5f, 0.5f)

        assertEquals(listOf(listOf(0.25f, 0.75f), listOf(0.5f)), seen.lines.map { line -> line.points.map { "%.2f".format(Drawing.across(it)).toFloat() } })
    }

    @Test
    fun aLineIsTakenBackAndASheetStartedOver() {
        sit(0)

        repeat(3) { line(0.25f, 0.75f) }
        press("Undo")
        assertEquals(2, seen.lines.size)

        press("New sheet")
        assertEquals(0, seen.lines.size)

        press("Undo")
        assertEquals(2, seen.lines.size)
    }

    @Test
    fun aLineIsInTheColorPickedForIt() {
        val doodlers = Match.start(DoodleBluff, players = 3, Rules.DEFAULT, seed = 0).hosted()
        doodlers.forEach { it.play(DoodleBluff.start, runBlocking { it.snapshots.first() }.version) }
        compose.show { TableScreen(HandTable(3).players, listOf(doodlers[0]), Role.Guest("Ann", onLeave = {})) }
        compose.settle()

        compose.onNodeWithContentDescription("Black").assertIsSelected()
        line(0.25f, 0.75f)
        press("Red")
        compose.onNodeWithContentDescription("Red").assertIsSelected()
        line(0.25f, 0.75f)

        val drawn = runBlocking { doodlers[0].drawings.first() }.getValue(0)
        assertEquals(listOf(Dye.BLACK, Dye.RED), drawn.lines.map { DoodleBluff.pens[it.pen] })
    }

    @Test
    fun nobodyElseDrawsOnIt() {
        sit(2)

        line(0.25f, 0.75f)

        assertEquals(Drawing(), seen)
        compose.onNodeWithContentDescription("Undo").assertDoesNotExist()
    }

    @Test
    fun theWordIsSeenOnlyByAPeek() {
        val card = runBlocking { artist.apply { play(Pictionary.takeCard, seen = 0) }.snapshots.first() }.view.piles.single().secret.single() as WordCard
        val word = card.lines[card.at].word
        sit(0)
        assertFalse(compose.shows(word))

        compose.onNodeWithContentDescription("Show hand").performClick()
        compose.waitForIdle()
        assertTrue(compose.shows(word))
    }

    @Test
    fun aTouchTurnsUpTheCardOnThePad() {
        sit(0, isDrawing = false)

        compose.onNodeWithText("Peek at your word", useUnmergedTree = true).performClick()
        compose.settle()

        compose.onNodeWithContentDescription("Hide hand").assertExists()
    }
}
