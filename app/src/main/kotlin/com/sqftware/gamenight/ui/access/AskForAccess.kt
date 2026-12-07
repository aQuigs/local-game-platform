package com.sqftware.gamenight.ui.access

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.device.Access

/** Answers how to do what needs local network access: asking the player first, where the device wants them asked. */
@Composable
fun Access.required(): (then: () -> Unit) -> Unit {
    var refused by rememberSaveable { mutableStateOf(false) }

    if (refused) {
        Refused(onDismiss = { refused = false })
    }

    return asking { refused = true }
}

/** Answers how to do what is only better with this access: the player is asked first, until they refuse, and it is done whatever they say. */
@Composable
fun Access.optional(): (then: () -> Unit) -> Unit {
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = asking { then ->
        refused = true
        then()
    }

    return { then -> if (refused) then() else ask(then) }
}

@Composable
private fun Access.asking(onRefused: (then: () -> Unit) -> Unit): (then: () -> Unit) -> Unit {
    // Not kept across a rotation: an answer that comes back to a rebuilt screen is still recorded by the device, so the
    // player's next touch goes ahead
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }

    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val then = waiting ?: {}
        waiting = null

        if (allowed) then() else onRefused(then)
    }

    return { then ->
        val permission = missing()

        if (permission == null) {
            then()
        } else if (waiting == null) {
            // A second touch while the device is still asking is dropped: the device answers a request made on top of
            // another as a refusal, and the player would be told no while being asked
            waiting = then
            request.launch(permission)
        }
    }
}

/** Once refused twice the device stops asking, so the way back is the app's page in its settings. */
@Composable
private fun Refused(onDismiss: () -> Unit) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.access_title)) },
        text = { Text(stringResource(R.string.access_text)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    context.openAppSettings()
                },
            ) { Text(stringResource(R.string.access_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.access_dismiss)) } },
    )
}

private fun Context.openAppSettings() {
    val settings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
