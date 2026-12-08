package com.sqftware.gamenight.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.platform.Game
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.show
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
    private var stats = 0
    private var looks = 0
    private var sounds = 0

    private fun show(name: String = "Ann", isNameChosen: Boolean = true, asksName: Boolean = false) = compose.show {
        HomeScreen(
            listOf(War),
            PlayerName(name, isNameChosen),
            asksName,
            onRename = { names += it },
            onPick = { picked += it },
            onJoin = { joins++ },
            onStats = { stats++ },
            onLook = { looks++ },
            onSound = { sounds++ },
        )
    }

    @Test
    fun showsWhoThePlayerIsAndEveryGame() {
        show()

        compose.onNodeWithText("Playing as Ann").assertExists()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("2 to 4 players").assertExists()
    }

    @Test
    fun pickingAGameJoiningATableAndOpeningEachOtherPageAreReported() {
        show()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Join a table nearby").performClick()
        compose.onNodeWithText("Your stats").performClick()
        compose.onNodeWithText("Look").performClick()
        compose.onNodeWithText("Sound").performClick()

        assertEquals(listOf<Game<*, *, *>>(War), picked)
        assertEquals(1, joins)
        assertEquals(1, stats)
        assertEquals(1, looks)
        assertEquals(1, sounds)
    }

    @Test
    fun aPlayerAskedForANameGivesOneOrNone() {
        show(isNameChosen = false, asksName = true)

        compose.nameField().performTextInput("Bea")
        assertEquals(emptyList<String>(), names)

        compose.onNodeWithTag("name").performImeAction()
        compose.onNodeWithText("Skip").performClick()

        assertEquals(listOf("Bea", ""), names)
    }

    @Test
    fun aNameIsChangedFromTheOneInUse() {
        show()

        compose.onNodeWithText("Change").performClick()
        compose.nameField().performTextInput("abel")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Annabel"), names)
    }

    @Test
    fun thePhonesOwnNameIsNotOfferedToBeChanged() {
        show(name = "Pixel 8", isNameChosen = false)

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextInput("Ann")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Ann"), names)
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
