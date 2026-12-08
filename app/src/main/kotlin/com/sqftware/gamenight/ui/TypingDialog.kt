package com.sqftware.gamenight.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.cutToShow

/** As [TypingDialog], for text that [read] makes something of. When it cannot, [unread] says so. */
@Composable
fun <T : Any> ReadingDialog(
    title: String,
    before: String,
    help: String,
    unread: String,
    confirm: String,
    keyboard: KeyboardOptions,
    tag: String,
    read: (String) -> T?,
    onRead: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    var isUnread by rememberSaveable { mutableStateOf(false) }

    TypingDialog(
        title,
        before,
        if (isUnread) unread else help,
        confirm,
        stringResource(R.string.cancel),
        keyboard,
        tag,
        onDone = { typed -> read(typed)?.let(onRead) ?: run { isUnread = true } },
        onDismiss,
        isError = isUnread,
        onType = { it.also { isUnread = false } },
    )
}

/** Asks for one line of text, starting from what it was [before]. [onType] is told what is typed and answers what to keep of it. */
@Composable
fun TypingDialog(
    title: String,
    before: String,
    help: String,
    confirm: String,
    dismiss: String,
    keyboard: KeyboardOptions,
    tag: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
    isError: Boolean = false,
    onType: (String) -> String = { it },
) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(before, TextRange(before.length))) }
    val field = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // The keyboard comes up only for a field in the window in use, which the dialog's is not at first
            val inUse = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(inUse) {
                if (inUse) field.requestFocus()
            }

            OutlinedTextField(
                value = typed,
                // Told of the cursor moving too, which types nothing
                onValueChange = { typed = if (it.text == typed.text) it else it.copy(text = onType(it.text)) },
                modifier = Modifier.focusRequester(field).testTag(tag),
                supportingText = { Text(help) },
                isError = isError,
                singleLine = true,
                keyboardOptions = keyboard,
                keyboardActions = KeyboardActions(onAny = { onDone(typed.text) }),
            )
        },
        confirmButton = { TextButton(onClick = { onDone(typed.text) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismiss) } },
    )
}

/** Asks what a player is to be called. */
@Composable
fun NameDialog(title: String, before: String, help: String, dismiss: String, onSave: (String) -> Unit, onDismiss: () -> Unit) = TypingDialog(
    title,
    before,
    help,
    stringResource(R.string.name_save),
    dismiss,
    KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
    tag = "name",
    onSave,
    onDismiss,
    // A host shows no more of a name than this, so there is no use in typing more
    onType = { it.cutToShow() },
)
