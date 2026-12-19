package com.sqftware.gamenight.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R

/** Offers the player something to do, which they may put off, or by back or a touch beside it perhaps only [close][onClose]. */
@Composable
fun OfferDialog(title: String, text: String?, accept: String, onAccept: () -> Unit, onDismiss: () -> Unit, onClose: () -> Unit = onDismiss) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(title) },
    text = text?.let { { Text(it) } },
    confirmButton = {
        TextButton(
            onClick = {
                onDismiss()
                onAccept()
            },
        ) { Text(accept) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.not_now)) } },
)
