package com.sqftware.gamenight.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.R
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.chess.Chess
import com.sqftware.gamenight.games.hearts.Hearts
import com.sqftware.gamenight.games.open.OpenPlay
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.layout
import com.sqftware.gamenight.platform.Example
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.example
import com.sqftware.gamenight.platform.guide
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.playedBy
import com.sqftware.gamenight.ui.table.LocalHeard
import com.sqftware.gamenight.ui.table.ReplayBar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HowToPlayTest {
    @get:Rule
    val compose = createComposeRule()

    private val picture = "The table in the middle of a game"
    private val watch = "Watch an example"
    private val usualRules = "Played with the usual house rules"

    @Test
    fun howToPlayOpensWithAPictureOfTheDealtTableThatNothingTouches() {
        val heard = mutableListOf<Heard>()
        var closed = false
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }, LocalExample provides { Hearts.example(Rules.DEFAULT) }) { HowToPlay("Hearts", Hearts.guide(Rules.DEFAULT)) { closed = true } }
        }

        compose.onNodeWithText("Hearts").assertIsDisplayed()
        compose.waitUntil { compose.onAllNodesWithContentDescription(picture).fetchSemanticsNodes().isNotEmpty() }
        // Where the hand is, which a tap at the table would shake
        compose.onNodeWithContentDescription(picture).assertIsDisplayed().assertHasNoClickAction().performTouchInput { click(bottomCenter.copy(y = bottom - height / 10)) }

        compose.onNodeWithContentDescription(picture).assertIsDisplayed()
        assertEquals(emptyList<Heard>() to false, heard to closed)
    }

    @Test
    fun aRuleIsShownUnderItsTitleAndReadOutAsItIsDescribed() {
        val example = CompletableDeferred<Example?>()
        val castling = Chess.howToPlay(Rules.DEFAULT).single { it.title == "Castling" }
        compose.show { CompositionLocalProvider(LocalExample provides { example.await() }) { HowToPlay("Chess", Chess.guide(Rules.DEFAULT)) {} } }

        // In words alone until the picture comes
        compose.onNodeWithText(castling.told).assertExists()

        example.complete(Chess.example(Rules.DEFAULT))
        compose.waitUntil { compose.onAllNodesWithText(castling.title).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(castling.title).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(castling.says).assertExists()
        compose.onNodeWithContentDescription(checkNotNull(castling.shows).described).assertExists()
    }

    /** Though a slow line has yet to bring the example of the game that its host changed to. */
    @Test
    fun theRulesReadAreNeverThoseOfTheGameBefore() {
        var game by mutableStateOf<Game<*>>(Chess)
        compose.show {
            val now = game
            CompositionLocalProvider(LocalExample provides remember(now) { suspend { if (now == Chess) now.example(Rules.DEFAULT) else awaitCancellation() } }) { HowToPlay(now.name, now.guide(Rules.DEFAULT)) {} }
        }
        compose.waitUntil { compose.onAllNodesWithText("Castling").fetchSemanticsNodes().isNotEmpty() }

        game = War

        compose.onNodeWithText(War.guide(Rules.DEFAULT).howToPlay.last()).assertExists()
        compose.onNodeWithText("Castling").assertDoesNotExist()
    }

    /** At the narrowest, where its board is smallest and its captions have the least room. */
    @Test
    fun everyRuleOfEveryGameCanBeShownOnASmallPhone() {
        var lessons by mutableStateOf(emptyList<Lesson>())
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(1.3f)) {
                Page("How to play") { lessons.forEach { LessonOf(it) } }
            }
        }

        for (game in Catalog) {
            for (pictured in game.everyRules().map { rules -> game.howToPlay(rules).filter { it.shows != null } }.distinct()) {
                lessons = pictured
                for (lesson in pictured) compose.onNodeWithContentDescription(checkNotNull(lesson.shows).described).assertExists()
            }
        }
    }

    /** By default, with each other choice of a house rule, and with each of any that such a choice offers. */
    private fun Game<*>.everyRules(): List<Rules> {
        val changed = options.flatMap { it.others(Rules.DEFAULT) }

        return (listOf(Rules.DEFAULT) + changed + changed.flatMap { rules -> (offered(rules) - offered(Rules.DEFAULT)).flatMap { it.others(rules) } }).map { it.playedBy(this, players = null) }
    }

    private fun <T : Any> RuleOption<T>.others(than: Rules): List<Rules> = choices.filter { it != default }.map { than.with(this, it) }

    @Test
    fun aRecordedGameIsWatchedAStepAtATimeOnATableThatNothingTouches() {
        val heard = mutableListOf<Heard>()
        val example = checkNotNull(Hearts.example(Rules.DEFAULT))
        val (first, second) = example.steps.map { it.said.orEmpty() }
        compose.show {
            CompositionLocalProvider(LocalHeard provides { heard += it }, LocalExample provides { example }) { HowToPlay("Hearts", Hearts.guide(Rules.DEFAULT)) {} }
        }
        compose.waitUntil { compose.onAllNodesWithText(watch).fetchSemanticsNodes().isNotEmpty() }

        // Held still, as it would otherwise play to the end while the test waits
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(watch).performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        compose.onNodeWithText(checkNotNull(example.said)).assertIsDisplayed()
        compose.onNodeWithText(usualRules).assertDoesNotExist()

        compose.onNodeWithContentDescription("Step").performClick()
        compose.mainClock.advanceTimeBy(100)
        // Where the hand is, which a tap at the table would shake
        compose.onNodeWithText(first).assertIsDisplayed().performTouchInput { click(topCenter.copy(y = -height.toFloat())) }
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()

        compose.onNodeWithContentDescription("Step").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText(second).assertIsDisplayed()

        compose.mainClock.autoAdvance = true
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText(watch).assertIsDisplayed()
        assertEquals(emptyList<Heard>(), heard)
    }

    @Test
    fun aRecordedGameAtATableWithOtherHouseRulesIsSaidToBePlayedByTheUsualOnes() {
        val example = checkNotNull(Hearts.example(Rules.DEFAULT))
        val others = Rules.DEFAULT.with(Hearts.jackOption, true)
        compose.show { CompositionLocalProvider(LocalExample provides { example }) { HowToPlay("Hearts", Hearts.guide(others)) {} } }
        compose.waitUntil { compose.onAllNodesWithText(watch).fetchSemanticsNodes().isNotEmpty() }

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(watch).performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText(usualRules).assertIsDisplayed()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun aReplayEndsOnceTheHostChangesToAGameWithNothingToWatch() {
        var example by mutableStateOf(Hearts.example(Rules.DEFAULT))
        compose.show {
            val now = example
            CompositionLocalProvider(LocalExample provides { now }) { HowToPlay("Hearts", Hearts.guide(Rules.DEFAULT)) {} }
        }
        compose.waitUntil { compose.onAllNodesWithText(watch).fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(watch).performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()

        example = OpenPlay.example(Rules.DEFAULT)
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        compose.onNodeWithContentDescription(picture).assertIsDisplayed()
        compose.onNodeWithText(watch).assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun aGameWithoutARecordingHasNothingToWatch() {
        compose.show { CompositionLocalProvider(LocalExample provides { OpenPlay.example(Rules.DEFAULT) }) { HowToPlay("Open Table", OpenPlay.guide(Rules.DEFAULT)) {} } }

        compose.waitUntil { compose.onAllNodesWithContentDescription(picture).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(watch).assertDoesNotExist()
    }

    /** Each in room kept for the longest of its recording, so that the table over the bar stays where it is from one to the next. */
    @Test
    fun everyLineOfEveryRecordingFitsUnderTheTableOnASmallPhoneInLargeText() {
        val recorded = Catalog.filter { it.inPlay is Recording }.mapNotNull { it.example(Rules.DEFAULT) }.map { listOf(it.said.orEmpty()) + it.steps.map { step -> step.said.orEmpty() } }
        var all by mutableStateOf(recorded.first())
        var shown by mutableIntStateOf(0)
        compose.show {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp)) then DeviceConfigurationOverride.FontScale(1.3f)) {
                ReplayBar(all[shown], all, { 0f }, byUsualRules = true) {
                    repeat(3) { IconButton({}) { Icon(painterResource(R.drawable.ic_step), null) } }
                }
            }
        }

        for (lines in recorded) {
            all = lines
            val heights = lines.indices.map { at ->
                shown = at
                val node = compose.onNodeWithText(lines[at]).fetchSemanticsNode()

                // A line wraps, so what could be cut off is at its foot
                assertFalse(lines[at], node.layout.didOverflowHeight)
                assertTrue(lines[at], node.layout.multiParagraph.height <= node.size.height)
                node.size.height
            }
            assertEquals(lines.first(), 1, heights.toSet().size)
        }
    }
}
