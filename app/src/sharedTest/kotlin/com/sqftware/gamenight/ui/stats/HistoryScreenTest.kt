package com.sqftware.gamenight.ui.stats

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.golf.Golf
import com.sqftware.gamenight.platform.PastGame
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.written
import com.sqftware.gamenight.takeOff
import com.sqftware.gamenight.tap
import kotlin.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun past(match: Int, game: String, players: List<String>, vararg scores: String?, rules: Map<String, String>? = null) =
        PastGame("$match", game, Clock.System.now(), players, outcomeOf(players.indices.map { setOf(Seat(it)) }), scores.toList(), own = Seat(0), rules)

    private val golf = past(1, "Golf", listOf("Ann", "Bea"), "Score 41", "Score 58")
    private val betterGolf = past(2, "Golf", listOf("Ann", "Cal"), "Score 9", "Score 77")
    private val war = past(3, "War", listOf("Ann", "Bea", "Cal"), null, null, null)

    private fun show(past: List<PastGame>, with: Set<String> = emptySet()) = compose.show { HistoryScreen(past, Catalog, with, onBack = {}) }

    /** What each game listed says of its winner, from the top. */
    private fun assertListed(vararg games: SemanticsMatcher) {
        val listed = compose.onAllNodes(hasText("1st")).fetchSemanticsNodes()

        assertEquals(games.size, listed.size)
        games.zip(listed) { game, node -> assertEquals(game.description, true, game.matches(node)) }
    }

    @Test
    fun beforeAnyGameHasEndedItSaysWhatWillBeThere() {
        show(emptyList())

        compose.onNodeWithText("Each game you finish on this phone shows up here.").assertExists()
        compose.onNodeWithContentDescription("Filters").assertDoesNotExist()
    }

    @Test
    fun aGameIsListedWithItsPlayersPlacesAndBareScores() {
        show(listOf(golf))

        compose.onNode(hasText("Golf") and hasText("Today") and hasText("1st") and hasText("Ann") and hasText("41") and hasText("2nd") and hasText("Bea") and hasText("58")).assertExists()
    }

    @Test
    fun partnersAreToldFromThoseWhoTied() {
        val four = listOf("Ann", "Bea", "Cal", "")
        show(listOf(
            PastGame("1", "Euchre", Clock.System.now(), four, outcomeOf(listOf(setOf(Seat(0), Seat(2)), setOf(Seat(1), Seat(3))), tied = emptySet()), listOf(null, null)),
            PastGame("2", "Uno", Clock.System.now(), four, outcomeOf(listOf(setOf(Seat(0)), setOf(Seat(1), Seat(2), Seat(3)))), listOf(null, null)),
        ))

        compose.onNode(hasText("Euchre") and hasText("Ann & Cal") and hasText("Bea & Player 4")).assertExists()
        compose.onNode(hasText("Uno") and hasText("Bea, Cal, Player 4")).assertExists()
    }

    @Test
    fun fromATableOnlyGamesWithEveryoneThereAreListedUntilOneIsTakenOff() {
        show(listOf(war, betterGolf, golf), with = setOf("Bea", "Cal"))
        assertListed(hasText("War"))

        compose.takeOff("Cal")
        assertListed(hasText("War"), hasText("Golf"))
    }

    @Test
    fun theBestScoreComesFirstOnlyOnceOneGameThatHasScoresIsPicked() {
        show(listOf(war, golf, betterGolf))
        assertListed(hasText("War"), hasText("41"), hasText("9"))

        compose.tap("Filters")
        compose.onNodeWithTag("history.best").assertIsNotEnabled()

        compose.onNodeWithTag("history.game").performClick()
        compose.onNodeWithTag("history.game:War").performClick()
        compose.onNodeWithTag("history.best").assertIsNotEnabled()

        compose.onNodeWithTag("history.game").performClick()
        compose.onNodeWithTag("history.game:Golf").performClick()
        compose.onNodeWithTag("history.best").assertIsEnabled().performClick()
        compose.tap("Show 2 games")

        assertListed(hasText("9"), hasText("41"))
    }

    @Test
    fun theBestScoresAreOfTheWayAGamePlayedLastWasPlayedUntilAnotherIsPicked() {
        fun played(match: Int, score: Int, vararg chosen: Pair<String, String>) =
            past(match, "Golf", listOf("Ann", "Bea"), "Score $score", "Score 99", rules = Golf.options.written(Rules.DEFAULT) + chosen)

        show(listOf(played(4, 41), played(5, 12, "golf.cards" to "4", "golf.jokers" to "true"), played(6, 38), war, golf))
        compose.tap("Filters")
        compose.onNodeWithText("House rules").assertDoesNotExist()

        compose.onNodeWithTag("history.game").performClick()
        compose.onNodeWithTag("history.game:Golf").performClick()
        compose.onNodeWithTag("golf.holes").assertDoesNotExist()
        compose.onNodeWithTag("history.best").performScrollTo().performClick()
        compose.tap("Show 2 games")
        assertListed(hasText("38"), hasText("41"))
        compose.onNodeWithText("Usual rules").assertExists()

        compose.tap("Filters")
        compose.onNodeWithTag("golf.jokers").performScrollTo().performClick()
        compose.onNodeWithTag("golf.jokers:true").performClick()
        compose.tap("Show 1 game")
        assertListed(hasText("12"))
        compose.onNodeWithText("Cards each: 4, Jokers take away 5").assertExists()

        compose.takeOff("Jokers take away 5")
        assertListed(hasText("38"), hasText("41"))
        compose.takeOff("Best score first")
        assertListed(hasText("41"), hasText("12"), hasText("38"), hasText("41"))
    }

    @Test
    fun fromATableTheBestScoresAreOfAWayThatEveryoneThereHasPlayedUntilTheyAreSwitchedOff() {
        val short = Golf.options.written(Rules.DEFAULT) + ("golf.holes" to "3")
        show(listOf(past(4, "Golf", listOf("Ann", "Cal"), "Score 7", rules = short), golf, golf.copy(match = "5", rules = short)), with = setOf("Bea"))

        compose.tap("Filters")
        compose.onNodeWithTag("history.game").performClick()
        compose.onNodeWithTag("history.game:Golf").performClick()
        compose.onNodeWithTag("history.best").performClick()
        compose.onNodeWithText("Show 1 game").assertExists()

        compose.onNodeWithTag("history.best").performClick()
        compose.onNodeWithText("Show 2 games").assertExists()
    }

    @Test
    fun aLongHistoryIsShownAPartAtATime() {
        show(List(30) { past(it, "Golf", listOf("Ann", "Bea"), "Score $it", "Score 99") })

        compose.onNodeWithText("Show more").performScrollTo().performClick()
        compose.onNodeWithText("Show more").assertDoesNotExist()
        assertEquals(30, compose.onAllNodes(hasText("1st")).fetchSemanticsNodes().size)
    }
}
