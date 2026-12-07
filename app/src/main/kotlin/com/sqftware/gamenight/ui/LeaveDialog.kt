package com.sqftware.gamenight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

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
        // One under the other, with the way back plainest and the way out, which cannot be taken back, farthest from it
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(onClick = onStay, Modifier.fillMaxWidth()) { Text(stay) }

                if (instead != null) {
                    OutlinedButton(onClick = onInstead, Modifier.fillMaxWidth()) { Text(instead) }
                }

                TextButton(onClick = onLeave, Modifier.fillMaxWidth(), colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(leave)
                }
            }
        },
    )
}
