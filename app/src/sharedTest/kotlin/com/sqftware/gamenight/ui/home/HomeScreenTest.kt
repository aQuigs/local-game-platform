package com.sqftware.gamenight.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val names = mutableListOf<String>()
    private val picked = mutableListOf<Game<*>>()
    private var joins = 0
    private var stats = 0
    private var looks = 0
    private var sounds = 0
    private val anns = OpenTable("gamenight:ann", Sign("Ann", "War"), far = true)
    private val bobs = OpenTable("found:bob", Sign("Bob", "Hearts"))
    private var considered by mutableStateOf<OpenTable?>(null)
    private var opened by mutableStateOf<OpenTable?>(null)
    private val putOff = mutableListOf<OpenTable>()
    private var rejoinable by mutableStateOf<OpenTable?>(null)
    private var offersUpdate by mutableStateOf(false)
    private var playing by mutableStateOf<Int?>(null)
    private val accepted = mutableListOf<OpenTable>()

    private fun show(name: String = "Ann", isNameChosen: Boolean = true, asksName: Boolean = false) = compose.show {
        HomeScreen(
            listOf(War, Solitaire),
            favorites = emptySet(),
            GameCategory.CARDS,
            playing,
            PlayerName(name, isNameChosen),
            asksName,
            offersUpdate,
            onRename = { names += it },
            onCategory = {},
            onPlaying = { playing = it },
            onPick = { picked += it },
            onFavorite = { _, _ -> },
            rejoinable = rejoinable,
            paused = emptyList(),
            onResume = {},
            onDelete = {},
            onJoin = { joins++ },
            invitedTo = { text -> anns.takeIf { it.id in text } },
            considered = considered,
            onAccept = { accepted += it },
            onConsidered = { considered = null },
            opened = opened,
            onPutOff = {
                putOff += it
                opened = null
            },
            onStats = { stats++ },
            onLook = { looks++ },
            onSound = { sounds++ },
            onUpdate = {},
            onPutOffUpdate = {},
        )
    }

    @Test
    fun anInviteIsTakenUpFromTheMessageItCameIn() {
        show()

        compose.onNodeWithText("Join with an invite").performClick()
        compose.onNodeWithTag(INVITE_TAG).performTextInput("Come play!")
        compose.onNodeWithText("Join").performClick()
        compose.onNodeWithText("There is no invite in that.", substring = true).assertExists()
        assertEquals(emptyList<OpenTable>(), accepted)

        compose.onNodeWithTag(INVITE_TAG).performTextReplacement("Come play! gamenight:ann")
        compose.onNodeWithText("Join").performClick()

        assertEquals(listOf(anns), accepted)
    }

    @Test
    fun aPlayerIsOfferedTheSeatTheyMayHaveAtATable() {
        show()
        compose.onNodeWithText("Rejoin", substring = true).assertDoesNotExist()

        rejoinable = anns
        compose.onNodeWithText("Rejoin Ann's table").performClick()

        assertEquals(listOf(anns), accepted)
    }

    @Test
    fun aPlayerIsAskedAboutATableLinkedToFromElsewhere() {
        show()

        considered = anns
        compose.onNodeWithText("Join Ann's table?").assertExists()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(emptyList<OpenTable>(), accepted)

        considered = anns
        compose.onNodeWithText("Join").performClick()
        assertEquals(listOf(anns), accepted)
        assertEquals(null, considered)
    }

    @Test
    fun aPlayerIsOfferedATableOpenedNearbyUntilTheyPutItOff() {
        show()

        opened = bobs
        compose.onNodeWithText("Join Bob's table?").assertExists()
        compose.onNodeWithText("Hearts").assertExists()
        compose.onNodeWithText("Not now").performClick()
        assertEquals(listOf(bobs), putOff)
        compose.onNodeWithText("Join Bob's table?").assertDoesNotExist()

        opened = bobs
        compose.onNodeWithText("Join").performClick()
        assertEquals(listOf(bobs), accepted)
    }

    @Test
    fun showsWhoThePlayerIsAndEveryGame() {
        show()

        compose.onNodeWithText("Playing as Ann").assertExists()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("2 to 4 players").assertExists()
    }

    @Test
    fun onlyTheGamesForAsManyAsArePlayingAreShown() {
        show()

        compose.onNodeWithText("1").performClick()
        compose.onNodeWithText("War").assertDoesNotExist()
        compose.onNodeWithText("Solitaire").assertExists()
        compose.onNodeWithText("2").performClick()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("6+").performClick()
        compose.onNodeWithText("War").assertDoesNotExist()
        compose.onNodeWithText("Solitaire").assertExists()

        // Chosen again, it is let go of
        compose.onNodeWithText("6+").performClick()
        compose.onNodeWithText("War").assertExists()
    }

    @Test
    fun pickingAGameJoiningATableAndOpeningEachOtherPageAreReported() {
        show()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Join a table nearby").performClick()
        compose.onNodeWithText("Your stats").performClick()
        compose.onNodeWithText("Look").performClick()
        compose.onNodeWithText("Settings").performClick()

        assertEquals(listOf<Game<*>>(War), picked)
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

    @Test
    fun anUpdateIsOfferedOnlyOnceThePlayerIsDoneTyping() {
        show()

        for (typing in listOf("Change", "Join with an invite")) {
            compose.onNodeWithText(typing).performClick()
            offersUpdate = true
            compose.onNodeWithText("Update available").assertDoesNotExist()

            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Update available").assertExists()
            offersUpdate = false
        }
    }

    @Test
    fun anUpdateIsNotOfferedToAPlayerBeingAskedForAName() {
        offersUpdate = true
        show(isNameChosen = false, asksName = true)

        compose.onNodeWithText("Update available").assertDoesNotExist()
    }
}
