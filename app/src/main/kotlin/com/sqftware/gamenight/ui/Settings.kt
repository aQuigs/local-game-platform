package com.sqftware.gamenight.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.sqftware.gamenight.R

/** A page of what this phone's player likes. */
enum class Setting(@get:StringRes val title: Int, @get:DrawableRes val icon: Int) {
    SOUND(R.string.sound_title, R.drawable.ic_settings),
    LOOK(R.string.look_title, R.drawable.ic_palette),
}

/** The settings that can be changed from the table on screen, in its lobby too, each with what opens it. */
val LocalSettings = staticCompositionLocalOf { emptyMap<Setting, () -> Unit>() }

/** Opens the past games of everyone at the table on screen, for its menu and its result. */
val LocalPastGames = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun SettingButton(setting: Setting, onOpen: () -> Unit) = PageButton(setting.title, setting.icon, onOpen)
