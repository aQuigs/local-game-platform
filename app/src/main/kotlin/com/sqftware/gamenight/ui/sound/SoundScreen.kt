package com.sqftware.gamenight.ui.sound

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.CueSettings
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.PlayerName
import com.sqftware.gamenight.platform.TurnSign
import com.sqftware.gamenight.ui.Caption
import com.sqftware.gamenight.ui.Choices
import com.sqftware.gamenight.ui.NameDialog
import com.sqftware.gamenight.ui.Page
import com.sqftware.gamenight.ui.SwitchRow
import com.sqftware.gamenight.ui.VolumeRow
import com.sqftware.gamenight.ui.VolumeSlider

private val TurnSign.title get() = when (this) {
    TurnSign.BAR -> R.string.turn_bar
    TurnSign.RIM -> R.string.turn_rim
    TurnSign.TAG -> R.string.turn_tag
}

private val Mood?.title get() = when (this) {
    Mood.CALM -> R.string.music_calm
    Mood.INTENSE -> R.string.music_intense
    null -> R.string.music_off
}

/** What this phone's player wants to hear, feel and see of a game, and whether they set [premoves] aside in one. From home, it starts with who [you] are, to rename. */
@Composable
fun SoundScreen(
    settings: CueSettings,
    premoves: Boolean,
    onChange: (CueSettings) -> Unit,
    onPremoves: (Boolean) -> Unit,
    onBack: () -> Unit,
    you: PlayerName?,
    onRename: (String) -> Unit,
) {
    Page(stringResource(R.string.sound_title), onBack) {
        if (you != null) {
            YourName(you, onRename)
            HorizontalDivider()
        }
        VolumeRow(stringResource(R.string.sound_sounds), stringResource(R.string.sound_sounds_volume), settings.sound, settings.soundVolume, tag = "sound", onSwitch = { onChange(settings.copy(sound = it)) }) { onChange(settings.copy(soundVolume = it)) }
        SwitchRow(stringResource(R.string.sound_turn), settings.turnSound, tag = "turnSound", enabled = settings.sound) { onChange(settings.copy(turnSound = it)) }
        MusicChoices(settings, onChange)
        SwitchRow(stringResource(R.string.sound_vibration), settings.vibration, tag = "vibration") { onChange(settings.copy(vibration = it)) }
        SwitchRow(stringResource(R.string.premoves), premoves, tag = "premoves", onSwitch = onPremoves)
        Caption(stringResource(R.string.premoves_caption))

        Text(stringResource(R.string.turn_sign), style = MaterialTheme.typography.titleMedium)
        Choices("turnSign", TurnSign.entries, settings.turnSign, Modifier.fillMaxWidth(), title = { stringResource(it.title) }) { onChange(settings.copy(turnSign = it)) }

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

/** What music to play, if any, and how loud. */
@Composable
private fun MusicChoices(settings: CueSettings, onChange: (CueSettings) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.sound_music), Modifier.weight(2f), style = MaterialTheme.typography.titleMedium)
        VolumeSlider(stringResource(R.string.sound_music_volume), settings.music != null, settings.musicVolume, tag = "music", Modifier.weight(3f)) { onChange(settings.copy(musicVolume = it)) }
    }
    Choices("music", Mood.entries + null, settings.music, Modifier.fillMaxWidth(), title = { stringResource(it.title) }) { onChange(settings.copy(music = it)) }
}

/** The name this phone's player goes by at a table, which they may change, though not at one. */
@Composable
private fun YourName(player: PlayerName, onRename: (String) -> Unit) {
    var renaming by rememberSaveable { mutableStateOf(false) }

    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Text(stringResource(R.string.name_title), style = MaterialTheme.typography.titleMedium)
        Text(
            player.name,
            Modifier.weight(1f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = { renaming = true }) { Text(stringResource(R.string.change)) }
    }

    if (renaming) {
        NameDialog(
            stringResource(R.string.name_title),
            // The phone's own name is nothing to edit
            if (player.isChosen) player.name else "",
            stringResource(R.string.name_help),
            stringResource(R.string.cancel),
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }
}
