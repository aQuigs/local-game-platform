package com.sqftware.gamenight.ui.access

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R

/** The device's say in whether this app may reach other devices on the local network, which hosting and joining both need. */
interface LocalNetworkAccess {
    /**
     * Answers how to ask: given what to do once the app may reach the local network, it does that, asking the player
     * first where the device wants them asked. [onRefused] is called instead when the answer is no.
     */
    @Composable
    fun asking(onRefused: () -> Unit): (then: () -> Unit) -> Unit
}

/** Android 17 put the local network behind a permission the player grants. Before that there is nothing to ask. */
object DeviceLocalNetworkAccess : LocalNetworkAccess {
    @Composable
    override fun asking(onRefused: () -> Unit): (then: () -> Unit) -> Unit {
        val context = LocalContext.current
        // Not kept across a rotation: an answer that comes back to a rebuilt screen is still recorded by the device, so
        // the player's next touch goes ahead
        var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }

        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            val then = waiting
            waiting = null

            if (allowed) then?.invoke() else onRefused()
        }

        return { then ->
            if (
                Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
                context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
            ) {
                then()
            } else if (waiting == null) {
                // A second touch while the device is still asking is dropped: the device answers a request made on
                // top of another as a refusal, and the player would be told no while being asked
                waiting = then
                request.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        }
    }
}

/**
 * What the player is told after refusing. Once refused twice the device stops asking, so the way back is the app's page
 * in the device's settings, which it offers to open.
 */
@Composable
fun LocalNetworkRefused(onDismiss: () -> Unit) {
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

/** Opens this app's page in the device's settings, where its permissions are. */
private fun Context.openAppSettings() {
    val settings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
