package com.sqftware.gamenight.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * Asks before a player leaves a table or a game. Its caller gives the words, since what leaving ends, and for whom,
 * depends on who is leaving and what from. [instead] names a way out that is neither staying nor leaving, where there
 * is one, and [onInstead] takes it.
 */
@Composable
fun LeaveDialog(
    title: String,
    text: String?,
    stay: String,
    leave: String,
    onStay: () -> Unit,
    onLeave: () -> Unit,
    instead: String? = null,
    onInstead: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = {
            // The dialog lays its buttons out in a row that wraps, so a third is simply another in the row
            if (instead != null) {
                TextButton(onClick = onInstead) { Text(instead) }
            }
            TextButton(onClick = onLeave) { Text(leave) }
        },
        dismissButton = { TextButton(onClick = onStay) { Text(stay) } },
    )
}
