package com.sqftware.gamenight.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.ui.theme.GameNightTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val names = mutableListOf<String>()
    private val picked = mutableListOf<Game<*, *, *>>()
    private var joins = 0

    private fun show(name: String = "Ann") {
        compose.setContent {
            GameNightTheme {
                HomeScreen(listOf(War), name, onRename = { names += it }, onPick = { picked += it }, onJoin = { joins++ })
            }
        }
    }

    @Test
    fun showsWhoThePlayerIsAndEveryGame() {
        show()

        compose.onNodeWithText("Playing as Ann").assertExists()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("2 to 4 players").assertExists()
    }

    @Test
    fun pickingAGameAndJoiningATableAreReported() {
        show()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Join a table nearby").performClick()

        assertEquals(listOf<Game<*, *, *>>(War), picked)
        assertEquals(1, joins)
    }

    @Test
    fun aNameIsReportedOnlyOnceItIsSaved() {
        show()

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextReplacement("Annabel")
        assertEquals(emptyList<String>(), names)

        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Annabel"), names)
        compose.onNodeWithText("Your name").assertDoesNotExist()
    }

    @Test
    fun aNameThatIsCancelledIsNotReported() {
        show()

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextReplacement("Annabel")
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(emptyList<String>(), names)
        compose.onNodeWithText("Your name").assertDoesNotExist()
    }

    @Test
    fun aNameIsNoLongerThanATableShows() {
        show()

        compose.onNodeWithText("Change").performClick()
        // The last of these is an emoji, which is two chars and one character
        compose.onNodeWithTag("name").performTextReplacement("x".repeat(23) + "😀" + "yz")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("x".repeat(23) + "😀"), names)
    }
}
