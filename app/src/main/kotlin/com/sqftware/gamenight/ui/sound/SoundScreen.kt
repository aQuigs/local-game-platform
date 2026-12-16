package com.sqftware.gamenight.ui.sound

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.PageTitle
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.VolumeRow

/** What this phone's player wants to hear and feel of a game, and whether they set [premoves] aside in one. */
@Composable
fun SoundScreen(settings: CueSettings, premoves: Boolean, onChange: (CueSettings) -> Unit, onPremoves: (Boolean) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    Page(footer = { TextButton(onClick = onBack) { Text(stringResource(R.string.back)) } }) {
        PageTitle(stringResource(R.string.sound_title))

        SwitchRow(stringResource(R.string.sound_sounds), settings.sound, tag = "sound") { onChange(settings.copy(sound = it)) }
        VolumeRow(stringResource(R.string.sound_sounds_volume), settings.soundVolume, tag = "soundVolume", enabled = settings.sound) { onChange(settings.copy(soundVolume = it)) }
        SwitchRow(stringResource(R.string.sound_turn), settings.turnSound, tag = "turnSound", enabled = settings.sound) { onChange(settings.copy(turnSound = it)) }
        SwitchRow(stringResource(R.string.sound_music), settings.music, tag = "music") { onChange(settings.copy(music = it)) }
        VolumeRow(stringResource(R.string.sound_music_volume), settings.musicVolume, tag = "musicVolume", enabled = settings.music) { onChange(settings.copy(musicVolume = it)) }
        SwitchRow(stringResource(R.string.sound_vibration), settings.vibration, tag = "vibration") { onChange(settings.copy(vibration = it)) }
        SwitchRow(stringResource(R.string.premoves), premoves, tag = "premoves", onSwitch = onPremoves)
        Caption(stringResource(R.string.premoves_caption))

        Text(stringResource(R.string.sound_reminder), style = MaterialTheme.typography.titleMedium)
        Choices(
            "reminder",
            CueSettings.reminders,
            settings.reminder,
            Modifier.fillMaxWidth(),
            title = { if (it == null) stringResource(R.string.sound_reminder_off) else stringResource(R.string.sound_reminder_seconds, it.inWholeSeconds) },
        ) { onChange(settings.copy(reminder = it)) }
    }
}
