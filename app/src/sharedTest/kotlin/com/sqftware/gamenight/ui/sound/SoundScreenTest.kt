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
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.platform.CueSettings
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

    @Test
    fun thePageShowsWhatIsChosenAndEachChoiceChangesOnlyItself() {
        val changes = mutableListOf<CueSettings>()
        compose.show { SoundScreen(settings, premoves = false, onChange = { changes += it }, onPremoves = {}, onBack = {}) }
        compose.shoot("sound")

        compose.onNodeWithTag("sound").assertIsOn().performClick()
        compose.onNodeWithTag("soundVolume").assert(hasStateDescription("100%")).performSemanticsAction(SemanticsActions.SetProgress) { it(0.1f) }
        compose.onNodeWithTag("turnSound").assertIsOn().performClick()
        compose.onNodeWithTag("music").assertIsOn().performClick()
        compose.onNodeWithTag("musicVolume").assert(hasStateDescription("50%")).performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        compose.onNodeWithTag("vibration").assertIsOff().performClick()
        compose.onNodeWithText("45 sec").assertIsSelected()
        compose.tap("20 sec")
        compose.tap("Off")

        assertEquals(
            listOf(
                settings.copy(sound = false),
                settings.copy(soundVolume = 0.1f),
                settings.copy(turnSound = false),
                settings.copy(music = false),
                settings.copy(musicVolume = 1f),
                settings.copy(vibration = true),
                settings.copy(reminder = 20.seconds),
                settings.copy(reminder = null),
            ),
            changes,
        )
    }

    @Test
    fun whatIsOffHasNoVolumeToChooseNorHaveSoundsATurnSound() {
        compose.show { SoundScreen(settings.copy(sound = false, music = false), premoves = false, onChange = {}, onPremoves = {}, onBack = {}) }
        compose.shoot("sound-off")

        listOf("turnSound", "soundVolume", "musicVolume").forEach { compose.onNodeWithTag(it).assertIsNotEnabled() }
    }

    @Test
    fun premovesAreTurnedOnAndOffHere() {
        var premoves by mutableStateOf(false)
        compose.show { SoundScreen(settings, premoves, onChange = {}, onPremoves = { premoves = it }, onBack = {}) }

        compose.onNodeWithTag("premoves").performScrollTo().assertIsOff().performClick()
        compose.onNodeWithTag("premoves").assertIsOn()
        compose.shoot("sound-premoves")

        compose.onNodeWithTag("premoves").performClick()
        assertEquals(false, premoves)
    }
}
