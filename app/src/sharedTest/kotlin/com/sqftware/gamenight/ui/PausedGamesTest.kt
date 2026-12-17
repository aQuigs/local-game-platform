package com.sqftware.gamenight.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.inDialog
import com.sqftware.gamenight.platform.Deal
import com.sqftware.gamenight.platform.KeptGame
import com.sqftware.gamenight.platform.Resumption
import com.sqftware.gamenight.platform.SavedGames
import com.sqftware.gamenight.platform.TestJournals
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PausedGamesTest {
    @get:Rule
    val compose = createComposeRule()

    private val saved = SavedGames(TestJournals(), Catalog)
    private val resumed = mutableListOf<Game<*>>()
    private var games by mutableStateOf(emptyList<KeptGame>())

    private fun pause(game: Game<*>, players: Int, vararg names: String) {
        saved.keep(Deal(game, players, Rules.DEFAULT, seed = 0), names.withIndex().associate { (seat, name) -> Seat(seat) to name })
        games = saved.unfinished()
    }

    private fun show(resumption: Resumption = Resumption()) = compose.show {
        PausedGames(games.associateWith { resumption }, onResume = { resumed += it.game }, onDelete = { deleted -> games -= deleted })
    }

    @Test
    fun aGameIsResumedInOneTap() {
        show()
        compose.onNodeWithText("Resume", substring = true).assertDoesNotExist()

        pause(War, 2, "Ann", "Bea", "Cy")
        compose.onNodeWithText("Ann and Bea on this phone").assertExists()
        compose.onNodeWithText("Resume War").performClick()

        assertEquals(listOf(War), resumed)
    }

    @Test
    fun oneOfSeveralIsFoundAmongThemAll() {
        pause(War, 3, "Ann")
        pause(Solitaire, 1)
        show()

        compose.onNodeWithText("Resume Solitaire").assertExists()
        compose.onNodeWithText("War").assertDoesNotExist()
        compose.onNodeWithContentDescription("All 2 paused games").performClick()
        compose.onNodeWithText("3 players on this phone").assertExists()
        compose.onNodeWithText("War").performClick()

        assertEquals(listOf(War), resumed)
    }

    @Test
    fun aGameIsDeletedOnceThePlayerIsSure() {
        pause(War, 2)
        pause(Solitaire, 1)
        show()
        compose.onNodeWithContentDescription("All 2 paused games").performClick()

        compose.onNodeWithContentDescription("Delete War").performClick()
        compose.onNodeWithText("War\n2 players on this phone · Today").assertExists()
        compose.onNodeWithText("Keep it").performClick()
        assertEquals(2, games.size)

        for (game in listOf("War", "Solitaire")) {
            compose.onNode(hasContentDescription("Delete $game") and hasAnyAncestor(isDialog())).performClick()
            compose.inDialog("Delete").performClick()
        }
        assertEquals(emptyList<KeptGame>(), games)
        compose.onNodeWithText("Paused games").assertDoesNotExist()
    }

    @Test
    fun anyoneAtTheTableWithNoSeatInAGameWatchesIt() {
        pause(War, 2)
        show(Resumption(watching = listOf("Dee", "Eve")))

        compose.onNodeWithText("2 players on this phone · Dee and Eve will watch").assertExists()
        compose.onNodeWithText("Resume War").performClick()

        assertEquals(listOf(War), resumed)
    }

    @Test
    fun aGameCannotGoOnWithAnyoneInItsWay() {
        pause(War, 2)
        show(Resumption(inTheWay = listOf("Cy", "Dee")))

        compose.onNodeWithText("Can't go on with Cy and Dee here").assertExists()
        compose.onNodeWithText("Resume War").assertIsNotEnabled()
    }
}
