package com.sqftware.gamenight.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** How long after something is sent a keyboard may still put back what it had of it. */
private const val ECHO_MILLIS = 500L

/** What a field has just [sent], or its last words, which some keyboards, such as SwiftKey, commit again once it is cleared, or just before, after all that it still holds. */
internal class Echo {
    var sent by mutableStateOf("")

    operator fun contains(typed: String) = listOf(typed, typed.removePrefix(sent)).any { " ${sent.trim()}".endsWith(" ${it.trim()}") }
}

@Composable
internal fun rememberEcho(): Echo {
    val echo = remember { Echo() }

    LaunchedEffect(echo.sent) {
        delay(ECHO_MILLIS)
        echo.sent = ""
    }

    return echo
}
