package com.sqftware.gamenight.platform

import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Test

class CueSettingsTest {
    @Test
    fun cuesAreHeardAndFeltAndAPlayerIsRemindedUntilTheySayOtherwise() =
        assertEquals(CueSettings(sound = true, turnSound = true, vibration = true, reminder = 45.seconds, music = Mood.CALM, soundVolume = 1f, musicVolume = 0.5f, TurnSign.BAR), SavedCueSettings(TestStore()).current)

    @Test
    fun whatAPlayerChoseIsStillThereTheNextTimeTheAppRuns() {
        for ((reminder, music) in CueSettings.reminders.flatMap { reminder -> (Mood.entries + null).map { reminder to it } }) {
            val store = TestStore()
            val chosen = CueSettings(sound = false, turnSound = false, vibration = false, reminder, music, soundVolume = 0.3f, musicVolume = 0.8f, TurnSign.RIM)

            SavedCueSettings(store).current = chosen

            assertEquals(chosen, SavedCueSettings(store).current)
        }
    }

    @Test
    fun settingsAreReadBackAsPhonesHaveAlwaysSavedThem() {
        val saved = TestStore("sound" to "false", "turnSound" to "false", "vibration" to "false", "reminder" to "20")

        assertEquals(CueSettings(sound = false, turnSound = false, vibration = false, reminder = 20.seconds, music = null), SavedCueSettings(saved).current)
    }

    @Test
    fun musicThatWasOnBeforeThereWereMoodsIsCalmAndOffStaysOff() {
        assertEquals(Mood.CALM, SavedCueSettings(TestStore("sound" to "false", "music" to "true")).current.music)
        assertEquals(null, SavedCueSettings(TestStore("music" to "false")).current.music)
    }

    @Test
    fun aReminderNoLongerOfferedIsTheDefault() = assertEquals(CueSettings(), SavedCueSettings(TestStore("reminder" to "7")).current)

    @Test
    fun aVolumeThatIsNoneIsTheDefault() {
        for (volume in listOf("0", "2", "NaN", "loud")) {
            assertEquals(CueSettings(), SavedCueSettings(TestStore("soundVolume" to volume, "musicVolume" to volume)).current)
        }
    }
}
