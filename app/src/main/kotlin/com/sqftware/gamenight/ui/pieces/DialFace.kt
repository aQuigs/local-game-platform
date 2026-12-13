package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import com.sqftware.gamenight.R
import com.sqftware.gamenight.table.Timer

/** How far it turns, in degrees, in all the seconds that are on it. The page has the same in `panels.js` and style.css. */
private const val TURNS = 270
private const val SECONDS = 60f

private val dial = PictureSheet(R.drawable.dial)

internal val Dial = PanelLook(Color.Unspecified, across = 1f, high = 1f, sheet = dial)

/** Turned by as much of the [timer] as has run, or while none does, to as many seconds as [words] say. */
@Composable
internal fun DialFace(words: String, timer: Timer?, modifier: Modifier) {
    val left by timer.left()
    val run = if (timer != null) 1 - left else (words.toIntOrNull() ?: 0) / SECONDS

    Box(modifier.rotate(-run * TURNS).pictured(dial))
}
