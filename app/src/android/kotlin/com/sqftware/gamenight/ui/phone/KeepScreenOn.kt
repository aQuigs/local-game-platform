package com.sqftware.gamenight.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * Keeps the screen on for as long as this is shown. A table and its lobby are looked at far more than they are touched,
 * and a phone that sleeps hides the cards from its player and lets go of its table: a host's is everyone's.
 */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current

    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
