package com.sqftware.gamenight.ui.access

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.Access
import com.sqftware.gamenight.ui.OfferDialog
import com.sqftware.gamenight.ui.phone.askingThePlayer
import com.sqftware.gamenight.ui.phone.phone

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

    val request = askingThePlayer { allowed ->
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
            request(permission)
        }
    }
}

/** Once refused twice the device stops asking, so the way back is the app's page in its settings. */
@Composable
private fun Refused(onDismiss: () -> Unit) {
    val phone = phone()

    OfferDialog(
        stringResource(R.string.access_title),
        stringResource(R.string.access_text),
        stringResource(R.string.access_settings),
        onAccept = phone::openAppSettings,
        onDismiss,
    )
}
