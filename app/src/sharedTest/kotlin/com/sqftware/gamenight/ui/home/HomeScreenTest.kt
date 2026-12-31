package com.sqftware.gamenight.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.pressBack
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.filterBy
import com.sqftware.gamenight.games.kings.Kings
import com.sqftware.gamenight.games.solitaire.Solitaire
import com.sqftware.gamenight.games.war.War
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.platform.GameFilter
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.show
import com.sqftware.gamenight.tap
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
    private var hosted = 0
    private var stats = 0
    private var looks = 0
    private var sounds = 0
    private val anns = OpenTable("gamenight:ann", Sign("Ann"), far = true)
    private val bobs = OpenTable("found:bob", Sign("Bob", "Hearts"))
    private var considered by mutableStateOf<OpenTable?>(null)
    private var opened by mutableStateOf<OpenTable?>(null)
    private val putOff = mutableListOf<OpenTable>()
    private val closed = mutableListOf<OpenTable>()
    private var rejoinable by mutableStateOf<OpenTable?>(null)
    private var isLive by mutableStateOf(true)
    private val told = mutableListOf<String>()
    private var offersUpdate by mutableStateOf<Boolean?>(false)
    private var filter by mutableStateOf(GameFilter(sharing = false))
    private val accepted = mutableListOf<OpenTable>()
    private var width by mutableStateOf(360.dp)

    private fun show(asksName: Boolean = false) = compose.show {
        Box(Modifier.requiredWidth(width)) {
            HomeScreen(
                listOf(War, Solitaire, Kings),
                favorites = emptySet(),
                GameCategory.CARDS,
                filter,
                asksName,
                offersUpdate,
                onRename = { names += it },
                onCategory = {},
                onFilter = { filter = it },
                onPick = { picked += it },
                onFavorite = { _, _ -> },
                leftOut = emptySet(),
                onLeaveOut = { _, _ -> },
                rejoinable = rejoinable,
                isLive = isLive,
                paused = emptyList(),
                onResume = {},
                onDelete = {},
                onJoin = { joins++ },
                onHost = { hosted++ },
                considered = considered,
                onAccept = { accepted += it },
                onConsidered = { considered = null },
                opened = opened,
                onPutOff = {
                    putOff += it
                    opened = null
                },
                onCloseOffer = {
                    closed += it
                    opened = null
                },
                onStats = { stats++ },
                onLook = { looks++ },
                onSound = { sounds++ },
                onUpdate = {},
                onPutOffUpdate = { offersUpdate = false },
                onTell = { told += it },
            )
        }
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
    fun surpriseMeStaysOpenAsThePhoneIsTurned() {
        show()
        compose.tap("Surprise me")

        width = 600.dp

        compose.onNodeWithText("Draw again").assertExists()
    }

    @Test
    fun aSeatIsGrayWhileItsTableIsNotLiveAndATouchSaysSo() {
        rejoinable = anns
        isLive = false
        show()

        compose.onNodeWithText("Rejoin Ann's table").assertIsNotEnabled().performClick()
        assertEquals(listOf("Ann's table isn't live right now"), told)
        assertEquals(emptyList<OpenTable>(), accepted)

        isLive = true
        compose.onNodeWithText("Rejoin Ann's table").assertIsEnabled().performClick()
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
    fun aTableOpenedNearbyIsNotPutOffByBack() {
        show()
        opened = bobs
        compose.waitForIdle()
        // The dialog gets the focus a moment after it shows, and back would go to the screen under it until then
        onView(isRoot()).inRoot(isDialog()).perform(pressBack())

        assertEquals(listOf(bobs), closed)
        assertEquals(emptyList<OpenTable>(), putOff)
    }

    @Test
    fun showsEveryGame() {
        show()

        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("2 to 8* players").assertExists()
    }

    @Test
    fun onlyTheGamesForAsManyAsArePlayingAreShown() {
        show()
        compose.onNodeWithText("Search 3 games").assertExists()

        compose.filterBy("1")
        compose.onNodeWithText("Search 1 game").assertExists()
        compose.onNodeWithText("War").assertDoesNotExist()
        compose.onNodeWithText("Solitaire").assertExists()
        compose.filterBy("2")
        compose.onNodeWithText("War").assertExists()
        compose.filterBy("6+")
        compose.onNodeWithText(Kings.name).assertDoesNotExist()
        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Solitaire").assertExists()

        // Chosen again, it is let go of
        compose.filterBy("6+")
        compose.onNodeWithText(Kings.name).assertExists()
    }

    @Test
    fun onlyTheGamesThatCanBePassedAroundOnOnePhoneAreShown() {
        show()

        compose.filterBy("Pass and play")

        compose.onNodeWithText("War").assertExists()
        compose.onNodeWithText("Solitaire").assertDoesNotExist()
    }

    @Test
    fun pickingAGameJoiningATableAndOpeningEachOtherPageAreReported() {
        show()

        compose.onNodeWithText("War").performClick()
        compose.onNodeWithText("Join a table").performClick()
        compose.onNodeWithText("Host a table").performClick()
        compose.tap("Your stats")
        compose.tap("Look")
        compose.tap("Settings")

        assertEquals(listOf<Game<*>>(War), picked)
        assertEquals(1, joins)
        assertEquals(1, hosted)
        assertEquals(1, stats)
        assertEquals(1, looks)
        assertEquals(1, sounds)
    }

    @Test
    fun aPlayerAskedForANameGivesOneOrNone() {
        show(asksName = true)

        compose.nameField().performTextInput("Bea")
        assertEquals(emptyList<String>(), names)

        compose.onNodeWithTag("name").performImeAction()
        compose.onNodeWithText("Skip").performClick()

        assertEquals(listOf("Bea", ""), names)
    }

    @Test
    fun anUpdateIsOfferedBeforeATable() {
        offersUpdate = true
        considered = anns
        show()

        compose.onNodeWithText("Join Ann's table?").assertDoesNotExist()
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithText("Join Ann's table?").assertExists()
    }

    @Test
    fun noTableIsOfferedUntilItIsKnownWhetherThereIsAnUpdate() {
        offersUpdate = null
        opened = bobs
        show()

        compose.onNodeWithText("Join Bob's table?").assertDoesNotExist()
        offersUpdate = false
        compose.onNodeWithText("Join Bob's table?").assertExists()
    }

    @Test
    fun anUpdateIsNotOfferedToAPlayerBeingAskedForAName() {
        offersUpdate = true
        show(asksName = true)

        compose.onNodeWithText("Update available").assertDoesNotExist()
    }
}
