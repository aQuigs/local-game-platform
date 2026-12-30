package com.sqftware.gamenight.ui.table

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.doodlebluff.DoodleBluff
import com.sqftware.gamenight.platform.hosted
import com.sqftware.gamenight.settle
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Drawing
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Rules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PadTest {
    @get:Rule
    val compose = createComposeRule()

    private val links = Match.start(DoodleBluff, players = 3, Rules.DEFAULT, seed = 0).hosted()
    private val artist = links[0]

    private val drawn get() = runBlocking { artist.drawings.first() }[0] ?: Drawing()

    private fun sit() {
        links.forEach { it.play(DoodleBluff.start, seen = 0) }
        compose.show { TableScreen(HandTable(3).players, listOf(artist), Role.Guest("Ann", onLeave = {})) }
        compose.settle()
    }

    private fun line(from: Float, to: Float) {
        compose.onNodeWithTag(pileTag(DoodleBluff.pad(checkNotNull(artist.seat)))).performTouchInput {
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
    fun whatAFingerDrawsIsThere() {
        sit()

        line(0.25f, 0.75f)
        line(0.5f, 0.5f)

        assertEquals(listOf(listOf(0.25f, 0.75f), listOf(0.5f)), drawn.lines.map { line -> line.points.map { "%.2f".format(Drawing.across(it)).toFloat() } })
    }

    @Test
    fun aLineIsTakenBackAndASheetStartedOver() {
        sit()

        repeat(3) { line(0.25f, 0.75f) }
        press("Undo")
        assertEquals(2, drawn.lines.size)

        press("New sheet")
        assertEquals(0, drawn.lines.size)

        press("Undo")
        assertEquals(2, drawn.lines.size)
    }

    @Test
    fun aLineIsInTheColorPickedForIt() {
        sit()

        compose.onNodeWithContentDescription("Black").assertIsSelected()
        line(0.25f, 0.75f)
        press("Red")
        compose.onNodeWithContentDescription("Red").assertIsSelected()
        line(0.25f, 0.75f)

        assertEquals(listOf(Dye.BLACK, Dye.RED), drawn.lines.map { DoodleBluff.pens[it.pen] })
    }
}
