package com.sqftware.gamenight.ui.sound

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.nameField
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.shoot
import com.sqftware.gamenight.show
import com.sqftware.gamenight.tap
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SoundScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val settings = CueSettings(sound = true, vibration = false, reminder = 45.seconds)
    private val names = mutableListOf<String>()

    private fun named(name: String = "Ann", isChosen: Boolean = true) = showing(PlayerName(name, isChosen))

    private fun showing(you: PlayerName?) = compose.show {
        SoundScreen(settings, premoves = false, onChange = {}, onPremoves = {}, onBack = {}, you, onRename = { names += it })
    }

    @Test
    fun fromHomeItStartsWithThePlayersName() {
        named()
        compose.shoot("settings-name")

        compose.onNodeWithText("Ann").assertExists()
    }

    @Test
    fun withNoPlayerGivenItHasNoName() {
        showing(you = null)

        compose.onNodeWithText("Your name").assertDoesNotExist()
    }

    @Test
    fun aNameIsChangedFromTheOneInUse() {
        named()

        compose.onNodeWithText("Change").performClick()
        compose.nameField().performTextInput("abel")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Annabel"), names)
    }

    @Test
    fun thePhonesOwnNameIsNotOfferedToBeChanged() {
        named("Pixel 8", isChosen = false)

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextInput("Ann")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Ann"), names)
    }

    @Test
    fun aNameIsReportedOnlyOnceItIsSaved() {
        named()

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextReplacement("Annabel")
        assertEquals(emptyList<String>(), names)

        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("Annabel"), names)
        compose.onNodeWithTag("name").assertDoesNotExist()
    }

    @Test
    fun aNameThatIsCancelledIsNotReported() {
        named()

        compose.onNodeWithText("Change").performClick()
        compose.onNodeWithTag("name").performTextReplacement("Annabel")
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(emptyList<String>(), names)
        compose.onNodeWithTag("name").assertDoesNotExist()
    }

    @Test
    fun aNameIsNoLongerThanATableShows() {
        named()

        compose.onNodeWithText("Change").performClick()
        // The last of these is an emoji, which is two chars and one character
        compose.onNodeWithTag("name").performTextReplacement("x".repeat(23) + "😀" + "yz")
        compose.onNodeWithText("Save").performClick()

        assertEquals(listOf("x".repeat(23) + "😀"), names)
    }

    @Test
    fun thePageShowsWhatIsChosenAndEachChoiceChangesOnlyItself() {
        val changes = mutableListOf<CueSettings>()
        compose.show { SoundScreen(settings, premoves = false, onChange = { changes += it }, onPremoves = {}, onBack = {}, you = null, onRename = {}) }
        compose.shoot("sound")

        compose.onNodeWithTag("sound").assertIsOn().performClick()
        compose.onNodeWithTag("soundVolume").assert(hasStateDescription("100%")).performSemanticsAction(SemanticsActions.SetProgress) { it(0.1f) }
        compose.onNodeWithTag("turnSound").assertIsOn().performClick()
        compose.onNodeWithTag("music:CALM").assertIsSelected()
        compose.tap("Intense")
        compose.onNodeWithTag("music:null").performClick()
        compose.onNodeWithTag("musicVolume").assert(hasStateDescription("50%")).performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        compose.onNodeWithTag("vibration").assertIsOff().performClick()
        compose.onNodeWithText("45 sec").assertIsSelected()
        compose.tap("20 sec")
        compose.onNodeWithTag("reminder:null").performScrollTo().performClick()
        compose.tap("Glowing rim")

        assertEquals(
            listOf(
                settings.copy(sound = false),
                settings.copy(soundVolume = 0.1f),
                settings.copy(turnSound = false),
                settings.copy(music = Mood.INTENSE),
                settings.copy(music = null),
                settings.copy(musicVolume = 1f),
                settings.copy(vibration = true),
                settings.copy(reminder = 20.seconds),
                settings.copy(reminder = null),
                settings.copy(turnSign = TurnSign.RIM),
            ),
            changes,
        )
    }

    @Test
    fun whatIsOffHasNoVolumeToChooseNorHaveSoundsATurnSound() {
        compose.show { SoundScreen(settings.copy(sound = false, music = null), premoves = false, onChange = {}, onPremoves = {}, onBack = {}, you = null, onRename = {}) }
        compose.shoot("sound-off")

        listOf("turnSound", "soundVolume", "musicVolume").forEach { compose.onNodeWithTag(it).assertIsNotEnabled() }
    }

    @Test
    fun premovesAreTurnedOnAndOffHere() {
        var premoves by mutableStateOf(false)
        compose.show { SoundScreen(settings, premoves, onChange = {}, onPremoves = { premoves = it }, onBack = {}, you = null, onRename = {}) }

        compose.onNodeWithTag("premoves").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("premoves").assertIsOn()
        compose.shoot("sound-premoves")

        compose.onNodeWithTag("premoves").performClick()
        assertEquals(false, premoves)
    }
}
